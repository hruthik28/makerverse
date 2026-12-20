package com.makerverse.brick;

public record BrickInventoryRequirement(int requiredQuantity, Integer availableQuantity, BrickInventoryState state) { }
