package com.makerverse.platform.security;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RevocationCheckedCursorKeysTest {
    @Test void enforcesEveryStatusWithoutCachingOrAllocatingNoncesForRevokedKeys() {
        var state = new AtomicReference<>(CursorKeyStatusAuthority.Status.ACTIVE);
        var checks = new AtomicInteger();
        var nonces = new AtomicInteger();
        var keys = new CursorTokenCipher.KeyProvider() {
            public CursorTokenCipher.ActiveKey activeKey() { return new CursorTokenCipher.ActiveKey("key_1", new byte[32]); }
            public Optional<byte[]> keyForDecryption(String id) { return "key_1".equals(id) ? Optional.of(new byte[32]) : Optional.empty(); }
        };
        var checked = new RevocationCheckedCursorKeys(keys, id -> {
            checks.incrementAndGet();
            if (state.get() == null) throw new IllegalStateException();
            return state.get();
        });
        var cipher = new CursorTokenCipher(checked, id -> { nonces.incrementAndGet(); return new byte[12]; });
        String token = cipher.seal(new byte[]{1, 2, 3});
        assertArrayEquals(new byte[]{1, 2, 3}, cipher.open(token));
        state.set(CursorKeyStatusAuthority.Status.DECRYPT_ONLY);
        assertArrayEquals(new byte[]{1, 2, 3}, cipher.open(token));
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> cipher.seal(new byte[]{1}));
        state.set(CursorKeyStatusAuthority.Status.REVOKED);
        assertThrows(CursorTokenCipher.InvalidCursor.class, () -> cipher.open(token));
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> cipher.seal(new byte[]{1}));
        state.set(null);
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> cipher.open(token));
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> cipher.seal(new byte[]{1}));
        assertEquals(1, nonces.get());
        assertEquals(8, checks.get());
    }
}
