package com.makerverse.feasibility.paper;

public record PaperInput(String id, PaperFamily family, double xMm, double yMm, double zMm) {
    public PaperInput {
        if (id == null || id.isBlank() || family == null) throw new IllegalArgumentException("Fixture id and family are required");
    }
}
