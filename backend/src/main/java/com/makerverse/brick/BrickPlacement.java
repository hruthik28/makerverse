package com.makerverse.brick;

/** Placement coordinates use the approved signed integer grid. Stage derives from Z under OD-23. */
public record BrickPlacement(String placementId, String partCode, String color,
                             int x, int y, int z, int rotationDegrees) {
    public BrickPlacement {
        if (placementId == null || placementId.isBlank() || partCode == null || partCode.isBlank()
                || color == null || color.isBlank()) {
            throw new IllegalArgumentException("placement identity, part and color are required");
        }
    }
}
