package com.makerverse.identity;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

/** Authenticated encryption for recoverable CSRF tokens; keys are deployment supplied. */
public final class CsrfTokenCipher {
    private static final byte ENVELOPE_VERSION = 1;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int TAG_BYTES = TAG_BITS / 8;

    private final EncryptionKeyRing keyRing;
    private final SecureRandom secureRandom;

    public CsrfTokenCipher(String activeKeyId, String encodedKey) {
        this(activeKeyId, encodedKey, "", new SecureRandom());
    }

    CsrfTokenCipher(String activeKeyId, String encodedKey, SecureRandom secureRandom) {
        this(activeKeyId, encodedKey, "", secureRandom);
    }

    public CsrfTokenCipher(String activeKeyId, String encodedKey, String previousKeys) {
        this(activeKeyId, encodedKey, previousKeys, new SecureRandom());
    }

    CsrfTokenCipher(String activeKeyId, String encodedKey, String previousKeys, SecureRandom secureRandom) {
        try {
            this.keyRing = new EncryptionKeyRing(activeKeyId, encodedKey, previousKeys);
        } catch (EncryptionKeyRing.InvalidConfiguration invalid) {
            throw new KeyUnavailable();
        }
        this.secureRandom = secureRandom;
    }

    public String activeKeyId() {
        try { return keyRing.activeKeyId(); }
        catch (EncryptionKeyRing.InvalidConfiguration invalid) { throw new KeyUnavailable(); }
    }

    public boolean canDecryptKeyId(String keyId) { return keyRing.contains(keyId); }

    public byte[] encrypt(byte[] plaintext) {
        byte[] key;
        String activeKeyId;
        try {
            key = keyRing.activeKey();
            activeKeyId = keyRing.activeKeyId();
        } catch (EncryptionKeyRing.InvalidConfiguration invalid) { throw new KeyUnavailable(); }
        byte[] nonce = new byte[NONCE_BYTES];
        secureRandom.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(aad(activeKeyId));
            byte[] encrypted = cipher.doFinal(plaintext);
            return ByteBuffer.allocate(1 + NONCE_BYTES + encrypted.length)
                    .put(ENVELOPE_VERSION).put(nonce).put(encrypted).array();
        } catch (GeneralSecurityException failure) {
            throw new KeyUnavailable();
        }
    }

    public byte[] decrypt(String keyId, byte[] envelope) {
        byte[] key;
        try { key = keyRing.keyFor(keyId); }
        catch (EncryptionKeyRing.InvalidConfiguration invalid) { throw new KeyUnavailable(); }
        if (envelope == null || envelope.length < 1 + NONCE_BYTES + TAG_BYTES
                || envelope[0] != ENVELOPE_VERSION) {
            throw new InvalidCiphertext();
        }
        byte[] nonce = new byte[NONCE_BYTES];
        System.arraycopy(envelope, 1, nonce, 0, NONCE_BYTES);
        byte[] encrypted = new byte[envelope.length - 1 - NONCE_BYTES];
        System.arraycopy(envelope, 1 + NONCE_BYTES, encrypted, 0, encrypted.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(aad(keyId));
            return cipher.doFinal(encrypted);
        } catch (AEADBadTagException | IllegalArgumentException invalid) {
            throw new InvalidCiphertext();
        } catch (GeneralSecurityException failure) {
            throw new InvalidCiphertext();
        }
    }

    private static byte[] aad(String keyId) {
        return ("MAKERVERSE-CSRF-1\u0000" + keyId).getBytes(StandardCharsets.UTF_8);
    }

    public static final class KeyUnavailable extends IllegalStateException {
        public KeyUnavailable() {
            super("CSRF encryption key is unavailable.");
        }
    }

    public static final class InvalidCiphertext extends IllegalArgumentException {
        public InvalidCiphertext() {
            super("CSRF token ciphertext is invalid.");
        }
    }
}
