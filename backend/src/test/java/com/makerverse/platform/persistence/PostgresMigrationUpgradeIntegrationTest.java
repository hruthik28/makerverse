package com.makerverse.platform.persistence;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises real V1-to-current upgrades in databases owned by the disposable E2E Compose project. */
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_ADMIN_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DISPOSABLE_DATABASES", matches = "true")
class PostgresMigrationUpgradeIntegrationTest {
    @Test
    void supportedV1DataSurvivesUpgradeAndInconsistentLegacyRowsFailClosed() throws Exception {
        String adminUrl = required("MAKERVERSE_TEST_ADMIN_URL");
        String adminUser = required("MAKERVERSE_TEST_ADMIN_USER");
        String adminPassword = required("MAKERVERSE_TEST_ADMIN_PASSWORD");
        String appPassword = required("MAKERVERSE_TEST_APP_PASSWORD");
        String migratorPassword = required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");

        String suffix = UUID.randomUUID().toString().replace("-", "");
        String validDb = "makerverse_upgrade_v_" + suffix;
        String invalidDb = "makerverse_upgrade_i_" + suffix;
        List<String> createdDatabases = new ArrayList<>();
        Throwable primaryFailure = null;
        try {
            createDatabase(adminUrl, adminUser, adminPassword, validDb);
            createdDatabases.add(validDb);
            createDatabase(adminUrl, adminUser, adminPassword, invalidDb);
            createdDatabases.add(invalidDb);
            configureDatabase(adminUrl, adminUser, adminPassword, validDb);
            configureDatabase(adminUrl, adminUser, adminPassword, invalidDb);
            Flyway validFlyway = flyway(databaseUrl(adminUrl, validDb), migratorPassword);
            flyway(databaseUrl(adminUrl, validDb), migratorPassword, true).migrate();
            seedLegacyRows(databaseUrl(adminUrl, validDb), migratorPassword, true);
            var upgraded = validFlyway.migrate();
            assertEquals(21, upgraded.migrationsExecuted,
                    "upgrading an existing V1 database executes V2 through V22");
            assertEquals(22, successfulVersionCount(databaseUrl(adminUrl, validDb), migratorPassword));
            assertEquals("22", highestSuccessfulVersion(databaseUrl(adminUrl, validDb), migratorPassword));
            assertPinnedFunctionPathsAndForeignKeyIndexes(databaseUrl(adminUrl, validDb), migratorPassword);
            assertEquals(2, countUsers(databaseUrl(adminUrl, validDb), migratorPassword));
            assertLegacyRowsPreserved(databaseUrl(adminUrl, validDb), migratorPassword, true);
            assertRolePrivilegeBoundaries(databaseUrl(adminUrl, validDb), appPassword);
            assertPublicPrivilegesRevoked(databaseUrl(adminUrl, validDb), adminUser, adminPassword);

            Flyway invalidFlyway = flyway(databaseUrl(adminUrl, invalidDb), migratorPassword);
            flyway(databaseUrl(adminUrl, invalidDb), migratorPassword, true).migrate();
            seedLegacyRows(databaseUrl(adminUrl, invalidDb), migratorPassword, false);
            FlywayException migrationFailure = assertThrows(FlywayException.class, invalidFlyway::migrate,
                    "V2 must reject an active V1 row without its verification timestamp");
            assertTrue(causeMessages(migrationFailure).contains("V2__enforce_app_user_verification_consistency"),
                    "the fail-closed upgrade must fail specifically in V2");
            assertEquals(1, successfulVersionCount(databaseUrl(adminUrl, invalidDb), migratorPassword));
            assertEquals(2, countUsers(databaseUrl(adminUrl, invalidDb), migratorPassword),
                    "failed upgrade must preserve legacy source data");
            assertLegacyRowsPreserved(databaseUrl(adminUrl, invalidDb), migratorPassword, false);
        } catch (Exception | Error failure) {
            primaryFailure = failure;
            throw failure;
        } finally {
            cleanupCreatedDatabases(adminUrl, adminUser, adminPassword, createdDatabases, primaryFailure);
        }
    }

