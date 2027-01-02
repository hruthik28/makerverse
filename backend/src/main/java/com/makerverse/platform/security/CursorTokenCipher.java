package com.makerverse.platform.security;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * OR-05 authenticated cursor token framing primitive. This class does not serialize claims,
 * read trusted database time, authorize a resource, or expose a cursor route.
 */
public final class CursorTokenCipher {
    private static final String VERSION = "v1";
    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int TAG_BYTES = TAG_BITS / 8;
    // Match the configured key provider and status authority's identifier contract.
    private static final Pattern KEY_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final KeyProvider keys;
    private final NonceProvider nonces;

    public CursorTokenCipher(KeyProvider keys, NonceProvider nonces) {
        this.keys = Objects.requireNonNull(keys, "keys");
        this.nonces = Objects.requireNonNull(nonces, "nonces");
    }

    /** Encrypts already-canonical claim bytes with the provider's sole active key. */
    public String seal(byte[] canonicalClaims) {
        if (canonicalClaims == null || canonicalClaims.length == 0) {
            throw new IllegalArgumentException("canonical cursor claims are required");
        }
        ActiveKey active;
        try { active = Objects.requireNonNull(keys.activeKey(), "active cursor key"); }
        catch (RuntimeException unavailable) { throw new KeyUnavailable(); }
        String keyId = active.keyId();
        byte[] key = active.key();
        validateKey(keyId, key);
        byte[] nonce = null;
        try {
            nonce = Objects.requireNonNull(nonces.nextNonce(keyId), "cursor nonce");
            if (nonce.length != NONCE_BYTES) throw new NonceUnavailable();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(aad(keyId));
            byte[] ciphertextAndTag = cipher.doFinal(canonicalClaims);
            byte[] framed = ByteBuffer.allocate(nonce.length + ciphertextAndTag.length)
                    .put(nonce).put(ciphertextAndTag).array();
            return VERSION + "." + keyId + "." + ENCODER.encodeToString(framed);
        } catch (GeneralSecurityException failure) {
            throw new KeyUnavailable();
        } catch (RuntimeException unavailable) {
            if (unavailable instanceof KeyUnavailable keyUnavailable) throw keyUnavailable;
            throw new NonceUnavailable();
        } finally {
            Arrays.fill(key, (byte) 0);
            if (nonce != null) Arrays.fill(nonce, (byte) 0);
        }
    }

    /** Opens a canonical v1 token. Unknown/revoked keys and malformed tokens fail uniformly. */
    public byte[] open(String token) {
        if (token == null) throw new InvalidCursor();
        String[] parts = token.split("\\.", 4);
        if (parts.length != 3 || !VERSION.equals(parts[0]) || !validKeyId(parts[1])
                || parts[2].isEmpty() || parts[2].contains("=")) {
            throw new InvalidCursor();
        }
        byte[] framed;
        try {
            framed = DECODER.decode(parts[2]);
            if (!ENCODER.encodeToString(framed).equals(parts[2])
                    || framed.length < NONCE_BYTES + TAG_BYTES + 1) throw new InvalidCursor();
        } catch (IllegalArgumentException malformed) {
            if (malformed instanceof InvalidCursor invalid) throw invalid;
            throw new InvalidCursor();
        }

        byte[] key;
        try {
            Optional<byte[]> resolved = keys.keyForDecryption(parts[1]);
            if (resolved == null || resolved.isEmpty()) throw new InvalidCursor();
            byte[] provided = resolved.get();
            if (provided == null) throw new InvalidCursor();
            key = provided.clone();
            Arrays.fill(provided, (byte) 0);
            validateKey(parts[1], key);
        } catch (InvalidCursor invalid) {
            throw invalid;
        } catch (RuntimeException unavailable) {
            throw new KeyUnavailable();
        }

        byte[] nonce = Arrays.copyOfRange(framed, 0, NONCE_BYTES);
        byte[] ciphertextAndTag = Arrays.copyOfRange(framed, NONCE_BYTES, framed.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(aad(parts[1]));
            return cipher.doFinal(ciphertextAndTag);
        } catch (AEADBadTagException | IllegalArgumentException invalid) {
            throw new InvalidCursor();
        } catch (GeneralSecurityException failure) {
            throw new InvalidCursor();
        } finally {
            Arrays.fill(key, (byte) 0);
            Arrays.fill(framed, (byte) 0);
        }
    }

    private static byte[] aad(String keyId) {
        return ("MAKERVERSE-CURSOR-1\u0000" + keyId).getBytes(StandardCharsets.UTF_8);
    }

    private static void validateKey(String keyId, byte[] key) {
        if (!validKeyId(keyId) || key == null || key.length != KEY_BYTES) throw new KeyUnavailable();
    }

    private static boolean validKeyId(String keyId) {
        return keyId != null && !keyId.isEmpty() && KEY_ID.matcher(keyId).matches();
    }

    /** Supplies the active encryption key and retained/revoked-aware decryption keys. */
    public interface KeyProvider {
        ActiveKey activeKey();
        Optional<byte[]> keyForDecryption(String keyId);
    }

    /** Supplies a globally unique 96-bit nonce for the specified key ID. */
    @FunctionalInterface
    public interface NonceProvider { byte[] nextNonce(String keyId); }

    /** Key bytes are copied on construction and access; provider owns key custody. */
    public record ActiveKey(String keyId, byte[] key) {
        public ActiveKey {
            key = key == null ? null : key.clone();
        }
        @Override public byte[] key() { return key == null ? null : key.clone(); }
    }

    public static final class KeyUnavailable extends IllegalStateException {
        public KeyUnavailable() { super("Cursor encryption key is unavailable."); }
    }

    public static final class NonceUnavailable extends IllegalStateException {
        public NonceUnavailable() { super("Cursor nonce allocation is unavailable."); }
    }

    public static final class InvalidCursor extends IllegalArgumentException {
        public InvalidCursor() { super("Cursor token is invalid."); }
    }
}
