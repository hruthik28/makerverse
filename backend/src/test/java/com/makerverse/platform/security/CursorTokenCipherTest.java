package com.makerverse.platform.security;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CursorTokenCipherTest {
    private static final byte[] CLAIMS = "{\"version\":1,\"resource\":{\"kind\":\"owner-project-collection\"}}"
            .getBytes(StandardCharsets.UTF_8);

    @Test
    void usesActiveKeyAndExactVersionedAesGcmFraming() {
        TestKeys keys = new TestKeys("active_v1", key(1));
        CursorTokenCipher cipher = new CursorTokenCipher(keys, new TestNonces());

        String first = cipher.seal(CLAIMS);
        String second = cipher.seal(CLAIMS);

        assertTrue(first.startsWith("v1.active_v1."));
        assertEquals(3, first.split("\\.", -1).length);
        assertTrue(!first.endsWith("="));
        assertNotEquals(first, second, "fresh 96-bit nonces make repeated token issuance distinct");
        assertArrayEquals(CLAIMS, cipher.open(first));
        assertArrayEquals(CLAIMS, cipher.open(second));
    }

    @Test
    void previousKeyDecryptsAfterActiveKeyRotationAndRevocationFailsClosed() {
        byte[] oldKey = key(2);
        CursorTokenCipher former = new CursorTokenCipher(new TestKeys("previous_v1", oldKey), new TestNonces());
        String priorToken = former.seal(CLAIMS);

        TestKeys rotatedKeys = new TestKeys("current_v2", key(3));
        rotatedKeys.add("previous_v1", oldKey);
        CursorTokenCipher rotated = new CursorTokenCipher(rotatedKeys, new TestNonces());
        assertTrue(rotated.seal(CLAIMS).startsWith("v1.current_v2."));
        assertArrayEquals(CLAIMS, rotated.open(priorToken));

        rotatedKeys.remove("previous_v1");
        assertThrows(CursorTokenCipher.InvalidCursor.class, () -> rotated.open(priorToken));
    }

    @Test
    void tamperingMalformedFramingAndAuthenticatedKeyIdChangesFailClosed() {
        TestKeys keys = new TestKeys("key_a", key(4));
        keys.add("key_b", key(5));
        CursorTokenCipher cipher = new CursorTokenCipher(keys, new TestNonces());
        String token = cipher.seal(CLAIMS);
        String[] parts = token.split("\\.", -1);
        byte[] encrypted = java.util.Base64.getUrlDecoder().decode(parts[2]);
        encrypted[encrypted.length - 1] ^= 1;
        String modified = "v1.key_a." + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(encrypted);

        assertThrows(CursorTokenCipher.InvalidCursor.class, () -> cipher.open(modified));
        assertThrows(CursorTokenCipher.InvalidCursor.class, () -> cipher.open("v2.key_a." + parts[2]));
        assertThrows(CursorTokenCipher.InvalidCursor.class, () -> cipher.open("v1.key_a." + parts[2] + "="));
        assertThrows(CursorTokenCipher.InvalidCursor.class, () -> cipher.open("v1.." + parts[2]));
        assertThrows(CursorTokenCipher.InvalidCursor.class, () -> cipher.open("v1.key.a." + parts[2]));
        assertThrows(CursorTokenCipher.InvalidCursor.class,
                () -> cipher.open("v1.key_b." + parts[2]), "key ID is authenticated by AAD");
    }

    @Test
    void unknownKeyIsAnInvalidCursorButUnavailableProviderFailsAsSecurityControlFailure() {
        CursorTokenCipher cipher = new CursorTokenCipher(new TestKeys("active", key(6)), new TestNonces());
        String valid = cipher.seal(CLAIMS);
        String[] parts = valid.split("\\.", -1);
        assertThrows(CursorTokenCipher.InvalidCursor.class, () -> cipher.open("v1.retired." + parts[2]));
        CursorTokenCipher.KeyProvider unavailable = new CursorTokenCipher.KeyProvider() {
            @Override public CursorTokenCipher.ActiveKey activeKey() { throw new IllegalStateException(); }
            @Override public Optional<byte[]> keyForDecryption(String keyId) { throw new IllegalStateException(); }
        };
        CursorTokenCipher unavailableCipher = new CursorTokenCipher(unavailable, ignored -> { throw new IllegalStateException(); });
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> unavailableCipher.seal(CLAIMS));
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> unavailableCipher.open(valid));
    }

    @Test
    void rejectsEmptyClaimsAndInvalidActiveKeyConfiguration() {
        CursorTokenCipher cipher = new CursorTokenCipher(new TestKeys("active", key(7)), new TestNonces());
        assertThrows(IllegalArgumentException.class, () -> cipher.seal(null));
        assertThrows(IllegalArgumentException.class, () -> cipher.seal(new byte[0]));
        assertThrows(CursorTokenCipher.KeyUnavailable.class,
                () -> new CursorTokenCipher(new TestKeys("bad.id", key(7)), new TestNonces()).seal(CLAIMS));
        assertThrows(CursorTokenCipher.KeyUnavailable.class,
                () -> new CursorTokenCipher(new TestKeys("active", new byte[16]), new TestNonces()).seal(CLAIMS));
    }

    @Test
    void rejectsOversizedKeyIdsBeforeConsultingTheDecryptionProvider() {
        String maximum = "a".repeat(64);
        CursorTokenCipher valid = new CursorTokenCipher(new TestKeys(maximum, key(9)), new TestNonces());
        String token = valid.seal(CLAIMS);
        assertArrayEquals(CLAIMS, valid.open(token));

        CursorTokenCipher.KeyProvider neverResolve = new CursorTokenCipher.KeyProvider() {
            @Override public CursorTokenCipher.ActiveKey activeKey() {
                throw new AssertionError("Unexpected active key lookup");
            }
            @Override public Optional<byte[]> keyForDecryption(String keyId) {
                throw new AssertionError("Malformed key ID reached provider");
            }
        };
        CursorTokenCipher guarded = new CursorTokenCipher(neverResolve, new TestNonces());
        String payload = token.substring(token.lastIndexOf('.') + 1);
        assertThrows(CursorTokenCipher.InvalidCursor.class,
                () -> guarded.open("v1." + maximum + "a." + payload));
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> new CursorTokenCipher(
                new TestKeys(maximum + "a", key(9)), new TestNonces()).seal(CLAIMS));
    }

    @Test
    void nonceProviderFailureAndWrongNonceLengthFailClosed() {
        TestKeys keys = new TestKeys("active", key(8));
        assertThrows(CursorTokenCipher.NonceUnavailable.class,
                () -> new CursorTokenCipher(keys, ignored -> { throw new IllegalStateException(); }).seal(CLAIMS));
        assertThrows(CursorTokenCipher.NonceUnavailable.class,
                () -> new CursorTokenCipher(keys, ignored -> new byte[11]).seal(CLAIMS));
    }

    private static byte[] key(int seed) {
        byte[] value = new byte[32];
        for (int i = 0; i < value.length; i++) value[i] = (byte) (seed + i);
        return value;
    }

    private static final class TestKeys implements CursorTokenCipher.KeyProvider {
        private final String activeId;
        private final byte[] activeKey;
        private final Map<String, byte[]> decryption = new HashMap<>();
        private TestKeys(String activeId, byte[] activeKey) {
            this.activeId = activeId;
            this.activeKey = activeKey.clone();
            add(activeId, activeKey);
        }
        private void add(String id, byte[] key) { decryption.put(id, key.clone()); }
        private void remove(String id) { decryption.remove(id); }
        @Override public CursorTokenCipher.ActiveKey activeKey() {
            return new CursorTokenCipher.ActiveKey(activeId, activeKey);
        }
        @Override public Optional<byte[]> keyForDecryption(String keyId) {
            byte[] value = decryption.get(keyId);
            return value == null ? Optional.empty() : Optional.of(value.clone());
        }
    }

    private static final class TestNonces implements CursorTokenCipher.NonceProvider {
        private final AtomicLong counter = new AtomicLong();
        @Override public byte[] nextNonce(String keyId) {
            byte[] nonce = new byte[12];
            java.nio.ByteBuffer.wrap(nonce).putLong(counter.incrementAndGet());
            return nonce;
        }
    }
}
