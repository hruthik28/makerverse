package com.makerverse.brick;

import java.util.List;

public record BrickFinding(String code, List<String> targetIds) {
    public BrickFinding { targetIds = List.copyOf(targetIds); }
}
