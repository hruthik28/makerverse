package com.makerverse.platform.brick;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import com.makerverse.brick.BrickDesign;
import com.makerverse.brick.BrickInventoryKey;
import com.makerverse.brick.BrickInventoryValue;
import com.makerverse.brick.BrickPlacement;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;

final class BrickSnapshotCodec {
    static final String DERIVATION_VERSION = "BRICK-GRID-ANALYSIS-1";
    private final ObjectMapper mapper;

    BrickSnapshotCodec(ObjectMapper mapper) { this.mapper = mapper; }

    Snapshot encode(UUID projectId, BrickDesign design, int catalogueVersion, String releaseId) {
        ObjectNode configuration = configuration(design);
        byte[] configurationBytes = mapper.writeValueAsBytes(configuration);
        ObjectNode envelope = mapper.createObjectNode();
        envelope.put("catalogueReleaseId", releaseId);
        envelope.put("catalogueVersion", catalogueVersion);
        envelope.set("configuration", configuration);
        envelope.put("derivationVersion", DERIVATION_VERSION);
        envelope.set("profileSnapshots", mapper.createArrayNode());
        envelope.put("studio", "BRICK");
        envelope.put("studioSchemaVersion", 1);
        envelope.putNull("template");
        byte[] snapshot = mapper.writeValueAsBytes(envelope);
        return new Snapshot(configurationBytes, snapshot, sha256(snapshot));
    }

    BrickDesign decode(UUID projectId, byte[] canonicalConfiguration, byte[] canonicalSnapshot,
                       byte[] expectedFingerprint, int catalogueVersion, String releaseId) {
        try {
            if (!MessageDigest.isEqual(sha256(canonicalSnapshot), expectedFingerprint)) throw new BrickSnapshotIntegrityException();
            JsonNode envelope = mapper.readTree(canonicalSnapshot);
            if (!"BRICK".equals(envelope.path("studio").asText())
                    || envelope.path("studioSchemaVersion").asInt(-1) != 1
                    || !DERIVATION_VERSION.equals(envelope.path("derivationVersion").asText())
                    || !releaseId.equals(envelope.path("catalogueReleaseId").asText())
                    || envelope.path("catalogueVersion").asInt(-1) != catalogueVersion
                    || !envelope.path("profileSnapshots").isArray()
                    || envelope.path("profileSnapshots").size() != 0
                    || !envelope.path("template").isNull()) throw new BrickSnapshotIntegrityException();
            JsonNode config = envelope.path("configuration");
            if (!MessageDigest.isEqual(mapper.writeValueAsBytes(config), canonicalConfiguration))
                throw new BrickSnapshotIntegrityException();
            JsonNode placementsNode = config.path("placements"), inventoryNode = config.path("inventory");
            if (!placementsNode.isArray() || !inventoryNode.isArray()) throw new BrickSnapshotIntegrityException();
            var placements = new java.util.ArrayList<BrickPlacement>();
            for (JsonNode p : placementsNode) placements.add(new BrickPlacement(
                    p.path("placementId").asText(), p.path("partCode").asText(), p.path("color").asText(),
                    requiredInt(p, "x"), requiredInt(p, "y"), requiredInt(p, "z"), requiredInt(p, "rotationDegrees")));
            var inventory = new java.util.TreeMap<BrickInventoryKey, BrickInventoryValue>();
            for (JsonNode item : inventoryNode) {
                BrickInventoryKey key = new BrickInventoryKey(item.path("partCode").asText(), item.path("color").asText());
                JsonNode quantity = item.get("availableQuantity");
                BrickInventoryValue value = quantity == null || quantity.isNull()
                        ? BrickInventoryValue.unknown() : BrickInventoryValue.known(quantity.intValue());
                if (inventory.putIfAbsent(key, value) != null) throw new BrickSnapshotIntegrityException();
            }
            BrickDesign design = new BrickDesign(projectId.toString(), placements, inventory);
            if (!MessageDigest.isEqual(mapper.writeValueAsBytes(configuration(design)), canonicalConfiguration))
                throw new BrickSnapshotIntegrityException();
            return design;
        } catch (RuntimeException e) {
            if (e instanceof BrickCatalogueReleaseException || e instanceof BrickSnapshotIntegrityException) throw e;
            throw new BrickSnapshotIntegrityException();
        }
    }

    private ObjectNode configuration(BrickDesign design) {
        ObjectNode config = mapper.createObjectNode();
        ArrayNode inventory = config.putArray("inventory");
        design.inventory().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            ObjectNode item = inventory.addObject();
            if (entry.getValue().availableQuantity() == null) item.putNull("availableQuantity");
            else item.put("availableQuantity", entry.getValue().availableQuantity());
            item.put("color", entry.getKey().color()); item.put("partCode", entry.getKey().partCode());
        });
        ArrayNode placements = config.putArray("placements");
        design.placements().stream().sorted(Comparator.comparing(BrickPlacement::placementId)).forEach(p -> {
            ObjectNode item = placements.addObject();
            item.put("color", p.color()); item.put("partCode", p.partCode()); item.put("placementId", p.placementId());
            item.put("rotationDegrees", p.rotationDegrees()); item.put("x", p.x()); item.put("y", p.y()); item.put("z", p.z());
        });
        return config;
    }

    private static int requiredInt(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isIntegralNumber() || !value.canConvertToInt()) throw new BrickSnapshotIntegrityException();
        return value.intValue();
    }

    static byte[] sha256(byte[] value) {
        try { return MessageDigest.getInstance("SHA-256").digest(value); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException("SHA-256 is unavailable", e); }
    }

    record Snapshot(byte[] configuration, byte[] snapshot, byte[] fingerprint) {
        Snapshot { configuration = configuration.clone(); snapshot = snapshot.clone(); fingerprint = fingerprint.clone(); }
    }
}
