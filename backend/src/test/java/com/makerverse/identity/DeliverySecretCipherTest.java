package com.makerverse.identity;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class DeliverySecretCipherTest {
    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void encryptedOutboxSecretRoundTripsAndIsNotStoredAsPlaintext() {
        var cipher = new DeliverySecretCipher("test-v1", KEY);
        String token = "a-single-use-mail-token-value";
        byte[] encrypted = cipher.encrypt(token);
        assertNotEquals(token, new String(encrypted));
        assertEquals(token, cipher.decrypt("test-v1", encrypted));
    }

    @Test
    void authenticatesKeyIdentityAndCiphertext() {
        var cipher = new DeliverySecretCipher("test-v1", KEY);
        byte[] envelope = cipher.encrypt("token");
        envelope[envelope.length - 1] ^= 1;
        assertThrows(DeliverySecretCipher.InvalidCiphertext.class, () -> cipher.decrypt("test-v1", envelope));
        assertThrows(DeliverySecretCipher.KeyUnavailable.class,
                () -> cipher.decrypt("old-key", cipher.encrypt("token")));
    }

    @Test
    void failsClosedWithoutAConfiguredDedicatedKey() {
        var cipher = new DeliverySecretCipher("", "");
        assertThrows(DeliverySecretCipher.KeyUnavailable.class, cipher::requireConfigured);
        assertThrows(DeliverySecretCipher.KeyUnavailable.class, () -> cipher.encrypt("token"));
    }

    @Test
    void rotationWritesWithOneActiveKeyAndContinuesDecryptingRetainedOldCiphertext() {
        String oldKey = Base64.getEncoder().encodeToString(new byte[32]);
        byte[] oldEnvelope = new DeliverySecretCipher("outbox-old", oldKey).encrypt("retained-token");
        byte[] newBytes = new byte[32];
        newBytes[0] = 1;
        String newKey = Base64.getEncoder().encodeToString(newBytes);
        var rotating = new DeliverySecretCipher("outbox-new", newKey, "outbox-old=" + oldKey);

        byte[] newEnvelope = rotating.encrypt("new-token");

        assertEquals("outbox-new", rotating.keyId());
        assertEquals("retained-token", rotating.decrypt("outbox-old", oldEnvelope));
        assertEquals("new-token", rotating.decrypt("outbox-new", newEnvelope));
        assertThrows(DeliverySecretCipher.KeyUnavailable.class, () -> rotating.decrypt("unknown", oldEnvelope));
        assertThrows(DeliverySecretCipher.InvalidCiphertext.class,
                () -> rotating.decrypt("outbox-old", new byte[]{1, 2, 3}));
    }

    @Test
    void rejectsMalformedOrDuplicatePreviousKeyConfiguration() {
        assertThrows(DeliverySecretCipher.KeyUnavailable.class,
                () -> new DeliverySecretCipher("active", KEY, "active=" + KEY));
        assertThrows(DeliverySecretCipher.KeyUnavailable.class,
                () -> new DeliverySecretCipher("active", KEY, "old=not-base64"));
    }
}
