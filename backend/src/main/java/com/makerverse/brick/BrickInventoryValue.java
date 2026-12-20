package com.makerverse.brick;

/** A null amount means inventory is unknown; zero is an explicit, known count. */
public record BrickInventoryValue(Integer availableQuantity) {
    public BrickInventoryValue {
        if (availableQuantity != null && availableQuantity < 0)
            throw new IllegalArgumentException("inventory quantity cannot be negative");
    }

    public static BrickInventoryValue unknown() { return new BrickInventoryValue(null); }
    public static BrickInventoryValue known(int quantity) { return new BrickInventoryValue(quantity); }
    public boolean known() { return availableQuantity != null; }
}
