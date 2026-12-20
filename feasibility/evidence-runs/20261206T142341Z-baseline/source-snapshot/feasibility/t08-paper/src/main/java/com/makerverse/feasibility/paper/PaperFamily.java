package com.makerverse.feasibility.paper;

public enum PaperFamily {
    CUBE(6), CUBOID(6), TRIANGULAR_PRISM(5), SQUARE_PYRAMID(5);

    private final int expectedFaces;
    PaperFamily(int expectedFaces) { this.expectedFaces = expectedFaces; }
    public int expectedFaces() { return expectedFaces; }
}
