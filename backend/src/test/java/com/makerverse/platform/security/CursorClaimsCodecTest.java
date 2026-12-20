package com.makerverse.platform.security;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

class CursorClaimsCodecTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final UUID OWNER = UUID.fromString("41000000-0000-4000-8000-000000000001");
    private static final UUID PROJECT = UUID.fromString("20000000-0000-4000-8000-000000000002");
    private static final Instant ISSUED = Instant.parse("2030-01-01T00:00:00.000000Z");
    private static final Instant EXPIRES = Instant.parse("2030-01-01T00:15:00.000000Z");
    private final CursorClaimsCodec codec = new CursorClaimsCodec();

    @Test
    void canonicalEncodingIsDeterministicAndUsesSpecifiedMemberOrder() {
        var first = recoveryClaims(JSON.readTree("{\"state\":\"recent\",\"rRecentMicros\":90000000}"));
        var second = recoveryClaims(JSON.readTree("{\"rRecentMicros\":90000000,\"state\":\"recent\"}"));
        byte[] encoded = codec.encode(first);
        assertArrayEquals(encoded, codec.encode(second));
        String text = new String(encoded, StandardCharsets.UTF_8);
        assertTrue(text.startsWith("{\"version\":1,\"route\":\"mutation-recovery.list\",\"resource\":"));
        assertTrue(text.contains("\"ownerId\":\"" + OWNER + "\",\"query\":{\"rRecentMicros\":90000000,\"state\":\"recent\"}"));
    }

    @Test
    void canonicalClaimsRoundTripWithoutChangingTypedValues() {
        var expected = claims(resource("project", "projectId", PROJECT.toString()), JSON.createObjectNode());
        assertEquals(expected, codec.decode(codec.encode(expected)));
    }

    @Test
    void canonicalStringEscapingLeavesSlashAndUnicodeUnmodified() {
        var claims = new CursorClaimsCodec.Claims("projects.list",
                JSON.readTree("{\"kind\":\"owner-project-collection\"}"), OWNER,
                JSON.readTree("{\"query\":\"slash/quote\\\"line\\nÅ😀\"}"),
                JSON.readTree("[[\"updatedAt\",\"DESC\"],[\"projectId\",\"DESC\"]]"), 20,
                JSON.readTree("[\"2030-01-01T00:00:00.000000Z\",\"20000000-0000-4000-8000-000000000002\"]"),
                "LIVE_KEYSET", ISSUED, EXPIRES);
        String encoded = new String(codec.encode(claims), StandardCharsets.UTF_8);
        assertTrue(encoded.contains("slash/quote\\\"line\\nÅ😀"));
        assertEquals(claims, codec.decode(encoded.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void rejectsDuplicateUnknownAndTrailingFields() {
        assertThrows(CursorClaimsCodec.InvalidClaims.class,
                () -> codec.decode("{\"version\":1,\"version\":1}".getBytes(StandardCharsets.UTF_8)));
        String valid = new String(codec.encode(claims(resource("project", "projectId", PROJECT.toString()),
                JSON.createObjectNode())), StandardCharsets.UTF_8);
        assertThrows(CursorClaimsCodec.InvalidClaims.class,
                () -> codec.decode(valid.replace("\"version\":1,", "\"version\":1,\"extra\":true," )
                        .getBytes(StandardCharsets.UTF_8)));
        assertThrows(CursorClaimsCodec.InvalidClaims.class,
                () -> codec.decode(valid.replace("\"limit\":2,", "").getBytes(StandardCharsets.UTF_8)));
        assertInvalid(valid.replace("\"resource\":{\"kind\":\"project\",\"projectId\":\"" + PROJECT
                + "\"}", "\"resource\":{\"kind\":\"project\",\"projectId\":\"" + PROJECT
                + "\",\"extra\":true}"));
        assertThrows(CursorClaimsCodec.InvalidClaims.class,
                () -> codec.decode((valid + "{}") .getBytes(StandardCharsets.UTF_8)));
        assertThrows(CursorClaimsCodec.InvalidClaims.class,
                () -> codec.decode(new byte[]{'{', '"', 'v', (byte) 0xff, '}'}));
    }

    @Test
    void rejectsWrongTypesVersionsUuidLengthsAndNoncanonicalTimestamps() {
        String valid = new String(codec.encode(claims(resource("project", "projectId", PROJECT.toString()),
                JSON.createObjectNode())), StandardCharsets.UTF_8);
        assertInvalid(valid.replace("\"version\":1", "\"version\":2"));
        assertInvalid(valid.replace("\"limit\":2", "\"limit\":\"2\""));
        assertInvalid(valid.replace(PROJECT.toString(), "20000000-0000-4000-8000-00000000000A"));
        assertInvalid(valid.replace(".000000Z", ".000Z"));
        assertInvalid(valid.replace("\"consistency\":\"LIVE_KEYSET\"", "\"consistency\":1"));
        assertInvalid(valid.replace("\"query\":{}", "\"query\":{\"unknown\":true}"));
    }

    @Test
    void rejectsResourceAndNormalizedQueryBindingMismatches() {
        var claims = recoveryClaims(JSON.readTree("{\"state\":\"recent\",\"rRecentMicros\":90000000}"));
        var expected = new CursorClaimsCodec.Expected(claims.route(), claims.resource(), OWNER, claims.query(),
                claims.sort(), claims.limit());
        assertEquals(claims, codec.requireBinding(claims, expected));
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> codec.requireBinding(claims,
                new CursorClaimsCodec.Expected(claims.route(),
                        resource("project", "projectId", "20000000-0000-4000-8000-000000000003"),
                        OWNER, claims.query(), claims.sort(), claims.limit())));
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> codec.requireBinding(claims,
                new CursorClaimsCodec.Expected(claims.route(), claims.resource(), OWNER,
                        JSON.readTree("{\"state\":\"unresolved\"}"), claims.sort(), claims.limit())));
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> codec.requireBinding(claims,
                new CursorClaimsCodec.Expected("projects.list", claims.resource(), OWNER, claims.query(),
                        claims.sort(), claims.limit())));
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> codec.requireBinding(claims,
                new CursorClaimsCodec.Expected(claims.route(), claims.resource(), UUID.randomUUID(), claims.query(),
                        claims.sort(), claims.limit())), "owner identity is an integrity-protected binding");
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> codec.requireBinding(claims,
                new CursorClaimsCodec.Expected(claims.route(), claims.resource(), OWNER, claims.query(),
                        JSON.readTree("[[\"createdAt\",\"ASC\"]]"), claims.limit())));
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> codec.requireBinding(claims,
                new CursorClaimsCodec.Expected(claims.route(), claims.resource(), OWNER, claims.query(),
                        claims.sort(), claims.limit() + 1)));
    }

    @Test
    void rejectsProfileKindsThatDoNotBelongToTheBoundStudio() {
        var paperProfiles = new CursorClaimsCodec.Claims("studio.profiles.list",
                JSON.readTree("{\"kind\":\"studio-profiles\",\"studioId\":\"PAPER\"}"), OWNER,
                JSON.readTree("{\"kind\":\"BINDING\"}"), JSON.readTree("[[\"code\",\"ASC\"]]"),
                10, JSON.readTree("[\"PAPER_OFFICE_80\"]"), "LIVE_KEYSET", ISSUED, EXPIRES);
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> codec.encode(paperProfiles));
    }

    @Test
    void verifierUsesInjectedTrustedBoundaryAndExpiresInclusively() {
        CursorTokenCipher cipher = new CursorTokenCipher(new TestKeys(), ignored -> nonce(1));
        var claims = claims(resource("project", "projectId", PROJECT.toString()), JSON.createObjectNode());
        var expected = expected(claims.resource(), claims.query());
        CursorTokenVerifier beforeExpiry = new CursorTokenVerifier(cipher, codec,
                () -> Instant.parse("2030-01-01T00:14:59.999999Z"));
        var issued = beforeExpiry.verify(beforeExpiry.issue(claims), expected);
        assertEquals(Instant.parse("2030-01-01T00:14:59.999999Z"), issued.issuedAt());
        assertEquals(Instant.parse("2030-01-01T00:29:59.999999Z"), issued.expiresAt());
        CursorTokenVerifier atExpiry = new CursorTokenVerifier(cipher, codec, () -> EXPIRES);
        String token = new CursorTokenVerifier(cipher, codec, () -> ISSUED).issue(claims);
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> atExpiry.verify(token, expected));
        CursorTokenVerifier beforeIssued = new CursorTokenVerifier(cipher, codec,
                () -> Instant.parse("2029-12-31T23:59:59.999999Z"));
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> beforeIssued.verify(token, expected));
    }

    @Test
    void failsClosedForMissingClockOrCryptoDependenciesAndForTamperedTokens() {
        CursorTokenCipher cipher = new CursorTokenCipher(new TestKeys(), ignored -> nonce(1));
        var claims = claims(resource("project", "projectId", PROJECT.toString()), JSON.createObjectNode());
        var expected = expected(claims.resource(), claims.query());
        assertThrows(NullPointerException.class, () -> new CursorTokenVerifier(cipher, codec, null));
        assertThrows(NullPointerException.class, () -> new CursorTokenVerifier(null, codec, () -> ISSUED));
        assertThrows(NullPointerException.class, () -> new CursorTokenCipher(null, ignored -> nonce(1)));
        assertThrows(NullPointerException.class, () -> new CursorTokenCipher(new TestKeys(), null));
        CursorTokenVerifier failedClock = new CursorTokenVerifier(cipher, codec, () -> { throw new IllegalStateException(); });
        assertThrows(CursorTokenVerifier.ClockUnavailable.class, () -> failedClock.issue(claims));
        String valid = new CursorTokenVerifier(cipher, codec, () -> ISSUED).issue(claims);
        assertThrows(CursorTokenVerifier.ClockUnavailable.class, () -> failedClock.verify(valid, expected));
        CursorTokenVerifier verifier = new CursorTokenVerifier(cipher, codec, () -> ISSUED);
        char replacement = valid.charAt(valid.length() - 1) == 'A' ? 'B' : 'A';
        String tampered = valid.substring(0, valid.length() - 1) + replacement;
        assertThrows(CursorTokenCipher.InvalidCursor.class, () -> cipher.open("not-a-token"));
        assertThrows(CursorClaimsCodec.InvalidClaims.class, () -> verifier.verify(tampered, expected));
    }

    private static void assertInvalid(String text) {
        assertThrows(CursorClaimsCodec.InvalidClaims.class,
                () -> new CursorClaimsCodec().decode(text.getBytes(StandardCharsets.UTF_8)));
    }
    private static CursorClaimsCodec.Claims claims(JsonNode resource, JsonNode query) {
        return new CursorClaimsCodec.Claims("project.revisions.list", resource, OWNER, query,
                JSON.readTree("[[\"version\",\"DESC\"]]"), 2, JSON.readTree("[2]"),
                "LIVE_KEYSET", ISSUED, EXPIRES);
    }
    private static CursorClaimsCodec.Claims recoveryClaims(JsonNode query) {
        return new CursorClaimsCodec.Claims("mutation-recovery.list", JSON.readTree("{\"kind\":\"owner-mutation-recovery\"}"), OWNER,
                query, JSON.readTree("[[\"createdAt\",\"ASC\"],[\"intentId\",\"ASC\"]]"), 2,
                JSON.readTree("[\"2030-01-01T00:00:00.000000Z\",\"71000000-0000-4000-8000-000000000001\"]"),
                "LIVE_KEYSET", ISSUED, EXPIRES);
    }
    private static CursorClaimsCodec.Expected expected(JsonNode resource, JsonNode query) {
        return new CursorClaimsCodec.Expected("project.revisions.list", resource, OWNER, query,
                JSON.readTree("[[\"version\",\"DESC\"]]"), 2);
    }
    private static ObjectNode resource(String kind, String field, String value) {
        ObjectNode result = JSON.createObjectNode(); result.put("kind", kind); result.put(field, value); return result;
    }
    private static byte[] nonce(long value) { return java.nio.ByteBuffer.allocate(12).putInt(1).putLong(value).array(); }
    private static final class TestKeys implements CursorTokenCipher.KeyProvider {
        private final byte[] key = new byte[32];
        private TestKeys() { for (int i = 0; i < key.length; i++) key[i] = (byte) i; }
        @Override public CursorTokenCipher.ActiveKey activeKey() { return new CursorTokenCipher.ActiveKey("test", key); }
        @Override public Optional<byte[]> keyForDecryption(String keyId) {
            return "test".equals(keyId) ? Optional.of(key.clone()) : Optional.empty();
        }
    }
}
