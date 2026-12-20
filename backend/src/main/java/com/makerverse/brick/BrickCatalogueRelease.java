package com.makerverse.brick;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Immutable, synthetic digital catalogue; it is not a commercial compatibility catalogue. */
public record BrickCatalogueRelease(int version, String releaseId, Map<String, BrickPart> parts) {
    public static final String T10_CANDIDATE_1 = "T10-GENERIC-CANDIDATE-1";

    public BrickCatalogueRelease(String releaseId, Map<String, BrickPart> parts) {
        this(1, releaseId, parts);
    }

    public BrickCatalogueRelease {
        if (version < 1 || releaseId == null || releaseId.isBlank() || parts == null || parts.isEmpty()) {
            throw new IllegalArgumentException("catalogue release and parts are required");
        }
        parts = Collections.unmodifiableMap(new TreeMap<>(parts));
        parts.forEach((code, part) -> {
            if (!code.equals(part.partCode())) throw new IllegalArgumentException("catalogue key must match part code");
        });
    }

    /** Stable length-prefixed manifest digest used to fail closed on catalogue drift. */
    public byte[] contentSha256() {
        try {
            return MessageDigest.getInstance("SHA-256").digest(canonicalManifest().getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    public String canonicalManifest() {
        StringBuilder manifest = new StringBuilder();
        field(manifest, Integer.toString(version));
        field(manifest, releaseId);
        for (BrickPart part : parts.values()) {
            field(manifest, part.partCode()); field(manifest, Integer.toString(part.sizeX()));
            field(manifest, Integer.toString(part.sizeY())); field(manifest, Integer.toString(part.sizeZ()));
            field(manifest, part.connectionClass());
            var colors = part.colors().stream().sorted().toList();
            field(manifest, Integer.toString(colors.size())); colors.forEach(value -> field(manifest, value));
            var rotations = part.rotations().stream().sorted().toList();
            field(manifest, Integer.toString(rotations.size())); rotations.forEach(value -> field(manifest, Integer.toString(value)));
            field(manifest, part.description());
        }
        return manifest.toString();
    }

    private static void field(StringBuilder target, String value) {
        if (value == null) target.append("-1:");
        else target.append(value.length()).append(':').append(value);
    }

    /** Values are copied from the owner-approved synthetic T10 fixture. */
    public static BrickCatalogueRelease t10Candidate() {
        BrickPart unit = new BrickPart("unit", 1, 1, 1, Set.of("red", "blue"), Set.of(0, 90, 180, 270), "stud");
        BrickPart plate2 = new BrickPart("plate2", 2, 1, 1, Set.of("red"), Set.of(0, 90), "stud");
        return new BrickCatalogueRelease(1, T10_CANDIDATE_1, Map.of(unit.partCode(), unit, plate2.partCode(), plate2));
    }
}
