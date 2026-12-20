package com.makerverse.feasibility.brick;
import java.util.List;
public record BrickStage(int number,List<BrickPlacement> placements) { public BrickStage { placements=List.copyOf(placements); } }
