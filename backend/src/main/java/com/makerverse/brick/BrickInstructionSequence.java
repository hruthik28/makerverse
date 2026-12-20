package com.makerverse.brick;

import java.util.List;

/** Deterministic digital placement sequence; it does not imply physical compatibility or strength. */
public record BrickInstructionSequence(String catalogueReleaseId, List<BrickInstructionStep> steps) {
    public BrickInstructionSequence {
        if (catalogueReleaseId == null || catalogueReleaseId.isBlank()) {
            throw new IllegalArgumentException("catalogue release is required");
        }
        steps = List.copyOf(steps);
    }
}
