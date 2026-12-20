package com.makerverse.brick;

import java.util.UUID;

/** Stable identity emitted in exports generated from one verified saved revision. */
public record BrickSavedExportMetadata(UUID projectId, UUID revisionId, long revisionVersion,
                                       String catalogueReleaseId, int catalogueVersion, String catalogueDigest) {
    public BrickSavedExportMetadata {
        if (projectId == null || revisionId == null || revisionVersion < 1
                || catalogueReleaseId == null || catalogueReleaseId.isBlank() || catalogueVersion < 1
                || catalogueDigest == null || !catalogueDigest.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("complete verified saved-export identity is required");
        }
    }
}
