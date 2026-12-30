package com.makerverse.platform.security;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/** Checks current authority on each use. No cached status or application-managed revocation list. */
public final class RevocationCheckedCursorKeys implements CursorTokenCipher.KeyProvider {
    private final CursorTokenCipher.KeyProvider keys;
    private final CursorKeyStatusAuthority authority;

    public RevocationCheckedCursorKeys(CursorTokenCipher.KeyProvider keys, CursorKeyStatusAuthority authority) {
        this.keys = Objects.requireNonNull(keys);
        this.authority = Objects.requireNonNull(authority);
    }

    @Override public CursorTokenCipher.ActiveKey activeKey() {
        var active = keys.activeKey();
        if (active == null || status(active.keyId()) != CursorKeyStatusAuthority.Status.ACTIVE)
            throw new CursorTokenCipher.KeyUnavailable();
        return active;
    }

    @Override public Optional<byte[]> keyForDecryption(String keyId) {
        var status = status(keyId);
        if (status != CursorKeyStatusAuthority.Status.ACTIVE && status != CursorKeyStatusAuthority.Status.DECRYPT_ONLY)
            return Optional.empty();
        return keys.keyForDecryption(keyId);
    }

    private CursorKeyStatusAuthority.Status status(String id) {
        try { return Objects.requireNonNull(authority.status(id)); }
        catch (RuntimeException unavailable) { throw new CursorTokenCipher.KeyUnavailable(); }
    }
}
