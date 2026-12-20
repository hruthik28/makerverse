package com.makerverse.brick;

/** A digital placement instruction tied to one validated placement and approved stage. */
public record BrickInstructionStep(int sequence, int stage, String placementId, String partCode,
                                   String color, int x, int y, int z, int rotationDegrees) {
    public BrickInstructionStep {
        if (sequence < 1 || stage < 1 || placementId == null || partCode == null || color == null) {
            throw new IllegalArgumentException("instruction sequence and placement fields are required");
        }
    }
}
