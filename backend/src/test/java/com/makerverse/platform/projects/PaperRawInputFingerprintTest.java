package com.makerverse.platform.projects;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaperRawInputFingerprintTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final PaperProjectPersistence persistence = new PaperProjectPersistence(
            new org.springframework.jdbc.datasource.DriverManagerDataSource(
                    "jdbc:postgresql://127.0.0.1:1/unused", "unused", "unused"), mapper, Duration.ofSeconds(1));

    @Test
    void paperPreviewVectorsProduceTheirApprovedCanonicalBytesAndDigests() throws Exception {
        JsonNode vectors = mapper.readTree(fingerprintInputVectorsPath().toFile());
        int exercised = 0;
        for (JsonNode vector : vectors) {
            if (!"PAPER-preview".equals(vector.path("mode").asText())
                    || !vector.path("expect").path("canonical").isTextual()) continue;

            JsonNode raw = PaperCanonicalizer.decodeRawJson(vector.path("rawJson").asText().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            JsonNode inputConfiguration = raw.path("configuration");
            if (inputConfiguration.has("layoutAdjustments")) {
                assertThrows(IllegalArgumentException.class,
                        () -> persistence.validateSave(saveRequest(inputConfiguration)), vector.path("id").asText());
                continue;
            }
            JsonNode normalized = inputConfiguration;
            if (vector.path("id").asText().equals("PAPER-resolve-and-normalize")
                    || vector.path("id").asText().startsWith("PAPER-zero-")) {
                normalized = persistence.validateSave(saveRequest(inputConfiguration)).configuration();
            }

            PaperCanonicalizer.Result actual = PaperCanonicalizer.canonicalize(envelope(
                    raw, normalized, fixtureProfileSnapshots(vector, inputConfiguration)));
            assertEquals(vector.path("expect").path("canonical").asText(), actual.canonicalJson(),
                    vector.path("id").asText());
            assertEquals(vector.path("expect").path("digest").asText(), actual.fingerprint(),
                    vector.path("id").asText());
            exercised++;
        }
        assertEquals(5, exercised, "all applicable positive Paper raw-input vectors must execute");
    }

    @Test
    void paperRawInputRejectionsReachSaveValidationOrCanonicalization() throws Exception {
        JsonNode vectors = mapper.readTree(fingerprintInputVectorsPath().toFile());
        int validationCases = 0;
        int canonicalizationCases = 0;
        int decoderCases = 0;
        for (JsonNode vector : vectors) {
            if (!"PAPER-preview".equals(vector.path("mode").asText())
                    || vector.path("expect").path("status").asInt() != 400) continue;
            String id = vector.path("id").asText();
            if (id.equals("PAPER-invalid-UTF8")) {
                byte[] bytes = java.util.HexFormat.of().parseHex(vector.path("rawUtf8Hex").asText());
                assertThrows(IllegalArgumentException.class, () -> PaperCanonicalizer.decodeRawJson(bytes), id);
                decoderCases++;
                continue;
            }
            if (id.equals("PAPER-duplicate-decoded-key")) {
                assertThrows(IllegalArgumentException.class,
                        () -> PaperCanonicalizer.decodeRawJson(vector.path("rawJson").asText().getBytes(java.nio.charset.StandardCharsets.UTF_8)), id);
                decoderCases++;
                continue;
            }
            JsonNode raw = PaperCanonicalizer.decodeRawJson(vector.path("rawJson").asText().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            JsonNode configuration = raw.path("configuration");

            if (id.equals("PAPER-unpaired-surrogate") || id.equals("PAPER-decoded-NUL")) {
                assertThrows(IllegalArgumentException.class,
                        () -> PaperCanonicalizer.canonicalize(envelope(raw, configuration.deepCopy(), mapper.createArrayNode())), id);
                canonicalizationCases++;
            } else if (!id.equals("PAPER-duplicate-decoded-key")) {
                assertThrows(IllegalArgumentException.class,
                        () -> persistence.validateSave(saveRequest(validationConfiguration(configuration))), id);
                validationCases++;
            }
        }
        assertEquals(2, canonicalizationCases);
        assertEquals(2, decoderCases, "duplicate decoded keys and invalid UTF-8 must fail before canonicalization");
        assertEquals(10, validationCases,
                "applicable decimal, integer, unknown-field and unsupported-transform vectors must execute");
    }

    private ObjectNode validationConfiguration(JsonNode input) {
        ObjectNode configuration = (ObjectNode) input.deepCopy();
        if (configuration.path("stock").isObject() && "CUSTOM".equals(configuration.path("stock").path("source").asText())
                && !configuration.path("stock").has("category")) {
            ((ObjectNode) configuration.path("stock")).put("category", "PAPER");
        }
        return configuration;
    }

    private ObjectNode saveRequest(JsonNode configuration) {
        ObjectNode request = mapper.createObjectNode();
        request.put("requestId", "00000000-0000-4000-8000-000000000001");
        request.put("expectedVersion", 1);
        request.put("studioSchemaVersion", 1);
        request.put("derivationVersion", PaperProjectPersistence.DERIVATION_VERSION);
        request.set("configuration", validationConfiguration(configuration));
        return request;
    }

    private ObjectNode envelope(JsonNode raw, JsonNode configuration, JsonNode profileSnapshots) {
        ObjectNode envelope = mapper.createObjectNode();
        envelope.putNull("catalogueVersion");
        ObjectNode canonicalConfiguration = (ObjectNode) configuration.deepCopy();
        canonicalConfiguration.remove("studio");
        envelope.set("configuration", canonicalConfiguration);
        envelope.put("derivationVersion", raw.path("derivationVersion").asText());
        envelope.set("profileSnapshots", profileSnapshots);
        envelope.put("studio", "PAPER");
        envelope.put("studioSchemaVersion", raw.path("studioSchemaVersion").intValue());
        envelope.putNull("template");
        return envelope;
    }

    private JsonNode fixtureProfileSnapshots(JsonNode vector, JsonNode configuration) {
        List<JsonNode> snapshots = new ArrayList<>();
        JsonNode profiles = vector.path("serverFixture").path("profiles");
        for (String kind : List.of("MATERIAL", "SHEET")) {
            String resourceField = kind.equals("MATERIAL") ? "stock" : "sheet";
            JsonNode reference = configuration.path(resourceField);
            if (!"PROFILE".equals(reference.path("source").asText())) continue;
            JsonNode pin = reference.path("profile");
            for (JsonNode profile : profiles) {
                if (kind.equals(profile.path("kind").asText())
                        && pin.path("code").asText().equals(profile.path("code").asText())
                        && pin.path("version").asInt() == profile.path("version").asInt()) {
                    snapshots.add(profile.deepCopy());
                }
            }
        }
        var result = mapper.createArrayNode();
        snapshots.forEach(result::add);
        return result;
    }

    private static Path fingerprintInputVectorsPath() {
        String configured = System.getenv("MAKERVERSE_CONFIGURATION_FINGERPRINT_INPUT_VECTORS");
        if (configured != null && !configured.isBlank()) {
            Path path = Path.of(configured).toAbsolutePath().normalize();
            if (Files.isRegularFile(path)) return path;
            throw new IllegalStateException("Configured raw-input vector file is unavailable: " + path);
        }
        for (Path directory = Path.of("").toAbsolutePath().normalize(); directory != null;
             directory = directory.getParent()) {
            Path candidate = directory.resolve("docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json");
            if (Files.isRegularFile(candidate)) return candidate;
        }
        throw new IllegalStateException("Could not locate docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json");
    }
}
