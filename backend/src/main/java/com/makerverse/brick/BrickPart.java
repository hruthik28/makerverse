package com.makerverse.brick;

import java.util.Set;

/** Integer-grid dimensions and candidate rules from T10-GENERIC-CANDIDATE-1. */
public record BrickPart(String partCode, int sizeX, int sizeY, int sizeZ,
                        Set<String> colors, Set<Integer> rotations, String connectionClass, String description) {
    public BrickPart(String partCode, int sizeX, int sizeY, int sizeZ,
                     Set<String> colors, Set<Integer> rotations, String connectionClass) {
        this(partCode, sizeX, sizeY, sizeZ, colors, rotations, connectionClass, null);
    }

    public BrickPart {
        if (partCode == null || !partCode.matches("[A-Za-z0-9_-]+")
                || sizeX <= 0 || sizeY <= 0 || sizeZ <= 0
                || colors == null || colors.isEmpty() || colors.stream().anyMatch(color -> color == null || color.isBlank())
                || rotations == null || rotations.isEmpty()
                || rotations.stream().anyMatch(r -> r != 0 && r != 90 && r != 180 && r != 270)
                || connectionClass == null || !connectionClass.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("invalid synthetic brick part definition");
        }
        colors = Set.copyOf(colors);
        rotations = Set.copyOf(rotations);
        if (description != null && description.isBlank()) description = null;
    }
}
