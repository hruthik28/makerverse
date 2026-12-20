package com.makerverse.feasibility.paper;

import java.util.List;

public record PaperTab(String faceId, String edgeId, double edgeLengthMm, double candidateDepthMm, List<PaperPoint> polygon) {
    public PaperTab { polygon = List.copyOf(polygon); }
}
