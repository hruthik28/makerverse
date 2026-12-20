package com.makerverse.brick;

import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.TreeMap;

/** Transient pure-domain input. It is not a persisted project or revision. */
public record BrickDesign(String id, List<BrickPlacement> placements, Map<BrickInventoryKey, BrickInventoryValue> inventory) {
    public BrickDesign {
        if (id == null || id.isBlank() || placements == null || inventory == null)
            throw new IllegalArgumentException("design identity, placements and inventory are required");
        placements = List.copyOf(placements);
        inventory = Collections.unmodifiableMap(new TreeMap<>(inventory));
    }
}
