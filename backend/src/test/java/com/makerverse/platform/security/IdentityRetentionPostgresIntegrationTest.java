package com.makerverse.platform.security;

import com.makerverse.identity.AccountDataCleanup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bounded terminal identity retention against only the sanctioned disposable PostgreSQL database. */
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DISPOSABLE_DATABASES", matches = "true")
class IdentityRetentionPostgresIntegrationTest {
    private final UUID userId = UUID.randomUUID();
    private JdbcTemplate runtime;
    private String url;
    private String migratorPassword;
    private final List<UUID> sessionIds = new ArrayList<>();
    private final List<UUID> preAuthIds = new ArrayList<>();
    private final List<UUID> verificationIds = new ArrayList<>();
    private final List<UUID> resetIds = new ArrayList<>();

    @BeforeEach
    void createDisposableOwner() {
        url = required("MAKERVERSE_TEST_DATABASE_URL");
        runtime = new JdbcTemplate(new DriverManagerDataSource(url, "makerverse_app",
                required("MAKERVERSE_TEST_DATABASE_PASSWORD")));
        migratorPassword = required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword);
             var statement = connection.prepareStatement("""
                     INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,
                         registration_expires_at,password_hash,credential_version,created_at,updated_at,password_changed_at)
                     VALUES (?,'retention-' || ? || '@example.invalid','ACTIVE',CURRENT_TIMESTAMP,NULL,
                         'test-hash',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                     """)) {
            statement.setObject(1, userId);
            statement.setString(2, userId.toString());
            statement.executeUpdate();
        } catch (Exception failure) { throw new AssertionError(failure); }
    }

    @AfterEach
    void removeDisposableOwner() throws Exception {
        if (url == null) return;
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword)) {
            try (var statement = connection.prepareStatement("DELETE FROM pre_auth_session WHERE id=?")) {
                for (UUID id : preAuthIds) { statement.setObject(1, id); statement.addBatch(); }
                statement.executeBatch();
            }
            try (var statement = connection.prepareStatement("DELETE FROM app_user WHERE id=?")) {
                statement.setObject(1, userId); statement.executeUpdate();
            }
        }
    }

    @Test
    void retainsUntilPolicyBoundariesThenDeletesInBoundedRepeatableBatches() {
        seedTerminalRows(7);
        seedBoundaryAndActiveRows();

        assertBatch(3, 3, 3, 3);
        assertEquals(5, count("auth_session"));
        assertEquals(5, count("pre_auth_session"));
        assertEquals(6, count("email_verification_token"));
        assertEquals(6, count("password_reset_token"));

        assertBatch(3, 3, 3, 3);
        assertEquals(2, count("auth_session"));
        assertEquals(2, count("pre_auth_session"));
        assertEquals(3, count("email_verification_token"));
        assertEquals(3, count("password_reset_token"));

        assertBatch(1, 1, 1, 1);
        assertBatch(0, 0, 0, 0);
        assertEquals(1, count("auth_session"), "recent/active sessions remain after repeated cleanup");
        assertEquals(1, count("pre_auth_session"), "recent pre-auth state remains after repeated cleanup");
        assertEquals(2, count("email_verification_token"), "recent and active verification tokens remain");
        assertEquals(2, count("password_reset_token"), "recent and active reset tokens remain");
    }

    @Test
    void exactRetentionCutoffIsEligibleForDeletion() {
        UUID sessionId = UUID.randomUUID(); sessionIds.add(sessionId);
        runtime.update("""
                INSERT INTO auth_session(id,user_id,token_hash,csrf_token_hash,csrf_token_ciphertext,
                    csrf_encryption_key_id,credential_version,created_at,last_seen_at,idle_expires_at,
                    absolute_expires_at,revoked_at)
                VALUES (?,?,?,?,?,'csrf-v1',1,CURRENT_TIMESTAMP - INTERVAL '40 days',
                    CURRENT_TIMESTAMP - INTERVAL '40 days',CURRENT_TIMESTAMP + INTERVAL '1 day',
                    CURRENT_TIMESTAMP + INTERVAL '1 day',CURRENT_TIMESTAMP - INTERVAL '30 days')
                """, sessionId, userId, bytes(sessionId), bytes(UUID.randomUUID()), bytes(UUID.randomUUID()));
        UUID preAuthId = UUID.randomUUID(); preAuthIds.add(preAuthId);
        runtime.update("INSERT INTO pre_auth_session(id,token_hash,csrf_token_hash,csrf_token_ciphertext,csrf_encryption_key_id,created_at,expires_at) VALUES (?,?,?,?, 'csrf-v1',CURRENT_TIMESTAMP - INTERVAL '31 days',CURRENT_TIMESTAMP - INTERVAL '30 days')",
                preAuthId, bytes(preAuthId), bytes(UUID.randomUUID()), bytes(UUID.randomUUID()));
        verificationIds.add(insertToken("email_verification_token", 102));
        resetIds.add(insertToken("password_reset_token", 102));
        assertBatch(1, 1, 1, 1);
        assertEquals(0, count("auth_session"));
        assertEquals(0, count("pre_auth_session"));
        assertEquals(0, count("email_verification_token"));
        assertEquals(0, count("password_reset_token"));
    }

    @Test
    void preAuthRecordsBecomeEligibleAtTheExactTwentyFourHourCutoff() throws Exception {
        UUID preAuthId = UUID.randomUUID(); preAuthIds.add(preAuthId);
        try (Connection connection = DriverManager.getConnection(url, "makerverse_app",
                required("MAKERVERSE_TEST_DATABASE_PASSWORD"))) {
            connection.setAutoCommit(false);
            try (var insert = connection.prepareStatement("""
                    INSERT INTO pre_auth_session(id,token_hash,csrf_token_hash,csrf_token_ciphertext,
                        csrf_encryption_key_id,created_at,expires_at)
                    VALUES (?,?,?,?, 'csrf-v1',CURRENT_TIMESTAMP - INTERVAL '26 hours',
                        CURRENT_TIMESTAMP - INTERVAL '24 hours' + INTERVAL '1 millisecond')
                    """)) {
                insert.setObject(1, preAuthId); insert.setBytes(2, bytes(preAuthId));
                insert.setBytes(3, bytes(UUID.randomUUID())); insert.setBytes(4, bytes(UUID.randomUUID()));
                insert.executeUpdate();
            }
            assertEquals(0, cleanupCounts(connection)[1], "a pre-auth record before 24 hours remains retained");
            assertEquals(1, count(connection, "pre_auth_session", preAuthId));
            try (var update = connection.prepareStatement("""
                    UPDATE pre_auth_session SET expires_at=CURRENT_TIMESTAMP - INTERVAL '24 hours' WHERE id=?
                    """)) {
                update.setObject(1, preAuthId); update.executeUpdate();
            }
            assertEquals(1, cleanupCounts(connection)[1], "the exact 24-hour cutoff is eligible");
            assertEquals(0, count(connection, "pre_auth_session", preAuthId));
            connection.commit();
        }
    }

    @Test
    void usedAndRevokedVerificationAndResetTokensRemainUntilExactThirtyDayCutoff() throws Exception {
        try (Connection connection = DriverManager.getConnection(url, "makerverse_app",
                required("MAKERVERSE_TEST_DATABASE_PASSWORD"))) {
            connection.setAutoCommit(false);
            UUID verificationUsed = insertTerminalToken(connection, "email_verification_token", "used_at");
            UUID verificationRevoked = insertTerminalToken(connection, "email_verification_token", "revoked_at");
            UUID resetUsed = insertTerminalToken(connection, "password_reset_token", "used_at");
            UUID resetRevoked = insertTerminalToken(connection, "password_reset_token", "revoked_at");
            int[] before = cleanupCounts(connection);
            assertEquals(0, before[2], "verification tokens remain before 30 days");
            assertEquals(0, before[3], "reset tokens remain before 30 days");
            for (UUID id : List.of(verificationUsed, verificationRevoked))
                assertEquals(1, count(connection, "email_verification_token", id));
            for (UUID id : List.of(resetUsed, resetRevoked))
                assertEquals(1, count(connection, "password_reset_token", id));

            setTerminalAtCutoff(connection, "email_verification_token", "used_at", verificationUsed);
            setTerminalAtCutoff(connection, "email_verification_token", "revoked_at", verificationRevoked);
            setTerminalAtCutoff(connection, "password_reset_token", "used_at", resetUsed);
            setTerminalAtCutoff(connection, "password_reset_token", "revoked_at", resetRevoked);
            int[] atCutoff = cleanupCounts(connection);
            assertEquals(2, atCutoff[2], "used and revoked verification tokens are eligible at 30 days");
            assertEquals(2, atCutoff[3], "used and revoked reset tokens are eligible at 30 days");
            for (UUID id : List.of(verificationUsed, verificationRevoked))
                assertEquals(0, count(connection, "email_verification_token", id));
            for (UUID id : List.of(resetUsed, resetRevoked))
                assertEquals(0, count(connection, "password_reset_token", id));
            connection.commit();
        }
    }

    @Test
    void expiredPendingAccountCleanupDoesNotCascadeDeleteRetainedVerificationToken() throws Exception {
        UUID pendingId = UUID.randomUUID();
        UUID verificationId = UUID.randomUUID();
        UUID resetId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword)) {
            try (var statement = connection.prepareStatement("""
                    INSERT INTO app_user(id,email_normalized,registration_status,registration_expires_at,
                        password_hash,created_at,updated_at,password_changed_at)
                    VALUES (?,'pending-retention-' || ? || '@example.invalid','PENDING_VERIFICATION',
                        CURRENT_TIMESTAMP - INTERVAL '40 days','test-hash',CURRENT_TIMESTAMP - INTERVAL '40 days',
                        CURRENT_TIMESTAMP - INTERVAL '40 days',CURRENT_TIMESTAMP - INTERVAL '40 days')
                    """)) {
                statement.setObject(1, pendingId); statement.setString(2, pendingId.toString()); statement.executeUpdate();
            }
            try (var statement = connection.prepareStatement("""
                    INSERT INTO email_verification_token(id,user_id,token_hash,created_at,expires_at)
                    VALUES (?,?,?,CURRENT_TIMESTAMP - INTERVAL '2 days',CURRENT_TIMESTAMP - INTERVAL '1 day')
                    """)) {
                statement.setObject(1, verificationId); statement.setObject(2, pendingId);
                statement.setBytes(3, bytes(verificationId)); statement.executeUpdate();
            }
            try (var statement = connection.prepareStatement("""
                    INSERT INTO password_reset_token(id,user_id,token_hash,credential_version,created_at,expires_at)
                    VALUES (?,?,?,1,CURRENT_TIMESTAMP - INTERVAL '2 days',CURRENT_TIMESTAMP - INTERVAL '1 day')
                    """)) {
                statement.setObject(1, resetId); statement.setObject(2, pendingId);
                statement.setBytes(3, bytes(resetId)); statement.executeUpdate();
            }
            try (var statement = connection.prepareStatement("""
                    INSERT INTO auth_session(id,user_id,token_hash,csrf_token_hash,csrf_token_ciphertext,
                        csrf_encryption_key_id,credential_version,created_at,last_seen_at,idle_expires_at,
                        absolute_expires_at,revoked_at)
                    VALUES (?,?,?,?,?,'csrf-v1',1,CURRENT_TIMESTAMP - INTERVAL '40 days',
                        CURRENT_TIMESTAMP - INTERVAL '40 days',CURRENT_TIMESTAMP + INTERVAL '1 day',
                        CURRENT_TIMESTAMP + INTERVAL '1 day',NULL)
                    """)) {
                statement.setObject(1, sessionId); statement.setObject(2, pendingId);
                statement.setBytes(3, bytes(sessionId)); statement.setBytes(4, bytes(UUID.randomUUID()));
                statement.setBytes(5, bytes(UUID.randomUUID())); statement.executeUpdate();
            }
        }

        new AccountDataCleanup(runtime).clean();
        assertEquals(1, runtime.queryForObject("SELECT count(*) FROM app_user WHERE id=?", Integer.class, pendingId));
        assertEquals(1, runtime.queryForObject("SELECT count(*) FROM email_verification_token WHERE id=?", Integer.class, verificationId));
        assertEquals(1, runtime.queryForObject("SELECT count(*) FROM password_reset_token WHERE id=?", Integer.class, resetId));
        assertEquals(1, runtime.queryForObject("SELECT count(*) FROM auth_session WHERE id=?", Integer.class, sessionId));

        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword);
             var statement = connection.prepareStatement("""
                     UPDATE email_verification_token SET expires_at=CURRENT_TIMESTAMP - INTERVAL '31 days',
                         created_at=CURRENT_TIMESTAMP - INTERVAL '32 days' WHERE id=?
                     """)) {
            statement.setObject(1, verificationId); statement.executeUpdate();
            try (var reset = connection.prepareStatement("""
                    UPDATE password_reset_token SET expires_at=CURRENT_TIMESTAMP - INTERVAL '31 days',
                        created_at=CURRENT_TIMESTAMP - INTERVAL '32 days' WHERE id=?
                    """)) {
                reset.setObject(1, resetId); reset.executeUpdate();
            }
            try (var session = connection.prepareStatement("""
                    UPDATE auth_session SET idle_expires_at=CURRENT_TIMESTAMP - INTERVAL '31 days',
                        absolute_expires_at=CURRENT_TIMESTAMP - INTERVAL '31 days',
                        revoked_at=CURRENT_TIMESTAMP - INTERVAL '31 days' WHERE id=?
                    """)) {
                session.setObject(1, sessionId); session.executeUpdate();
            }
        }
        new AccountDataCleanup(runtime).clean();
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword)) {
            assertEquals(0, runtime.queryForObject("SELECT count(*) FROM app_user WHERE id=?", Integer.class, pendingId));
        }
    }

    @Test
    void cleanupSkipsRowsLockedByConcurrentLifecycleTransaction() throws Exception {
        UUID tokenId = insertVerification("expires_at", "CURRENT_TIMESTAMP - INTERVAL '31 days'");
        try (Connection lifecycle = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword)) {
            lifecycle.setAutoCommit(false);
            try (var lock = lifecycle.prepareStatement("SELECT id FROM email_verification_token WHERE id=? FOR UPDATE")) {
                lock.setObject(1, tokenId);
                try (var result = lock.executeQuery()) { assertTrue(result.next()); }
            }
            runtime.queryForObject("SELECT * FROM cleanup_terminal_identity_records(?)",
                    (rs, row) -> rs.getInt(3), 100);
            assertEquals(1, runtime.queryForObject("SELECT count(*) FROM email_verification_token WHERE id=?", Integer.class, tokenId));
            lifecycle.commit();
        }
        runtime.queryForObject("SELECT * FROM cleanup_terminal_identity_records(?)", (rs, row) -> rs.getInt(3), 100);
        assertEquals(0, runtime.queryForObject("SELECT count(*) FROM email_verification_token WHERE id=?", Integer.class, tokenId));
    }

    @Test
    void rejectsUnboundedOrOutOfRangeCleanupLimits() throws Exception {
        assertInvalidLimit("SELECT * FROM cleanup_terminal_identity_records(NULL)");
        assertInvalidLimit("SELECT * FROM cleanup_terminal_identity_records(0)");
        assertInvalidLimit("SELECT * FROM cleanup_terminal_identity_records(501)");
    }

    private void assertInvalidLimit(String sql) throws Exception {
        SQLException failure = assertThrows(SQLException.class, () -> {
            try (Connection connection = DriverManager.getConnection(url, "makerverse_app",
                    required("MAKERVERSE_TEST_DATABASE_PASSWORD"));
                 var statement = connection.createStatement()) {
                statement.executeQuery(sql).close();
            }
        });
        assertEquals("22023", failure.getSQLState());
    }

    private void seedTerminalRows(int number) {
        for (int i = 0; i < number; i++) {
            UUID id = UUID.randomUUID();
            sessionIds.add(id);
            String terminalSessionTimes = i % 2 == 0
                    ? "CURRENT_TIMESTAMP + INTERVAL '1 day',CURRENT_TIMESTAMP + INTERVAL '1 day',CURRENT_TIMESTAMP - INTERVAL '31 days'"
                    : "CURRENT_TIMESTAMP - INTERVAL '31 days',CURRENT_TIMESTAMP + INTERVAL '1 day',NULL";
            runtime.update("""
                    INSERT INTO auth_session(id,user_id,token_hash,csrf_token_hash,csrf_token_ciphertext,
                        csrf_encryption_key_id,credential_version,created_at,last_seen_at,idle_expires_at,
                        absolute_expires_at,revoked_at)
                    VALUES (?,?,?,?,?,'csrf-v1',1,CURRENT_TIMESTAMP - INTERVAL '40 days',
                        CURRENT_TIMESTAMP - INTERVAL '40 days',""" + terminalSessionTimes + ")",
                    id, userId, bytes(id), bytes(UUID.randomUUID()), bytes(UUID.randomUUID()));
            UUID preAuthId = UUID.randomUUID();
            preAuthIds.add(preAuthId);
            runtime.update("""
                    INSERT INTO pre_auth_session(id,token_hash,csrf_token_hash,csrf_token_ciphertext,
                        csrf_encryption_key_id,created_at,expires_at)
                    VALUES (?,?,?,?, 'csrf-v1', CURRENT_TIMESTAMP - INTERVAL '26 hours', CURRENT_TIMESTAMP - INTERVAL '25 hours')
                    """, preAuthId, bytes(preAuthId), bytes(UUID.randomUUID()), bytes(UUID.randomUUID()));
            verificationIds.add(insertToken("email_verification_token", i));
            resetIds.add(insertToken("password_reset_token", i));
        }
    }

    private void seedBoundaryAndActiveRows() {
        UUID sessionId = UUID.randomUUID();
        sessionIds.add(sessionId);
        runtime.update("""
                INSERT INTO auth_session(id,user_id,token_hash,csrf_token_hash,csrf_token_ciphertext,
                    csrf_encryption_key_id,credential_version,created_at,last_seen_at,idle_expires_at,
                    absolute_expires_at,revoked_at)
                VALUES (?,?,?,?,?,'csrf-v1',1,CURRENT_TIMESTAMP - INTERVAL '30 days',
                    CURRENT_TIMESTAMP - INTERVAL '30 days',CURRENT_TIMESTAMP + INTERVAL '1 day',
                    CURRENT_TIMESTAMP + INTERVAL '1 day',CURRENT_TIMESTAMP - INTERVAL '29 days')
                """, sessionId, userId, bytes(sessionId), bytes(UUID.randomUUID()), bytes(UUID.randomUUID()));
        UUID activePreAuth = UUID.randomUUID();
        preAuthIds.add(activePreAuth);
        runtime.update("INSERT INTO pre_auth_session(id,token_hash,csrf_token_hash,csrf_token_ciphertext,csrf_encryption_key_id,created_at,expires_at) VALUES (?,?,?,?, 'csrf-v1',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '1 day')",
                activePreAuth, bytes(activePreAuth), bytes(UUID.randomUUID()), bytes(UUID.randomUUID()));
        verificationIds.add(insertToken("email_verification_token", 100));
        verificationIds.add(insertToken("email_verification_token", 101));
        resetIds.add(insertToken("password_reset_token", 100));
        resetIds.add(insertToken("password_reset_token", 101));
    }

    private UUID insertToken(String table, int index) {
        UUID id = UUID.randomUUID();
        if (index == 100 || index == 101) {
            String sql = "INSERT INTO " + table + "(id,user_id,token_hash," + ("password_reset_token".equals(table) ? "credential_version," : "")
                    + "created_at,expires_at) VALUES (?,?,?," + ("password_reset_token".equals(table) ? "1," : "")
                    + (index == 101 ? "CURRENT_TIMESTAMP - INTERVAL '40 days',CURRENT_TIMESTAMP - INTERVAL '29 days')"
                            : "CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '1 day')");
            runtime.update(sql, id, userId, bytes(id));
            return id;
        }
        if (index == 102) {
            String exact = "INSERT INTO " + table + "(id,user_id,token_hash," + ("password_reset_token".equals(table) ? "credential_version," : "")
                    + "created_at,expires_at) VALUES (?,?,?," + ("password_reset_token".equals(table) ? "1," : "")
                    + "CURRENT_TIMESTAMP - INTERVAL '40 days',CURRENT_TIMESTAMP - INTERVAL '30 days')";
            runtime.update(exact, id, userId, bytes(id));
            return id;
        }
        String terminal = switch (index % 3) { case 0 -> "expired"; case 1 -> "used"; default -> "revoked"; };
        String sql = "INSERT INTO " + table + "(id,user_id,token_hash," + ("password_reset_token".equals(table) ? "credential_version," : "")
                + "created_at,expires_at,used_at,revoked_at) VALUES (?,?,?," + ("password_reset_token".equals(table) ? "1," : "")
                + "CURRENT_TIMESTAMP - INTERVAL '40 days',"
                + ("expired".equals(terminal) ? "CURRENT_TIMESTAMP - INTERVAL '31 days'" : "CURRENT_TIMESTAMP + INTERVAL '1 day'") + ","
                + ("used".equals(terminal) ? "CURRENT_TIMESTAMP - INTERVAL '31 days'" : "NULL") + ","
                + ("revoked".equals(terminal) ? "CURRENT_TIMESTAMP - INTERVAL '31 days'" : "NULL") + ")";
        runtime.update(sql, id, userId, bytes(id));
        return id;
    }

    private UUID insertVerification(String expiryColumn, String expiryExpression) {
        if (!"expires_at".equals(expiryColumn) || !expiryExpression.matches("CURRENT_TIMESTAMP - INTERVAL '31 days'"))
            throw new IllegalArgumentException("test fixture SQL is not allowlisted");
        UUID id = UUID.randomUUID();
        runtime.update("INSERT INTO email_verification_token(id,user_id,token_hash,created_at,expires_at) VALUES (?,?,?,CURRENT_TIMESTAMP - INTERVAL '40 days',CURRENT_TIMESTAMP - INTERVAL '31 days')",
                id, userId, bytes(id));
        return id;
    }

    private int count(String table) {
        if (!java.util.Set.of("auth_session", "pre_auth_session", "email_verification_token", "password_reset_token").contains(table))
            throw new IllegalArgumentException("unknown test table");
        List<UUID> ids = switch (table) {
            case "auth_session" -> sessionIds;
            case "pre_auth_session" -> preAuthIds;
            case "email_verification_token" -> verificationIds;
            default -> resetIds;
        };
        String markers = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        return runtime.queryForObject("SELECT count(*) FROM " + table + " WHERE id IN (" + markers + ")",
                Integer.class, ids.toArray());
    }

    private void assertBatch(int expectedSessions, int expectedPreAuth, int expectedVerification, int expectedReset) {
        int[] counts = runtime.queryForObject("SELECT * FROM cleanup_terminal_identity_records(?)",
                (rs, row) -> new int[]{rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4)}, 3);
        assertEquals(expectedSessions, counts[0]);
        assertEquals(expectedPreAuth, counts[1]);
        assertEquals(expectedVerification, counts[2]);
        assertEquals(expectedReset, counts[3]);
    }

    private UUID insertTerminalToken(Connection connection, String table, String terminalColumn) throws SQLException {
        if (!java.util.Set.of("email_verification_token", "password_reset_token").contains(table)
                || !java.util.Set.of("used_at", "revoked_at").contains(terminalColumn))
            throw new IllegalArgumentException("test token SQL is not allowlisted");
        UUID id = UUID.randomUUID();
        if ("password_reset_token".equals(table)) resetIds.add(id); else verificationIds.add(id);
        String sql = "INSERT INTO " + table + "(id,user_id,token_hash," +
                ("password_reset_token".equals(table) ? "credential_version," : "") +
                "created_at,expires_at," + terminalColumn + ") VALUES (?,?,?," +
                ("password_reset_token".equals(table) ? "1," : "") +
                "CURRENT_TIMESTAMP - INTERVAL '31 days',CURRENT_TIMESTAMP + INTERVAL '1 day'," +
                "CURRENT_TIMESTAMP - INTERVAL '30 days' + INTERVAL '1 millisecond')";
        try (var insert = connection.prepareStatement(sql)) {
            insert.setObject(1, id); insert.setObject(2, userId); insert.setBytes(3, bytes(id));
            insert.executeUpdate();
        }
        return id;
    }

    private static void setTerminalAtCutoff(Connection connection, String table, String column, UUID id)
            throws SQLException {
        if (!java.util.Set.of("email_verification_token", "password_reset_token").contains(table)
                || !java.util.Set.of("used_at", "revoked_at").contains(column))
            throw new IllegalArgumentException("test cutoff SQL is not allowlisted");
        try (var update = connection.prepareStatement("UPDATE " + table +
                " SET " + column + "=CURRENT_TIMESTAMP - INTERVAL '30 days' WHERE id=?")) {
            update.setObject(1, id); update.executeUpdate();
        }
    }

    private static int[] cleanupCounts(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT * FROM cleanup_terminal_identity_records(100)")) {
            assertTrue(result.next());
            return new int[]{result.getInt(1), result.getInt(2), result.getInt(3), result.getInt(4)};
        }
    }

    private static int count(Connection connection, String table, UUID id) throws SQLException {
        if (!java.util.Set.of("pre_auth_session", "email_verification_token", "password_reset_token").contains(table))
            throw new IllegalArgumentException("test count table is not allowlisted");
        try (var statement = connection.prepareStatement("SELECT count(*) FROM " + table + " WHERE id=?")) {
            statement.setObject(1, id);
            try (var result = statement.executeQuery()) { result.next(); return result.getInt(1); }
        }
    }

    private static byte[] bytes(UUID id) { return id.toString().getBytes(StandardCharsets.US_ASCII); }
    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalStateException("missing test environment variable " + key);
        return value;
    }
}
