package com.makerverse.identity;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

/** Encrypts short-lived mail-link tokens for the transactional outbox. */
@Component
public final class DeliverySecretCipher {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final EncryptionKeyRing keyRing;

    @Autowired
    public DeliverySecretCipher(@Value("${makerverse.email.outbox-key-id:}") String keyId,
                                @Value("${makerverse.email.outbox-key:}") String encodedKey,
                                @Value("${makerverse.email.outbox-decryption-keys:}") String previousKeys) {
        try {
            this.keyRing = new EncryptionKeyRing(keyId, encodedKey, previousKeys);
        } catch (EncryptionKeyRing.InvalidConfiguration invalid) {
            throw new KeyUnavailable();
        }
    }

    public DeliverySecretCipher(String keyId, String encodedKey) { this(keyId, encodedKey, ""); }

    public String keyId() {
        try { return keyRing.activeKeyId(); }
        catch (EncryptionKeyRing.InvalidConfiguration invalid) { throw new KeyUnavailable(); }
    }

    public boolean canDecryptKeyId(String keyId) { return keyRing.contains(keyId); }

    public void requireConfigured() {
        try { keyRing.requireConfigured(); }
        catch (EncryptionKeyRing.InvalidConfiguration invalid) { throw new KeyUnavailable(); }
    }

    public byte[] encrypt(String value) {
        byte[] key;
        String keyId;
        try {
            key = keyRing.activeKey();
            keyId = keyRing.activeKeyId();
        } catch (EncryptionKeyRing.InvalidConfiguration invalid) { throw new KeyUnavailable(); }
        byte[] nonce = new byte[12]; RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(("MAKERVERSE-EMAIL-OUTBOX-1\\0" + keyId).getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.US_ASCII));
            byte[] envelope = Arrays.copyOf(nonce, nonce.length + encrypted.length);
            System.arraycopy(encrypted, 0, envelope, nonce.length, encrypted.length);
            return envelope;
        } catch (GeneralSecurityException failure) { throw new InvalidCiphertext(); }
    }

    public String decrypt(String storedKeyId, byte[] envelope) {
        if (envelope == null || envelope.length < 29) throw new InvalidCiphertext();
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyFor(storedKeyId), "AES"),
                    new GCMParameterSpec(128, envelope, 0, 12));
            cipher.updateAAD(("MAKERVERSE-EMAIL-OUTBOX-1\\0" + storedKeyId).getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(envelope, 12, envelope.length - 12), StandardCharsets.US_ASCII);
        } catch (GeneralSecurityException failure) { throw new InvalidCiphertext(); }
    }

    private byte[] keyFor(String keyId) {
        try { return keyRing.keyFor(keyId); }
        catch (EncryptionKeyRing.InvalidConfiguration invalid) { throw new KeyUnavailable(); }
    }

    public static final class KeyUnavailable extends RuntimeException { }
    public static final class InvalidCiphertext extends RuntimeException { }
}
