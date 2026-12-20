package com.makerverse.feasibility.paper;

import java.util.List;

public record PaperFace(String id, List<PaperPoint> points) {
    public PaperFace { points = List.copyOf(points); }
}
