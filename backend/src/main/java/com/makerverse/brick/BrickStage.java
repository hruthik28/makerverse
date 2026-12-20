package com.makerverse.brick;

import java.util.List;

/** Stage projection with placement IDs in stable lexical order. */
public record BrickStage(int number, List<String> placementIds) {
    public BrickStage { placementIds = List.copyOf(placementIds); }
}
