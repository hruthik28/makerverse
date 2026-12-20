package com.makerverse.identity;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Deployment-supplied write key plus explicitly identified read-only previous keys. */
final class EncryptionKeyRing {
    private static final Pattern KEY_ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");
    private final String activeKeyId;
    private final Map<String, byte[]> keys;

    EncryptionKeyRing(String activeKeyId, String activeKey, String previousKeys) {
        this.activeKeyId = activeKeyId == null ? "" : activeKeyId;
        this.keys = new LinkedHashMap<>();
        boolean noActiveConfiguration = this.activeKeyId.isBlank() && (activeKey == null || activeKey.isBlank());
        if (!noActiveConfiguration) {
            if (!validId(this.activeKeyId)) throw new InvalidConfiguration();
            keys.put(this.activeKeyId, decodeKey(activeKey));
        }
        if (previousKeys == null || previousKeys.isBlank()) return;
        for (String item : previousKeys.split(";", -1)) {
            int separator = item.indexOf('=');
            if (separator <= 0 || separator == item.length() - 1) throw new InvalidConfiguration();
            String id = item.substring(0, separator);
            if (!validId(id) || keys.containsKey(id)) throw new InvalidConfiguration();
            keys.put(id, decodeKey(item.substring(separator + 1)));
        }
    }

    String activeKeyId() {
        requireConfigured();
        return activeKeyId;
    }

    byte[] activeKey() {
        requireConfigured();
        return keys.get(activeKeyId).clone();
    }

    byte[] keyFor(String keyId) {
        if (keyId == null) throw new InvalidConfiguration();
        byte[] key = keys.get(keyId);
        if (key == null) throw new InvalidConfiguration();
        return key.clone();
    }

    boolean contains(String keyId) { return keyId != null && keys.containsKey(keyId); }

    void requireConfigured() {
        if (activeKeyId.isBlank() || !keys.containsKey(activeKeyId))
            throw new InvalidConfiguration();
    }

    private static boolean validId(String id) { return KEY_ID.matcher(id).matches(); }

    private static byte[] decodeKey(String encoded) {
        try {
            byte[] key = Base64.getDecoder().decode(encoded == null ? "" : encoded);
            if (key.length != 32) throw new InvalidConfiguration();
            return key;
        } catch (IllegalArgumentException invalid) {
            throw new InvalidConfiguration();
        }
    }

    static final class InvalidConfiguration extends RuntimeException { }
}
