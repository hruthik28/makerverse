package com.makerverse.identity;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CsrfTokenCipherTest {
    private static final String KEY_ID = "test-key-v1";
    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void encryptedTokenRoundTripsWithoutStoringPlaintext() {
        CsrfTokenCipher cipher = new CsrfTokenCipher(KEY_ID, KEY);
        byte[] token = "synthetic-csrf-token".getBytes(java.nio.charset.StandardCharsets.UTF_8);

        byte[] ciphertext = cipher.encrypt(token);

        assertNotEquals(Arrays.toString(token), Arrays.toString(ciphertext));
        assertArrayEquals(token, cipher.decrypt(KEY_ID, ciphertext));
    }

    @Test
    void authenticatedEncryptionRejectsTamperedCiphertext() {
        CsrfTokenCipher cipher = new CsrfTokenCipher(KEY_ID, KEY);
        byte[] ciphertext = cipher.encrypt("token".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        ciphertext[ciphertext.length - 1] ^= 1;

        assertThrows(CsrfTokenCipher.InvalidCiphertext.class, () -> cipher.decrypt(KEY_ID, ciphertext));
    }

    @Test
    void missingOrInvalidDeploymentKeyFailsClosed() {
        CsrfTokenCipher cipher = new CsrfTokenCipher("", "");

        assertThrows(CsrfTokenCipher.KeyUnavailable.class,
                () -> cipher.encrypt("token".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    void rotationKeepsOldCsrfCiphertextReadableAndEncryptsOnlyWithActiveKey() {
        String oldKey = Base64.getEncoder().encodeToString(new byte[32]);
        byte[] plain = "old-csrf-token".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] oldCiphertext = new CsrfTokenCipher("csrf-old", oldKey).encrypt(plain);
        byte[] newBytes = new byte[32];
        newBytes[0] = 1;
        String newKey = Base64.getEncoder().encodeToString(newBytes);
        var rotating = new CsrfTokenCipher("csrf-new", newKey, "csrf-old=" + oldKey);

        byte[] newCiphertext = rotating.encrypt("new-token".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertArrayEquals(plain, rotating.decrypt("csrf-old", oldCiphertext));
        assertArrayEquals("new-token".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                rotating.decrypt("csrf-new", newCiphertext));
        assertThrows(CsrfTokenCipher.KeyUnavailable.class, () -> rotating.decrypt("unknown", oldCiphertext));
        assertThrows(CsrfTokenCipher.InvalidCiphertext.class, () -> rotating.decrypt("csrf-old", new byte[]{1}));
    }
}
