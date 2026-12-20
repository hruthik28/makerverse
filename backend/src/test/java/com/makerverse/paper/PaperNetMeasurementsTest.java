package com.makerverse.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PaperNetMeasurementsTest {
    @Test
    void cubeReportsAnalyticalCutAreaAndTabInclusiveExtents() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cube(mm("20.0")));

        var measured = PaperNetMeasurements.measure(net);

        assertEquals(2400.0 + net.tabs().size() * 144.0, measured.cutAreaMm2(), 1e-8);
        assertEquals(net.cutBounds().maxX() - net.cutBounds().minX(), measured.widthMm(), 0.0);
        assertEquals(net.cutBounds().maxY() - net.cutBounds().minY(), measured.heightMm(), 0.0);
        assertEquals(net.tabs().size(), measured.tabCount());
    }

    @Test
    void allSupportedFamiliesProduceStablePositiveMeasurements() {
        var models = java.util.List.<PaperSolidGenerator.Model>of(
                new PaperSolidGenerator.Cube(mm("20.0")),
                new PaperSolidGenerator.Cuboid(mm("30.0"), mm("20.0"), mm("10.0")),
                new PaperSolidGenerator.TriangularPrism(mm("30.0"), mm("40.0"), mm("50.0"), mm("20.0")),
                new PaperSolidGenerator.SquarePyramid(mm("20.0"), mm("30.0")));

        for (var model : models) {
            var net = PaperNetGenerator.generate(model);
            var first = PaperNetMeasurements.measure(net);
            assertEquals(first, PaperNetMeasurements.measure(net));
            assertEquals(net.cutBounds().maxX() - net.cutBounds().minX(), first.widthMm(), 0.0);
            assertEquals(net.cutBounds().maxY() - net.cutBounds().minY(), first.heightMm(), 0.0);
            org.junit.jupiter.api.Assertions.assertTrue(first.cutAreaMm2() > 0.0);
            org.junit.jupiter.api.Assertions.assertTrue(first.cutPerimeterMm() > 0.0);
        }
    }

    @Test
    void rejectsNullAndDegenerateFaceGeometry() {
        assertThrows(NullPointerException.class, () -> PaperNetMeasurements.measure(null));
        var flat = new PaperNetGenerator.Face("flat", java.util.List.of(
                new PaperNetGenerator.Point(0, 0), new PaperNetGenerator.Point(1, 0),
                new PaperNetGenerator.Point(2, 0)));
        var bounds = new PaperNetGenerator.Bounds(0, 0, 2, 0);
        var degenerate = new PaperNetGenerator.Net(java.util.List.of(flat), java.util.List.of(),
                java.util.List.of(), bounds, bounds);
        assertThrows(IllegalArgumentException.class, () -> PaperNetMeasurements.measure(degenerate));
    }

    private static BigDecimal mm(String value) { return new BigDecimal(value); }
}
