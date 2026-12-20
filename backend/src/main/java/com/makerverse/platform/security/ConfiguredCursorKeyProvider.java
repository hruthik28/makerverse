package com.makerverse.platform.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/** Property-source-neutral key ring; production key custody remains the deployment provider's responsibility. */
public final class ConfiguredCursorKeyProvider implements CursorTokenCipher.KeyProvider, AutoCloseable {
    public static final Duration ROTATION_PERIOD = Duration.ofDays(90);
    private static final Duration MAX_PREVIOUS_KEY_WINDOW = CursorClaimsCodec.MAX_LIFETIME;
    private static final Pattern KEY_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Base64.Decoder DECODER = Base64.getDecoder();
    private static final Base64.Encoder ENCODER = Base64.getEncoder();

    private final String activeId;
    private final Instant activeCreatedAt;
    private final CursorTokenVerifier.TrustedClock clock;
    private final Map<String, byte[]> keys;
    private final Map<String, Instant> decryptUntil;
    private boolean closed;

    private ConfiguredCursorKeyProvider(String activeId, byte[] active, Instant activeCreatedAt,
                                        Map<String, byte[]> keys, Map<String, Instant> decryptUntil,
                                        CursorTokenVerifier.TrustedClock clock) {
        this.activeId = activeId;
        this.activeCreatedAt = activeCreatedAt;
        this.keys = keys;
        this.decryptUntil = decryptUntil;
        this.clock = clock;
        this.keys.put(activeId, active.clone());
    }

    /** Previous keys use `keyId|base64Key|decryptUntil` entries separated by semicolons. */
    public static ConfiguredCursorKeyProvider load(String activeId, String activeBase64, String activeCreatedAt,
                                                   String previousKeys, CursorTokenVerifier.TrustedClock clock) {
        Objects.requireNonNull(clock, "trusted cursor clock");
        Instant now;
        try { now = Objects.requireNonNull(clock.eligibilityBoundary(), "trusted cursor time"); }
        catch (RuntimeException unavailable) { throw new InvalidConfiguration(); }
        validateId(activeId);
        byte[] active = decode(activeBase64);
        Instant createdAt;
        try { createdAt = Instant.parse(activeCreatedAt); }
        catch (RuntimeException malformed) { Arrays.fill(active, (byte) 0); throw new InvalidConfiguration(); }
        try { validateActiveAge(createdAt, now); }
        catch (RuntimeException invalid) { Arrays.fill(active, (byte) 0); throw invalid; }

        Map<String, byte[]> keys = new HashMap<>();
        Map<String, Instant> decryptUntil = new HashMap<>();
        try {
            if (previousKeys != null && !previousKeys.isBlank()) {
                for (String encoded : previousKeys.split(";", -1)) {
                    String[] parts = encoded.split("\\|", -1);
                    if (parts.length != 3) throw new InvalidConfiguration();
                    String id = parts[0];
                    validateId(id);
                    if (id.equals(activeId) || keys.containsKey(id)) throw new InvalidConfiguration();
                    byte[] key = decode(parts[1]);
                    Instant expires;
                    try { expires = Instant.parse(parts[2]); }
                    catch (RuntimeException malformed) { Arrays.fill(key, (byte) 0); throw new InvalidConfiguration(); }
                    try { validatePreviousWindow(expires, now); }
                    catch (RuntimeException invalid) { Arrays.fill(key, (byte) 0); throw invalid; }
                    requireDistinctKey(active, keys, key);
                    keys.put(id, key);
                    decryptUntil.put(id, expires);
                }
            }
            requireDistinctKeyAgainstAll(keys, active);
            return new ConfiguredCursorKeyProvider(activeId, active, createdAt, keys, decryptUntil, clock);
        } catch (RuntimeException failure) {
            keys.values().forEach(value -> Arrays.fill(value, (byte) 0));
            throw failure instanceof InvalidConfiguration invalid ? invalid : new InvalidConfiguration();
        } finally {
            Arrays.fill(active, (byte) 0);
        }
    }

    @Override public synchronized CursorTokenCipher.ActiveKey activeKey() {
        requireOpen();
        byte[] active = requiredNowKey(activeId);
        try { return new CursorTokenCipher.ActiveKey(activeId, active); }
        finally { Arrays.fill(active, (byte) 0); }
    }

    @Override public synchronized Optional<byte[]> keyForDecryption(String keyId) {
        requireOpen();
        byte[] key = keys.get(keyId);
        if (key == null) return Optional.empty();
        Instant now = trustedNow();
        if (activeId.equals(keyId)) {
            validateActiveAge(activeCreatedAt, now);
        } else {
            Instant cutoff = decryptUntil.get(keyId);
            if (cutoff == null || !now.isBefore(cutoff)) return Optional.empty();
        }
        return Optional.of(key.clone());
    }

    private byte[] requiredNowKey(String id) {
        validateActiveAge(activeCreatedAt, trustedNow());
        byte[] active = keys.get(id);
        if (active == null) throw new InvalidConfiguration();
        return active.clone();
    }

    private Instant trustedNow() {
        try { return Objects.requireNonNull(clock.eligibilityBoundary(), "trusted cursor time"); }
        catch (RuntimeException unavailable) { throw new InvalidConfiguration(); }
    }

    private static void validateActiveAge(Instant createdAt, Instant now) {
        if (createdAt == null || createdAt.isAfter(now)
                || Duration.between(createdAt, now).compareTo(ROTATION_PERIOD) >= 0) {
            throw new InvalidConfiguration();
        }
    }

    private static void validatePreviousWindow(Instant decryptUntil, Instant now) {
        if (decryptUntil == null || !decryptUntil.isAfter(now)
                || decryptUntil.isAfter(now.plus(MAX_PREVIOUS_KEY_WINDOW))) {
            throw new InvalidConfiguration();
        }
    }

    private static void validateId(String id) {
        if (id == null || !KEY_ID.matcher(id).matches()) throw new InvalidConfiguration();
    }

    private static byte[] decode(String value) {
        if (value == null || value.isEmpty()) throw new InvalidConfiguration();
        byte[] decoded;
        try { decoded = DECODER.decode(value); }
        catch (IllegalArgumentException malformed) { throw new InvalidConfiguration(); }
        if (decoded.length != 32 || !ENCODER.encodeToString(decoded).equals(value)) {
            Arrays.fill(decoded, (byte) 0);
            throw new InvalidConfiguration();
        }
        return decoded;
    }

    private static void requireDistinctKey(byte[] active, Map<String, byte[]> prior, byte[] candidate) {
        if (Arrays.equals(active, candidate) || prior.values().stream().anyMatch(key -> Arrays.equals(key, candidate))) {
            Arrays.fill(candidate, (byte) 0);
            throw new InvalidConfiguration();
        }
    }

    private static void requireDistinctKeyAgainstAll(Map<String, byte[]> keys, byte[] active) {
        if (keys.values().stream().anyMatch(key -> Arrays.equals(key, active))) throw new InvalidConfiguration();
    }

    private void requireOpen() {
        if (closed) throw new InvalidConfiguration();
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        keys.values().forEach(key -> Arrays.fill(key, (byte) 0));
        keys.clear();
        decryptUntil.clear();
    }

    public static final class InvalidConfiguration extends IllegalStateException {
        public InvalidConfiguration() { super("Cursor key configuration is invalid or trusted time is unavailable."); }
    }
}
