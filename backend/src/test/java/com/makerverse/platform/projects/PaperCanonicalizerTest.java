package com.makerverse.platform.projects;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaperCanonicalizerTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void reproducesEveryApprovedPaperEnvelopeVector() throws Exception {
        JsonNode vectors = mapper.readTree(fingerprintVectorsPath().toFile());
        for (JsonNode vector : vectors) {
            if (!"PAPER".equals(vector.path("studio").asText())) continue;
            PaperCanonicalizer.Result result = PaperCanonicalizer.canonicalize(vector.path("inputEnvelope"));
            assertEquals(vector.path("expectedCanonical").asText(), result.canonicalJson(), vector.path("id").asText());
            assertEquals(vector.path("digest").asText(), result.fingerprint(), vector.path("id").asText());
        }
    }

    private static Path fingerprintVectorsPath() {
        String configured = System.getenv("MAKERVERSE_CONFIGURATION_FINGERPRINT_VECTORS");
        if (configured != null && !configured.isBlank()) {
            Path path = Path.of(configured).toAbsolutePath().normalize();
            if (Files.isRegularFile(path)) return path;
            throw new IllegalStateException("Configured fingerprint vector file is unavailable: " + path);
        }

        for (Path directory = Path.of("").toAbsolutePath().normalize(); directory != null;
             directory = directory.getParent()) {
            Path candidate = directory.resolve("docs/CONFIGURATION_FINGERPRINT_VECTORS.json");
            if (Files.isRegularFile(candidate)) return candidate;
        }
        throw new IllegalStateException("Could not locate repository docs/CONFIGURATION_FINGERPRINT_VECTORS.json; "
                + "set MAKERVERSE_CONFIGURATION_FINGERPRINT_VECTORS for an explicit read-only fixture path");
    }

    @Test
    void encodesTheApprovedEmptyInitialDraftWithoutDefaults() throws Exception {
        JsonNode envelope = mapper.readTree("""
                {"catalogueVersion":null,"configuration":{},"derivationVersion":"PAPER-GEOMETRY-NET-1",
                 "profileSnapshots":[],"studio":"PAPER","studioSchemaVersion":1,"template":null}
                """);
        PaperCanonicalizer.Result result = PaperCanonicalizer.canonicalize(envelope);
        assertEquals("{\"catalogueVersion\":null,\"configuration\":{},\"derivationVersion\":\"PAPER-GEOMETRY-NET-1\",\"profileSnapshots\":[],\"studio\":\"PAPER\",\"studioSchemaVersion\":1,\"template\":null}", result.canonicalJson());
        assertEquals(32, result.sha256().length);
    }

    @Test
    void convertsTheApprovedWireDraftByRemovingOnlyTheStudioDiscriminator() throws Exception {
        ObjectNode wireDraft = mapper.createObjectNode().put("studio", "PAPER");
        JsonNode profiles = mapper.createArrayNode();
        PaperCanonicalizer.Result result = PaperCanonicalizer.canonicalizeWireDraft(
                wireDraft, "PAPER-GEOMETRY-NET-1", profiles, null);
        assertEquals("{\"catalogueVersion\":null,\"configuration\":{},\"derivationVersion\":\"PAPER-GEOMETRY-NET-1\",\"profileSnapshots\":[],\"studio\":\"PAPER\",\"studioSchemaVersion\":1,\"template\":null}", result.canonicalJson());
        assertEquals("PAPER", wireDraft.path("studio").asText(), "conversion must not mutate caller state");
    }

    @Test
    void rejectsNonPaperAndMalformedEnvelopeBeforeHashing() throws Exception {
        JsonNode nonPaper = mapper.readTree("""
                {"catalogueVersion":null,"configuration":{},"derivationVersion":"PAPER-GEOMETRY-NET-1",
                 "profileSnapshots":[],"studio":"BOOK","studioSchemaVersion":1,"template":null}
                """);
        assertThrows(IllegalArgumentException.class, () -> PaperCanonicalizer.canonicalize(nonPaper));
        assertThrows(IllegalArgumentException.class, () -> PaperCanonicalizer.canonicalize(mapper.createObjectNode()));
    }

}
