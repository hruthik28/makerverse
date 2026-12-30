package com.makerverse.platform.projects;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;

/** Converts the editor configuration to and from the canonical V2 revision representation.
 * This adapter has no persistence or runtime registration.
 */
final class PaperCanvasV2RevisionAdapter {
    private static final ObjectMapper JSON = new ObjectMapper();

    private PaperCanvasV2RevisionAdapter() { }

    static PaperCanonicalizer.Result fromEditorConfiguration(JsonNode configuration) {
        if (configuration == null || !configuration.isObject()
                || !"PAPER".equals(configuration.path("studio").asText())) {
            throw new IllegalArgumentException("Paper canvas configuration is required");
        }
        ObjectNode canvas = (ObjectNode) configuration.deepCopy();
        canvas.remove("studio");
        ObjectNode envelope = JSON.createObjectNode();
        envelope.putNull("catalogueVersion");
        envelope.set("configuration", canvas);
        envelope.put("derivationVersion", PaperCanvasV2Codec.DERIVATION);
        envelope.putArray("profileSnapshots");
        envelope.put("studio", "PAPER");
        envelope.put("studioSchemaVersion", 2);
        envelope.putNull("template");
        var candidate = PaperCanonicalizer.canonicalize(envelope);
        // Decode through the same geometry validation used when reading a revision.
        var draft = PaperCanvasV2Codec.readRevision(
                candidate.canonicalJson().getBytes(StandardCharsets.UTF_8), candidate.sha256());
        return PaperCanvasV2Codec.encode(draft);
    }

    static JsonNode toEditorConfiguration(byte[] snapshot, byte[] fingerprint) {
        var draft = PaperCanvasV2Codec.readRevision(snapshot, fingerprint);
        var canonical = PaperCanvasV2Codec.encode(draft);
        var envelope = PaperCanonicalizer.decodeRawJson(canonical.canonicalJson().getBytes(StandardCharsets.UTF_8));
        ObjectNode configuration = (ObjectNode) envelope.path("configuration").deepCopy();
        configuration.put("studio", "PAPER");
        return configuration;
    }
}
