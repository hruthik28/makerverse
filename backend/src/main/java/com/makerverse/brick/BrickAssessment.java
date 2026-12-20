package com.makerverse.brick;

import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.TreeMap;

public record BrickAssessment(BrickValidationStatus status, boolean connected,
                              Map<String, BrickBounds> bounds,
                              Map<BrickInventoryKey, Integer> billOfMaterials,
                              Map<BrickInventoryKey, BrickInventoryRequirement> inventory,
                              List<BrickStage> stages, List<BrickFinding> findings) {
    public BrickAssessment {
        bounds = Collections.unmodifiableMap(new TreeMap<>(bounds));
        billOfMaterials = Collections.unmodifiableMap(new TreeMap<>(billOfMaterials));
        inventory = Collections.unmodifiableMap(new TreeMap<>(inventory));
        stages = List.copyOf(stages);
        findings = List.copyOf(findings);
    }
}
