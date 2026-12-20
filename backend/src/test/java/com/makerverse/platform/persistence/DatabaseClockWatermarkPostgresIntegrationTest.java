package com.makerverse.platform.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.TestMethodOrder;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DATABASE_URL", matches = ".+")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DatabaseClockWatermarkPostgresIntegrationTest {
    @Test
    @Order(1)
    void clockWatermarkControlIsDurableAndProvisioningFenced() throws Exception {
        String url = System.getenv("MAKERVERSE_TEST_DATABASE_URL");
        String username = System.getenv("MAKERVERSE_TEST_DATABASE_USER");
        String password = System.getenv("MAKERVERSE_TEST_DATABASE_PASSWORD");
        try (var connection = DriverManager.getConnection(url, username, password);
             var statement = connection.createStatement();
             var result = statement.executeQuery("""
                     SELECT to_regclass('public.database_clock_watermark') IS NOT NULL,
                            to_regprocedure('public.advance_database_clock_watermark(uuid,uuid)') IS NOT NULL,
                            has_table_privilege(current_user, 'public.database_clock_watermark', 'SELECT'),
                            has_table_privilege(current_user, 'public.database_clock_watermark', 'UPDATE'),
                            (SELECT lifecycle_state FROM public.database_clock_watermark WHERE singleton)
                     """)) {
            result.next();
            assertTrue(result.getBoolean(1), "the durable database clock watermark table must exist");
            assertTrue(result.getBoolean(2), "watermark advancement must use the guarded database function");
            assertTrue(result.getBoolean(3), "runtime role must read clock-control state");
            assertTrue(!result.getBoolean(4), "runtime role must not update clock-control rows directly");
            assertEquals("FENCED", result.getString(5), "fresh schema must remain fenced without lineage attestation");
        }
        try (var connection = DriverManager.getConnection(url, username, password);
             var statement = connection.createStatement()) {
            SQLException failure = assertThrows(SQLException.class, () -> statement.execute(
                    "SELECT public.advance_database_clock_watermark('" + UUID.randomUUID()
                            + "', '" + UUID.randomUUID() + "')"));
            assertEquals("55000", failure.getSQLState(), "unprovisioned clock issuance must fail closed");
        }
    }

    @Test
    @Order(2)
    @EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DISPOSABLE_DATABASES", matches = "true")
    void disposableProvisioningSerializesIssuanceAndKeepsWatermarkAcrossBusinessRollback() throws Exception {
        String url = System.getenv("MAKERVERSE_TEST_DATABASE_URL");
        String appUser = System.getenv("MAKERVERSE_TEST_DATABASE_USER");
        String appPassword = System.getenv("MAKERVERSE_TEST_DATABASE_PASSWORD");
        String migrationPassword = System.getenv("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID lineage = UUID.randomUUID();
        UUID epoch = UUID.randomUUID();
        String effects = "clock_effect_" + UUID.randomUUID().toString().replace("-", "");

        try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
             var statement = migration.createStatement()) {
            statement.execute("CREATE TABLE " + effects + " (id UUID PRIMARY KEY)");
            statement.execute("GRANT SELECT, INSERT ON TABLE " + effects + " TO makerverse_app");
            try (var provision = migration.prepareStatement("""
                    UPDATE public.database_clock_watermark
                       SET lifecycle_state='ACTIVE', lineage_id=?, authority_epoch=?,
                           watermark_at=clock_timestamp(), transition_id=?,
                           provisioning_evidence_ref=?, initialized_at=clock_timestamp(),
                           updated_at=clock_timestamp()
                     WHERE singleton=TRUE AND lifecycle_state='FENCED'
                    """)) {
                provision.setObject(1, lineage);
                provision.setObject(2, epoch);
                provision.setObject(3, UUID.randomUUID());
                provision.setString(4, "disposable-e2e-created-lineage:" + UUID.randomUUID());
                assertEquals(1, provision.executeUpdate(), "only this disposable test lineage is provisioned");
            }
        }

        var dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource(url, appUser, appPassword);
        var watermark = new DatabaseClockWatermark(dataSource, Duration.ofSeconds(5));
        var cursorClock = new com.makerverse.platform.security.DatabaseCursorTrustedClock(watermark, lineage, epoch);
        Instant cursorBoundary = cursorClock.eligibilityBoundary();
        assertTrue(cursorBoundary.getNano() % 1_000 == 0,
                "cursor clock adapter must expose the trusted database boundary at approved precision");
        int writers = 6;
        var start = new CountDownLatch(1);
        List<Instant> issued = java.util.Collections.synchronizedList(new ArrayList<>());
        try (var pool = Executors.newFixedThreadPool(writers)) {
            var futures = new ArrayList<java.util.concurrent.Future<Instant>>();
            for (int i = 0; i < writers; i++) {
                UUID effectId = UUID.randomUUID();
                futures.add(pool.submit(() -> {
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    return watermark.inFencedTransaction(lineage, epoch, (connection, boundary) -> {
                        try (var insert = connection.prepareStatement("INSERT INTO " + effects + " (id) VALUES (?)")) {
                            insert.setObject(1, effectId);
                            insert.executeUpdate();
                        }
                        issued.add(boundary);
                        try (var pause = connection.createStatement()) { pause.execute("SELECT pg_sleep(0.02)"); }
                        return boundary;
                    });
                }));
            }
            start.countDown();
            for (var future : futures) future.get(10, TimeUnit.SECONDS);
        }
        assertEquals(writers, issued.size());
        for (int index = 1; index < issued.size(); index++) {
            assertTrue(!issued.get(index).isBefore(issued.get(index - 1)),
                    "serialized eligibility boundaries must never regress");
        }

        Instant beforeRollback;
        try (var connection = DriverManager.getConnection(url, appUser, appPassword);
             var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT watermark_at FROM public.database_clock_watermark WHERE singleton")) {
            result.next();
            beforeRollback = result.getTimestamp(1).toInstant();
        }
        UUID rollbackId = UUID.randomUUID();
        assertThrows(IllegalStateException.class, () -> watermark.inFencedTransaction(lineage, epoch,
                (connection, boundary) -> {
                    try (var insert = connection.prepareStatement("INSERT INTO " + effects + " (id) VALUES (?)")) {
                        insert.setObject(1, rollbackId);
                        insert.executeUpdate();
                    }
                    throw new IllegalStateException("test rollback");
                }));
        try (var connection = DriverManager.getConnection(url, appUser, appPassword);
             var check = connection.prepareStatement("""
                     SELECT watermark_at >= ?, EXISTS (SELECT 1 FROM %s WHERE id = ?)
                     FROM public.database_clock_watermark WHERE singleton
                     """.formatted(effects))) {
            check.setTimestamp(1, java.sql.Timestamp.from(beforeRollback));
            check.setObject(2, rollbackId);
            try (var result = check.executeQuery()) {
                assertTrue(result.next());
                assertTrue(result.getBoolean(1), "boundary advance commits independently of business rollback");
                assertTrue(!result.getBoolean(2), "business insert from the rolled-back attempt must not remain");
            }
        } finally {
            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                statement.execute("""
                        UPDATE public.database_clock_watermark
                           SET lifecycle_state='FENCED', lineage_id=NULL, authority_epoch=NULL,
                               watermark_at=NULL, transition_id=NULL, provisioning_evidence_ref=NULL,
                               initialized_at=NULL, updated_at=clock_timestamp()
                         WHERE singleton=TRUE
                        """);
                statement.execute("DROP TABLE IF EXISTS " + effects);
            }
        }
    }

    @Test
    void fencedLineageNeverRunsBusinessWork() {
        var dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource(
                System.getenv("MAKERVERSE_TEST_DATABASE_URL"),
                System.getenv("MAKERVERSE_TEST_DATABASE_USER"),
                System.getenv("MAKERVERSE_TEST_DATABASE_PASSWORD"));
        var watermark = new DatabaseClockWatermark(dataSource, Duration.ofSeconds(2));
        var cursorClock = new com.makerverse.platform.security.DatabaseCursorTrustedClock(
                watermark, UUID.randomUUID(), UUID.randomUUID());
        assertThrows(DatabaseClockWatermark.ClockUnavailableException.class, cursorClock::eligibilityBoundary,
                "cursor clock adapter must fail closed for a fenced or unprovisioned lineage");
        var workRan = new AtomicBoolean(false);
        assertThrows(DatabaseClockWatermark.ClockUnavailableException.class,
                () -> watermark.inFencedTransaction(UUID.randomUUID(), UUID.randomUUID(), (connection, boundary) -> {
                    workRan.set(true);
                    return null;
                }));
        assertTrue(!workRan.get(), "a fenced database lineage must reject before any business transaction work");
    }
}