    private static void assertPinnedFunctionPathsAndForeignKeyIndexes(String url, String password) throws Exception {
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", password);
             var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("""
                    SELECT count(*) FROM pg_proc p
                    JOIN pg_namespace n ON n.oid = p.pronamespace
                    WHERE n.nspname = 'public' AND NOT EXISTS (
                        SELECT 1 FROM unnest(coalesce(p.proconfig, ARRAY[]::text[])) AS setting
                        WHERE setting LIKE 'search_path=%'
                    )
                    """)) {
                rows.next();
                assertEquals(0, rows.getInt(1), "application functions must pin search_path");
            }
            try (var rows = statement.executeQuery("""
                    SELECT count(*) FROM pg_constraint c
                    JOIN pg_namespace n ON n.oid = c.connamespace
                    WHERE c.contype = 'f' AND n.nspname = 'public' AND NOT EXISTS (
                        SELECT 1 FROM pg_index i
                        WHERE i.indrelid = c.conrelid AND i.indisvalid AND i.indpred IS NULL
                          AND i.indnkeyatts >= cardinality(c.conkey)
                          AND NOT EXISTS (
                              SELECT 1 FROM generate_subscripts(c.conkey, 1) AS s
                              WHERE i.indkey[s - 1] IS DISTINCT FROM c.conkey[s]
                          )
                    )
                    """)) {
                rows.next();
                assertEquals(0, rows.getInt(1), "foreign keys must have covering indexes");
            }
        }
    }

    private static Flyway flyway(String url, String password) {
        return Flyway.configure().dataSource(url, "makerverse_migrator", password)
                .locations("classpath:db/migration").load();
    }

    private static Flyway flyway(String url, String password, boolean stopAtV1) {
        var configuration = Flyway.configure().dataSource(url, "makerverse_migrator", password)
                .locations("classpath:db/migration");
        if (stopAtV1) configuration.target(MigrationVersion.fromVersion("1"));
        return configuration.load();
    }

    private static void createDatabase(String adminUrl, String adminUser, String adminPassword, String db)
            throws Exception {
        try (var connection = DriverManager.getConnection(adminUrl, adminUser, adminPassword);
             var statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + db);
        }
    }

    private static void cleanupCreatedDatabases(String adminUrl, String adminUser, String adminPassword,
                                                List<String> databases, Throwable primaryFailure) throws Exception {
        Exception cleanupFailure = null;
        for (int index = databases.size() - 1; index >= 0; index--) {
            String db = databases.get(index);
            try (var connection = DriverManager.getConnection(adminUrl, adminUser, adminPassword);
                 var statement = connection.createStatement()) {
                statement.execute("DROP DATABASE " + db);
            } catch (Exception failure) {
                if (cleanupFailure == null) cleanupFailure = failure;
                else cleanupFailure.addSuppressed(failure);
            }
        }
        if (cleanupFailure != null) {
            if (primaryFailure != null) primaryFailure.addSuppressed(cleanupFailure);
            else throw cleanupFailure;
        }
    }

    private static void configureDatabase(String adminUrl, String adminUser, String adminPassword, String db)
            throws Exception {
        try (var connection = DriverManager.getConnection(databaseUrl(adminUrl, db), adminUser, adminPassword);
             var statement = connection.createStatement()) {
            statement.execute("REVOKE ALL ON DATABASE " + db + " FROM PUBLIC");
            statement.execute("GRANT CONNECT ON DATABASE " + db + " TO makerverse_migrator, makerverse_app");
            statement.execute("REVOKE CREATE ON SCHEMA public FROM PUBLIC");
            statement.execute("GRANT USAGE, CREATE ON SCHEMA public TO makerverse_migrator");
            statement.execute("GRANT USAGE ON SCHEMA public TO makerverse_app");
        }
    }

    private static void seedLegacyRows(String url, String password, boolean validActive) throws Exception {
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", password);
             var statement = connection.prepareStatement("""
                     INSERT INTO app_user (id, email_normalized, registration_status, email_verified_at,
                       registration_expires_at, password_hash, credential_version, created_at, updated_at,
                       password_changed_at)
                     VALUES (?, ?, ?, ?, ?, 'synthetic-upgrade-test-hash', 1, ?, ?, ?)
                     """)) {
            Instant now = Instant.parse("2030-01-01T00:00:00Z");
            addUser(statement, "upgrade-pending@example.test", "PENDING_VERIFICATION", null,
                    now.plusSeconds(3600).toString(), now);
            addUser(statement, "upgrade-active@example.test", "ACTIVE",
                    validActive ? now.toString() : null, null, now);
            assertEquals(2, statement.executeBatch().length);
        }
    }

    private static void addUser(java.sql.PreparedStatement statement, String email, String status,
                                String verifiedAt, String expiresAt, Instant now) throws Exception {
        statement.setObject(1, UUID.randomUUID());
        statement.setString(2, email);
        statement.setString(3, status);
        if (verifiedAt == null) statement.setNull(4, java.sql.Types.TIMESTAMP_WITH_TIMEZONE);
        else statement.setTimestamp(4, Timestamp.from(Instant.parse(verifiedAt)));
        if (expiresAt == null) statement.setNull(5, java.sql.Types.TIMESTAMP_WITH_TIMEZONE);
        else statement.setTimestamp(5, Timestamp.from(Instant.parse(expiresAt)));
        statement.setTimestamp(6, Timestamp.from(now));
        statement.setTimestamp(7, Timestamp.from(now));
        statement.setTimestamp(8, Timestamp.from(now));
        statement.addBatch();
    }

    private static int successfulVersionCount(String url, String password) throws Exception {
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", password);
             var statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT count(*) FROM flyway_schema_history WHERE success AND version IS NOT NULL")) {
            result.next();
            return result.getInt(1);
        }
    }

    private static String highestSuccessfulVersion(String url, String password) throws Exception {
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", password);
             var statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT max(version::integer)::text FROM flyway_schema_history WHERE success AND version IS NOT NULL")) {
            result.next();
            return result.getString(1);
        }
    }

    private static int countUsers(String url, String password) throws Exception {
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", password);
             var statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT count(*) FROM app_user")) {
            result.next();
            return result.getInt(1);
        }
    }

    private static void assertLegacyRowsPreserved(String url, String password, boolean validActive)
            throws Exception {
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", password);
             var statement = connection.prepareStatement("""
                     SELECT registration_status, email_verified_at, registration_expires_at
                     FROM app_user WHERE email_normalized = ?
                     """)) {
            Instant now = Instant.parse("2030-01-01T00:00:00Z");
            statement.setString(1, "upgrade-pending@example.test");
            try (ResultSet pending = statement.executeQuery()) {
                assertTrue(pending.next(), "legacy pending row must remain present");
                assertEquals("PENDING_VERIFICATION", pending.getString(1));
                assertEquals(null, pending.getTimestamp(2));
                assertEquals(now.plusSeconds(3600), pending.getTimestamp(3).toInstant());
            }
            statement.setString(1, "upgrade-active@example.test");
            try (ResultSet active = statement.executeQuery()) {
                assertTrue(active.next(), "legacy active row must remain present");
                assertEquals("ACTIVE", active.getString(1));
                if (validActive) assertEquals(now, active.getTimestamp(2).toInstant());
                else assertEquals(null, active.getTimestamp(2), "invalid source row must be preserved for recovery");
                assertEquals(null, active.getTimestamp(3));
            }
        }
    }

    private static String causeMessages(Throwable failure) {
        StringBuilder messages = new StringBuilder();
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            messages.append(cause.getMessage()).append('\n');
        }
        return messages.toString();
    }

    private static void assertRolePrivilegeBoundaries(String url, String appPassword) throws Exception {
        try (var connection = DriverManager.getConnection(url, "makerverse_app", appPassword);
             var statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT NOT has_database_privilege(current_user, current_database(), 'CREATE'),
                       NOT has_database_privilege(current_user, current_database(), 'TEMP'),
                       NOT has_schema_privilege(current_user, 'public', 'CREATE'),
                       has_schema_privilege(current_user, 'public', 'USAGE'),
                       NOT has_table_privilege(current_user, 'public.flyway_schema_history', 'SELECT'),
                       has_table_privilege(current_user, 'public.app_user', 'SELECT'),
                       has_table_privilege(current_user, 'public.idempotency_record', 'SELECT'),
                       has_table_privilege(current_user, 'public.idempotency_record', 'INSERT'),
                       NOT has_table_privilege(current_user, 'public.idempotency_record', 'UPDATE'),
                       has_table_privilege(current_user, 'public.idempotency_record', 'DELETE'),
                       NOT has_table_privilege(current_user, 'public.project', 'DELETE'),
                       NOT has_table_privilege(current_user, 'public.project_operation_receipt', 'UPDATE'),
                       NOT has_table_privilege(current_user, 'public.project_operation_receipt', 'DELETE'),
                       has_function_privilege(current_user, 'public.permanently_delete_owned_project(uuid,uuid,bigint,boolean)', 'EXECUTE'),
                       has_function_privilege(current_user, 'public.cleanup_expired_project_operation_receipts(integer)', 'EXECUTE'),
                       has_function_privilege(current_user, 'public.cleanup_expired_project_revisions(timestamp with time zone,integer)', 'EXECUTE'),
                       has_function_privilege(current_user, 'public.enforce_project_revision_cap(timestamp with time zone,integer,uuid)', 'EXECUTE'),
                       NOT EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace,
                         LATERAL aclexplode(COALESCE(p.proacl, acldefault('f', p.proowner))) a
                         WHERE n.nspname='public' AND p.proname IN ('permanently_delete_owned_project',
                           'cleanup_expired_project_operation_receipts','cleanup_expired_project_revisions',
                           'enforce_project_revision_cap','prune_project_revisions_core') AND a.grantee=0 AND a.privilege_type='EXECUTE'),
                       NOT has_table_privilege(current_user, 'public.auth_session', 'DELETE'),
                       NOT has_table_privilege(current_user, 'public.password_reset_token', 'DELETE'),
                       NOT has_table_privilege(current_user, 'public.email_verification_token', 'DELETE'),
                       has_table_privilege(current_user, 'public.project_operation_receipt', 'SELECT'),
                       has_table_privilege(current_user, 'public.project_operation_receipt', 'INSERT'),
                       NOT has_table_privilege(current_user, 'public.project_operation_receipt', 'UPDATE'),
                       NOT has_table_privilege(current_user, 'public.project_operation_receipt', 'DELETE'),
                       (SELECT table_schema = 'public' AND table_name = 'idempotency_record'
                          FROM information_schema.tables WHERE table_schema='public' AND table_name='idempotency_record'),
                       (SELECT pg_get_userbyid(relowner) = 'makerverse_migrator'
                          FROM pg_class WHERE oid='public.idempotency_record'::regclass)
                     """)) {
            assertTrue(result.next());
            for (int i : new int[]{1, 2, 3, 4, 5, 6, 7, 8, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27})
                assertTrue(result.getBoolean(i), "unexpected runtime privilege at column " + i);
            assertTrue(result.getBoolean(9), "application role must not mutate immutable SAVE receipt rows");
        }
    }

    private static void assertPublicPrivilegesRevoked(String url, String adminUser, String adminPassword)
            throws Exception {
        try (var connection = DriverManager.getConnection(url, adminUser, adminPassword);
             var statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT NOT EXISTS (
                       SELECT 1 FROM aclexplode(COALESCE(d.datacl, acldefault('d', d.datdba))) a
                       WHERE d.datname = current_database() AND a.grantee = 0
                         AND a.privilege_type IN ('CONNECT', 'CREATE', 'TEMP')
                     ),
                     NOT EXISTS (
                       SELECT 1 FROM pg_namespace n,
                         LATERAL aclexplode(COALESCE(n.nspacl, acldefault('n', n.nspowner))) a
                       WHERE n.nspname = 'public' AND a.grantee = 0 AND a.privilege_type = 'CREATE'
                     ),
                     NOT EXISTS (
                       SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace,
                         LATERAL aclexplode(COALESCE(c.relacl, acldefault('r', c.relowner))) a
                       WHERE n.nspname='public'
                         AND c.relname IN ('paper_configuration','paper_stock_profile','paper_sheet_profile',
                                           'project_operation_receipt','database_clock_watermark',
                                           'mutation_recovery_record','mutation_recovery_attempt')
                         AND a.grantee=0
                         AND a.privilege_type IN ('SELECT','INSERT','UPDATE','DELETE','TRUNCATE','REFERENCES','TRIGGER')
                     ),
                     NOT EXISTS (
                       SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace,
                         LATERAL aclexplode(COALESCE(p.proacl, acldefault('f', p.proowner))) a
                       WHERE n.nspname='public' AND p.proname='cleanup_terminal_identity_records'
                         AND a.grantee=0 AND a.privilege_type='EXECUTE'
                     )
                     FROM pg_database d WHERE d.datname = current_database()
                     """)) {
            assertTrue(result.next());
            assertTrue(result.getBoolean(1), "PUBLIC must have no database CONNECT/CREATE/TEMP privileges");
            assertTrue(result.getBoolean(2), "PUBLIC must not create objects in the public schema");
            assertTrue(result.getBoolean(3), "PUBLIC must have no privileges on Paper persistence or operation receipts");
            assertTrue(result.getBoolean(4), "PUBLIC must not execute identity-retention cleanup");
        }
    }

    private static String databaseUrl(String adminUrl, String db) {
        return adminUrl.substring(0, adminUrl.lastIndexOf('/') + 1) + db;
    }

    private static String required(String name) {
        String value = System.getenv(name);
        assertNotNull(value, name + " must be set by the disposable integration-test environment");
        return value;
    }
}
