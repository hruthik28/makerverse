package com.makerverse.platform.security;

import org.springframework.jdbc.core.JdbcTemplate;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Objects;
import java.util.regex.Pattern;

/** Allocates nonces from the durable, database-owned counter without granting direct sequence access. */
public final class PostgresCursorNonceProvider implements CursorTokenCipher.NonceProvider {
    private static final Pattern KEY_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private final JdbcTemplate jdbc;
    private final SecureRandom random;

    public PostgresCursorNonceProvider(JdbcTemplate jdbc, SecureRandom random) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.random = Objects.requireNonNull(random, "random");
    }

    @Override
    public byte[] nextNonce(String keyId) {
        if (keyId == null || !KEY_ID.matcher(keyId).matches()) {
            throw new CursorTokenCipher.NonceUnavailable();
        }
        byte[] candidatePrefix = new byte[4];
        random.nextBytes(candidatePrefix);
        try {
            byte[] nonce = jdbc.queryForObject(
                    "SELECT public.allocate_cursor_nonce(?, ?)", byte[].class, keyId, candidatePrefix);
            if (nonce == null || nonce.length != 12) throw new CursorTokenCipher.NonceUnavailable();
            return nonce;
        } catch (RuntimeException unavailable) {
            throw new CursorTokenCipher.NonceUnavailable();
        } finally {
            Arrays.fill(candidatePrefix, (byte) 0);
        }
    }
}
