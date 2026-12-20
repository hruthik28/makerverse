package com.makerverse.paper;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaperSolidGeneratorTest {
    @Test
    void cubeUsesStableIndexedTopologyAndAnalyticalMeasurements() {
        var solid = PaperSolidGenerator.generate(new PaperSolidGenerator.Cube(new BigDecimal("10.0")));

        assertEquals(8, solid.vertices().size());
        assertEquals(6, solid.faces().size());
        assertEquals(List.of("v0", "v1", "v2", "v3"), solid.faces().getFirst().vertexIds());
        assertEquals(1_000d, solid.volumeMm3(), 1e-9);
        assertEquals(600d, solid.surfaceAreaMm2(), 1e-9);
    }

    @Test
    void cuboidUsesIndependentDimensionsAndSixFaces() {
        var solid = PaperSolidGenerator.generate(new PaperSolidGenerator.Cuboid(
                new BigDecimal("2.0"), new BigDecimal("3.0"), new BigDecimal("4.0")));

        assertEquals(8, solid.vertices().size());
        assertEquals(6, solid.faces().size());
        assertEquals(24d, solid.volumeMm3(), 1e-9);
        assertEquals(52d, solid.surfaceAreaMm2(), 1e-9);
    }

    @Test
    void triangularPrismUsesStrictSideLengthsAndAnalyticalHeronArea() {
        var solid = PaperSolidGenerator.generate(new PaperSolidGenerator.TriangularPrism(
                new BigDecimal("3.0"), new BigDecimal("4.0"), new BigDecimal("5.0"), new BigDecimal("10.0")));

        assertEquals(6, solid.vertices().size());
        assertEquals(5, solid.faces().size());
        assertEquals(60d, solid.volumeMm3(), 1e-9);
        assertEquals(132d, solid.surfaceAreaMm2(), 1e-9);
    }

    @Test
    void squarePyramidHasCenteredApexAndCorrectSlantFaceArea() {
        var solid = PaperSolidGenerator.generate(new PaperSolidGenerator.SquarePyramid(
                new BigDecimal("4.0"), new BigDecimal("3.0")));

        assertEquals(5, solid.vertices().size());
        assertEquals(5, solid.faces().size());
        assertEquals(new PaperSolidGenerator.Vertex("v4", 2d, 2d, 3d), solid.vertices().getLast());
        assertEquals(16d, solid.volumeMm3(), 1e-9);
        assertEquals(16d + 8d * Math.sqrt(13d), solid.surfaceAreaMm2(), 1e-9);
    }

    @Test
    void repeatedIrrationalTriangleAssessmentIsDeterministicAndImmutable() {
        var input = new PaperSolidGenerator.TriangularPrism(new BigDecimal("5.0"), new BigDecimal("5.0"),
                new BigDecimal("6.0"), new BigDecimal("10.0"));
        var first = PaperSolidGenerator.generate(input);
        var second = PaperSolidGenerator.generate(input);

        assertEquals(first, second);
        assertThrows(UnsupportedOperationException.class, () -> first.vertices().clear());
        assertThrows(UnsupportedOperationException.class, () -> first.faces().clear());
    }

    @Test
    void malformedGeometryIsRejectedWithoutChangingApprovedFamilySet() {
        assertThrows(IllegalArgumentException.class, () -> PaperSolidGenerator.generate(
                new PaperSolidGenerator.TriangularPrism(new BigDecimal("1.0"), new BigDecimal("1.0"),
                        new BigDecimal("2.0"), new BigDecimal("5.0"))));
        assertThrows(IllegalArgumentException.class, () -> PaperSolidGenerator.generate(
                new PaperSolidGenerator.Cube(new BigDecimal("0.9"))));
        assertThrows(IllegalArgumentException.class, () -> PaperSolidGenerator.generate(
                new PaperSolidGenerator.Cube(new BigDecimal("1.01"))));
        assertThrows(IllegalArgumentException.class, () -> PaperSolidGenerator.generate(
                new PaperSolidGenerator.Cube(new BigDecimal("10000.1"))));
    }
}
