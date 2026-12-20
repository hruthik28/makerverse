package com.makerverse.platform.security;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

public final class OpaqueTokenSupport {
    private static final SecureRandom RANDOM = new SecureRandom();
    private OpaqueTokenSupport() { }

    public static String generate() {
        byte[] value = new byte[32];
        RANDOM.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    public static byte[] hashCookie(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_-]{43}")) return null;
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(value);
            if (decoded.length != 32 || !Base64.getUrlEncoder().withoutPadding().encodeToString(decoded).equals(value))
                return null;
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        } catch (IllegalArgumentException | NoSuchAlgorithmException malformed) {
            return null;
        }
    }

    public static byte[] hashToken(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
