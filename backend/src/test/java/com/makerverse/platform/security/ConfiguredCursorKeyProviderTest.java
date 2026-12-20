package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfiguredCursorKeyProviderTest {
    private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");

    @Test
    void usesOneActiveKeyAndExpiresPreviousKeyAtItsConfiguredLastTokenDeadline() {
        AtomicReference<Instant> now = new AtomicReference<>(NOW);
        byte[] active = key(1);
        byte[] prior = key(2);
        String priorConfig = "previous|" + Base64.getEncoder().encodeToString(prior)
                + "|" + NOW.plusSeconds(600);
        try (var provider = ConfiguredCursorKeyProvider.load("active", Base64.getEncoder().encodeToString(active),
                NOW.minusSeconds(86_400).toString(), priorConfig, now::get)) {
            assertTrue(provider.activeKey().keyId().equals("active"));
            assertArrayEquals(active, provider.activeKey().key());
            assertArrayEquals(prior, provider.keyForDecryption("previous").orElseThrow());
            now.set(NOW.plusSeconds(600));
            assertTrue(provider.keyForDecryption("previous").isEmpty());
            now.set(NOW.plusSeconds(90L * 24 * 60 * 60 - 86_400));
            assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class, provider::activeKey,
                    "the active key is rejected at its 90-day rotation deadline");
        }
    }

    @Test
    void rejectsMissingMalformedDuplicateAndReusedKeyMaterial() {
        String active = Base64.getEncoder().encodeToString(key(3));
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class,
                () -> ConfiguredCursorKeyProvider.load("", active, NOW.toString(), "", () -> NOW));
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class,
                () -> ConfiguredCursorKeyProvider.load("active", "bad-base64", NOW.toString(), "", () -> NOW));
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class,
                () -> ConfiguredCursorKeyProvider.load("active", active, NOW.toString(),
                        "old|" + Base64.getEncoder().encodeToString(key(4)) + "|" + NOW.plusSeconds(901), () -> NOW));
        String sameKey = "old|" + active + "|" + NOW.plusSeconds(600);
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class,
                () -> ConfiguredCursorKeyProvider.load("active", active, NOW.toString(), sameKey, () -> NOW));
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class,
                () -> ConfiguredCursorKeyProvider.load("active", active, NOW.minusSeconds(90L * 24 * 60 * 60).toString(), "", () -> NOW));
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class,
                () -> ConfiguredCursorKeyProvider.load("active", active, NOW.toString(), "", () -> { throw new IllegalStateException(); }));
    }

    @Test
    void removedKeyIdsAndUnavailableTrustedTimeFailClosed() {
        byte[] oldKey = key(5);
        String prior = "old|" + Base64.getEncoder().encodeToString(oldKey) + "|" + NOW.plusSeconds(300);
        try (var provider = ConfiguredCursorKeyProvider.load("active", Base64.getEncoder().encodeToString(key(6)),
                NOW.minusSeconds(100).toString(), prior, () -> NOW)) {
            Optional<byte[]> absent = provider.keyForDecryption("unknown");
            assertTrue(absent.isEmpty());
        }
    }

    @Test
    void closedProviderCannotReturnWipedKeyMaterial() {
        var provider = ConfiguredCursorKeyProvider.load("active", Base64.getEncoder().encodeToString(key(7)),
                NOW.toString(), "old|" + Base64.getEncoder().encodeToString(key(8)) + "|" + NOW.plusSeconds(60), () -> NOW);
        assertArrayEquals(key(7), provider.activeKey().key());
        assertArrayEquals(key(8), provider.keyForDecryption("old").orElseThrow());
        provider.close();
        provider.close();
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class, provider::activeKey);
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class, () -> provider.keyForDecryption("active"));
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class, () -> provider.keyForDecryption("old"));
        assertThrows(ConfiguredCursorKeyProvider.InvalidConfiguration.class, () -> provider.keyForDecryption("unknown"));
    }

    private static byte[] key(int seed) {
        byte[] key = new byte[32];
        for (int i = 0; i < key.length; i++) key[i] = (byte) (seed + i);
        return key;
    }
}
