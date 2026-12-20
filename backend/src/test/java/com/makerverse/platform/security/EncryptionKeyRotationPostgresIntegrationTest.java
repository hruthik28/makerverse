package com.makerverse.platform.security;

import com.makerverse.MakerverseApplication;
import com.makerverse.identity.CsrfTokenCipher;
import com.makerverse.identity.DeliverySecretCipher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.security.SecureRandom;
import java.sql.DriverManager;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** Key-ring rotation and startup validation against only the sanctioned disposable PostgreSQL database. */
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DISPOSABLE_DATABASES", matches = "true")
class EncryptionKeyRotationPostgresIntegrationTest {
    private final UUID userId = UUID.randomUUID();
    private final UUID oldPreAuthId = UUID.randomUUID();
    private final UUID newPreAuthId = UUID.randomUUID();
    private final UUID oldVerificationId = UUID.randomUUID();
    private final UUID newVerificationId = UUID.randomUUID();
    private final UUID oldOutboxId = UUID.randomUUID();
    private final UUID newOutboxId = UUID.randomUUID();
    private String databaseUrl;
    private String migratorPassword;
    private String appPassword;

    @BeforeEach
    void createDisposableOwner() throws Exception {
        databaseUrl = required("MAKERVERSE_TEST_DATABASE_URL");
        appPassword = required("MAKERVERSE_TEST_DATABASE_PASSWORD");
        migratorPassword = required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        try (var connection = DriverManager.getConnection(databaseUrl, "makerverse_migrator", migratorPassword);
             var statement = connection.prepareStatement("""
                     INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,
                         registration_expires_at,password_hash,credential_version,created_at,updated_at,password_changed_at)
                     VALUES (?,'key-rotation-' || ? || '@example.invalid','ACTIVE',CURRENT_TIMESTAMP,
                         NULL,'test-only-hash',1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                     """)) {
            statement.setObject(1, userId); statement.setString(2, userId.toString()); statement.executeUpdate();
        }
    }

    @AfterEach
    void removeDisposableRecords() throws Exception {
        if (databaseUrl == null) return;
        try (var connection = DriverManager.getConnection(databaseUrl, "makerverse_migrator", migratorPassword)) {
            for (UUID id : new UUID[]{oldOutboxId, newOutboxId}) {
                try (var statement = connection.prepareStatement("DELETE FROM auth_email_outbox WHERE id=?")) {
                    statement.setObject(1, id); statement.executeUpdate();
                }
            }
            for (UUID id : new UUID[]{oldPreAuthId, newPreAuthId}) {
                try (var statement = connection.prepareStatement("DELETE FROM pre_auth_session WHERE id=?")) {
                    statement.setObject(1, id); statement.executeUpdate();
                }
            }
            try (var statement = connection.prepareStatement("DELETE FROM app_user WHERE id=?")) {
                statement.setObject(1, userId); statement.executeUpdate();
            }
        }
    }

