package com.makerverse.identity;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Validates key-ring configuration and ensures every retained ciphertext remains decryptable. */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class EncryptionKeyConfigurationValidator implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final EncryptionKeyRing csrfKeys;
    private final EncryptionKeyRing outboxKeys;

    public EncryptionKeyConfigurationValidator(
            JdbcTemplate jdbc,
            @Value("${makerverse.security.csrf.active-key-id:}") String csrfActiveId,
            @Value("${makerverse.security.csrf.active-key:}") String csrfActiveKey,
            @Value("${makerverse.security.csrf.decryption-keys:}") String csrfPreviousKeys,
            @Value("${makerverse.email.outbox-key-id:}") String outboxActiveId,
            @Value("${makerverse.email.outbox-key:}") String outboxActiveKey,
            @Value("${makerverse.email.outbox-decryption-keys:}") String outboxPreviousKeys) {
        this.jdbc = jdbc;
        try {
            this.csrfKeys = new EncryptionKeyRing(csrfActiveId, csrfActiveKey, csrfPreviousKeys);
            this.outboxKeys = new EncryptionKeyRing(outboxActiveId, outboxActiveKey, outboxPreviousKeys);
            this.csrfKeys.requireConfigured();
            this.outboxKeys.requireConfigured();
        } catch (EncryptionKeyRing.InvalidConfiguration invalid) {
            throw new IllegalStateException("Encryption key-ring configuration is invalid.");
        }
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.query("""
                SELECT 'CSRF' AS purpose, csrf_encryption_key_id AS key_id FROM auth_session
                UNION ALL
                SELECT 'CSRF', csrf_encryption_key_id FROM pre_auth_session
                UNION ALL
                SELECT 'EMAIL_OUTBOX', encryption_key_id FROM auth_email_outbox
                 WHERE encrypted_delivery_secret IS NOT NULL
                """, (rs, row) -> {
            String purpose = rs.getString(1);
            String keyId = rs.getString(2);
            boolean available = "CSRF".equals(purpose)
                    ? csrfKeys.contains(keyId) : outboxKeys.contains(keyId);
            if (!available) throw new IllegalStateException(
                    "Retained " + purpose + " ciphertext requires an unavailable encryption key identifier.");
            return null;
        });
    }
}
