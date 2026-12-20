package com.makerverse.brick;

/** Stable BOM grouping key. */
public record BrickInventoryKey(String partCode, String color) implements Comparable<BrickInventoryKey> {
    public BrickInventoryKey {
        if (partCode == null || partCode.isBlank() || color == null || color.isBlank())
            throw new IllegalArgumentException("inventory key requires part and color");
    }

    @Override public int compareTo(BrickInventoryKey other) {
        int partOrder = partCode.compareTo(other.partCode);
        return partOrder != 0 ? partOrder : color.compareTo(other.color);
    }
}