    @Test
    void persistedCsrfAndOutboxCiphertextSurvivesContextRestartAndRejectsMissingRetainedKeys() {
        String oldCsrfKey = randomKey();
        String newCsrfKey = randomKey();
        String oldOutboxKey = randomKey();
        String newOutboxKey = randomKey();
        byte[] oldCsrfPlaintext = "csrf-retained-across-context-restart".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        String oldOutboxPlaintext = "outbox-retained-across-context-restart";
        byte[] newCsrfPlaintext = "csrf-written-after-rotation".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        String newOutboxPlaintext = "outbox-written-after-rotation";

        try (ConfigurableApplicationContext former = startContext(properties(
                "csrf-former", oldCsrfKey, "", "outbox-former", oldOutboxKey, ""))) {
            CsrfTokenCipher csrf = csrfCipher(former);
            DeliverySecretCipher outbox = former.getBean(DeliverySecretCipher.class);
            assertEquals("csrf-former", csrf.activeKeyId());
            assertEquals("outbox-former", outbox.keyId());
            byte[] oldCsrfCiphertext = csrf.encrypt(oldCsrfPlaintext);
            byte[] oldOutboxCiphertext = outbox.encrypt(oldOutboxPlaintext);
            insertPreAuth(former, oldPreAuthId, "csrf-former", oldCsrfCiphertext);
            insertOutbox(former, oldVerificationId, oldOutboxId, "outbox-former", oldOutboxCiphertext);
            assertArrayEquals(oldCsrfCiphertext, readBytes(former, "pre_auth_session", "csrf_token_ciphertext", oldPreAuthId));
            assertArrayEquals(oldOutboxCiphertext, readBytes(former, "auth_email_outbox", "encrypted_delivery_secret", oldOutboxId));
        }

        String csrfPrevious = "csrf-former=" + oldCsrfKey;
        String outboxPrevious = "outbox-former=" + oldOutboxKey;
        try (ConfigurableApplicationContext rotated = startContext(properties(
                "csrf-current", newCsrfKey, csrfPrevious, "outbox-current", newOutboxKey, outboxPrevious))) {
            // This is a newly built servlet application context. Its startup validator has already checked
            // the persisted old key IDs before these reads occur.
            CsrfTokenCipher csrf = csrfCipher(rotated);
            DeliverySecretCipher outbox = rotated.getBean(DeliverySecretCipher.class);
            assertEquals("csrf-current", csrf.activeKeyId());
            assertEquals("outbox-current", outbox.keyId());

            String storedCsrfKey = readString(rotated, "pre_auth_session", "csrf_encryption_key_id", oldPreAuthId);
            byte[] storedCsrfCiphertext = readBytes(rotated, "pre_auth_session", "csrf_token_ciphertext", oldPreAuthId);
            assertEquals("csrf-former", storedCsrfKey);
            assertArrayEquals(oldCsrfPlaintext, csrf.decrypt(storedCsrfKey, storedCsrfCiphertext));
            String storedOutboxKey = readString(rotated, "auth_email_outbox", "encryption_key_id", oldOutboxId);
            byte[] storedOutboxCiphertext = readBytes(rotated, "auth_email_outbox", "encrypted_delivery_secret", oldOutboxId);
            assertEquals("outbox-former", storedOutboxKey);
            assertEquals(oldOutboxPlaintext, outbox.decrypt(storedOutboxKey, storedOutboxCiphertext));

            byte[] newCsrfCiphertext = csrf.encrypt(newCsrfPlaintext);
            byte[] newOutboxCiphertext = outbox.encrypt(newOutboxPlaintext);
            insertPreAuth(rotated, newPreAuthId, csrf.activeKeyId(), newCsrfCiphertext);
            insertOutbox(rotated, newVerificationId, newOutboxId, outbox.keyId(), newOutboxCiphertext);
            assertEquals("csrf-current", readString(rotated, "pre_auth_session", "csrf_encryption_key_id", newPreAuthId));
            assertArrayEquals(newCsrfPlaintext, csrf.decrypt("csrf-current",
                    readBytes(rotated, "pre_auth_session", "csrf_token_ciphertext", newPreAuthId)));
            assertEquals("outbox-current", readString(rotated, "auth_email_outbox", "encryption_key_id", newOutboxId));
            assertEquals(newOutboxPlaintext, outbox.decrypt("outbox-current",
                    readBytes(rotated, "auth_email_outbox", "encrypted_delivery_secret", newOutboxId)));
        }

        assertStartupRejected(properties("csrf-current", newCsrfKey, "",
                "outbox-current", newOutboxKey, outboxPrevious), "Retained CSRF ciphertext");
        assertStartupRejected(properties("csrf-current", newCsrfKey, csrfPrevious,
                "outbox-current", newOutboxKey, ""), "Retained EMAIL_OUTBOX ciphertext");
    }

    private void insertPreAuth(ConfigurableApplicationContext context, UUID id, String keyId, byte[] ciphertext) {
        context.getBean(JdbcTemplate.class).update("""
                INSERT INTO pre_auth_session(id,token_hash,csrf_token_hash,csrf_token_ciphertext,
                    csrf_encryption_key_id,created_at,expires_at)
                VALUES (?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '1 day')
                """, id, bytes(id), bytes(UUID.randomUUID()), ciphertext, keyId);
    }

    private void insertOutbox(ConfigurableApplicationContext context, UUID tokenId, UUID outboxId,
                              String keyId, byte[] ciphertext) {
        JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
        jdbc.update("""
                INSERT INTO email_verification_token(id,user_id,token_hash,created_at,expires_at)
                VALUES (?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '2 days')
                """, tokenId, userId, bytes(tokenId));
        jdbc.update("""
                INSERT INTO auth_email_outbox(id,user_id,message_kind,verification_token_id,
                    password_reset_token_id,encrypted_delivery_secret,encryption_key_id,
                    payload_format_version,status,created_at,available_at,expires_at)
                VALUES (?,?, 'VERIFY_EMAIL', ?,NULL,?,?,1,'PENDING',CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '1 day')
                """, outboxId, userId, tokenId, ciphertext, keyId);
    }

    private byte[] readBytes(ConfigurableApplicationContext context, String table, String column, UUID id) {
        allow(table, column);
        return context.getBean(JdbcTemplate.class).queryForObject(
                "SELECT " + column + " FROM " + table + " WHERE id=?", byte[].class, id);
    }

