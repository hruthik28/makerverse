package com.makerverse.feasibility.paper;

import java.util.OptionalDouble;

public record PaperInput(String id, PaperFamily family, double xMm, double yMm, double zMm, OptionalDouble prismLengthMm) {
    /** Retains the original frozen three-value feasibility fixture shape. */
    public PaperInput(String id, PaperFamily family, double xMm, double yMm, double zMm) {
        this(id, family, xMm, yMm, zMm, OptionalDouble.empty());
    }

    /** General triangular prism dimensions: side lengths a, b, c and prism length. */
    public PaperInput(String id, PaperFamily family, double xMm, double yMm, double zMm, double prismLengthMm) {
        this(id, family, xMm, yMm, zMm, OptionalDouble.of(prismLengthMm));
    }

    public PaperInput {
        if (id == null || id.isBlank() || family == null) throw new IllegalArgumentException("Fixture id and family are required");
        if (prismLengthMm == null) throw new IllegalArgumentException("prismLengthMm option is required");
    }
}