    private String readString(ConfigurableApplicationContext context, String table, String column, UUID id) {
        allow(table, column);
        return context.getBean(JdbcTemplate.class).queryForObject(
                "SELECT " + column + " FROM " + table + " WHERE id=?", String.class, id);
    }

    private static void allow(String table, String column) {
        if (!Map.of("pre_auth_session", java.util.Set.of("csrf_token_ciphertext", "csrf_encryption_key_id"),
                "auth_email_outbox", java.util.Set.of("encrypted_delivery_secret", "encryption_key_id"))
                .getOrDefault(table, java.util.Set.of()).contains(column))
            throw new IllegalArgumentException("key-rotation test SQL is not allowlisted");
    }

    private ConfigurableApplicationContext startContext(Map<String, Object> properties) {
        return new SpringApplicationBuilder(MakerverseApplication.class)
                .web(WebApplicationType.SERVLET)
                .initializers(context -> context.getEnvironment().getPropertySources().addFirst(
                        new MapPropertySource("keyRotationPostgresTest", new HashMap<>(properties))))
                .run();
    }

    private void assertStartupRejected(Map<String, Object> properties, String expectedCause) {
        try (ConfigurableApplicationContext unexpectedlyStarted = startContext(properties)) {
            unexpectedlyStarted.close();
            fail("application context started despite missing retained key");
        } catch (RuntimeException failure) {
            StringBuilder messages = new StringBuilder();
            for (Throwable cause = failure; cause != null; cause = cause.getCause())
                messages.append(cause.getMessage()).append('\n');
            assertTrue(messages.toString().contains(expectedCause),
                    "startup must fail for the retained key domain, without exposing key material");
        }
    }

    private Map<String, Object> properties(String csrfId, String csrfKey, String csrfPrevious,
                                            String outboxId, String outboxKey, String outboxPrevious) {
        Map<String, Object> properties = new HashMap<>();
        properties.put("spring.datasource.url", databaseUrl);
        properties.put("spring.datasource.username", "makerverse_app");
        properties.put("spring.datasource.password", appPassword);
        properties.put("spring.flyway.enabled", "false");
        properties.put("spring.main.banner-mode", "off");
        properties.put("server.address", "127.0.0.1");
        properties.put("server.port", "0");
        properties.put("makerverse.security.allowed-origin", "https://key-rotation-test.makerverse.invalid");
        properties.put("makerverse.security.csrf.active-key-id", csrfId);
        properties.put("makerverse.security.csrf.active-key", csrfKey);
        // The E2E test database is shared across the backend suite. Other tests
        // retain rows under these test-only key IDs, so this context must retain
        // those decrypt-only keys while it exercises its independent rotation.
        properties.put("makerverse.security.csrf.decryption-keys", withRetainedKeys(csrfPrevious,
                "integration-v1=" + required("MAKERVERSE_TEST_CSRF_KEY"),
                "csrf-v1=" + required("MAKERVERSE_TEST_CSRF_KEY")));
        properties.put("makerverse.security.rate-limit.hmac-key", randomKey());
        properties.put("makerverse.email.outbox-key-id", outboxId);
        properties.put("makerverse.email.outbox-key", outboxKey);
        properties.put("makerverse.email.outbox-decryption-keys", withRetainedKeys(outboxPrevious,
                "integration-outbox-v1=" + required("MAKERVERSE_TEST_OUTBOX_KEY")));
        properties.put("makerverse.email.dispatch.enabled", "false");
        properties.put("logging.level.root", "ERROR");
        return properties;
    }

    private static String withRetainedKeys(String configured, String... retained) {
        java.util.LinkedHashSet<String> entries = new java.util.LinkedHashSet<>();
        if (configured != null && !configured.isBlank())
            entries.addAll(java.util.List.of(configured.split(";", -1)));
        entries.addAll(java.util.List.of(retained));
        return String.join(";", entries);
    }

    private static CsrfTokenCipher csrfCipher(ConfigurableApplicationContext context) {
        // Mirrors the servlet controller construction from the restarted context's effective configuration.
        var environment = context.getEnvironment();
        return new CsrfTokenCipher(
                environment.getRequiredProperty("makerverse.security.csrf.active-key-id"),
                environment.getRequiredProperty("makerverse.security.csrf.active-key"),
                environment.getProperty("makerverse.security.csrf.decryption-keys", ""));
    }

    private static String randomKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    private static byte[] bytes(UUID id) { return id.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII); }
    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalStateException("missing test environment variable " + key);
        return value;
    }
}
