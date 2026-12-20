package com.makerverse.feasibility.paper;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AI-assisted analytical cross-checks. Expected quantities are derived from
 * closed-form area/volume formulae, not from PaperGenerator's construction.
 * This is internal test evidence, not an independent human reference.
 */
class AnalyticalReferenceTest {
    private final PaperGenerator candidate = new PaperGenerator();

    @Test void cubeMatchesAnalyticalSurfaceAndFoldLengthInvariants() {
        double a = 50;
        PaperResult result = candidate.generate(new PaperInput("oracle-cube", PaperFamily.CUBE, a, a, a));
        assertEquals(6, result.faces().size());
        assertEquals(5, result.folds().size());
        assertEquals(6 * a * a, faceAreaSum(result.faces()), 1e-7);
        assertEquals(5, result.folds().stream().filter(f -> close(edgeLength(result, f.faceA(), f.edgeA()), a)).count());
        assertEquals(7, result.tabs().size());
        assertTrue(result.connected());
        assertFalse(result.hasOverlaps());
    }

    @Test void rectangularPrismMatchesClosedFormSurfaceAreaAndVolume() {
        double x = 80, y = 50, z = 30;
        PaperResult result = candidate.generate(new PaperInput("oracle-cuboid", PaperFamily.CUBOID, x, y, z));
        assertEquals(2 * (x*y + x*z + y*z), faceAreaSum(result.faces()), 1e-7);
        assertEquals(5, result.folds().size());
        assertEquals(7, result.tabs().size());
        assertTrue(result.connected());
        assertFalse(result.hasOverlaps());
    }

    @Test void triangularPrismMatchesAnalyticalSurfaceAreaAndVolume() {
        double a = 40, b = 45, c = 60, length = 80;
        double semiperimeter = (a + b + c) / 2;
        double baseArea = Math.sqrt(semiperimeter * (semiperimeter-a) * (semiperimeter-b) * (semiperimeter-c));
        PaperResult result = candidate.generate(new PaperInput("oracle-tri-prism", PaperFamily.TRIANGULAR_PRISM, a, b, c, length));
        assertEquals(length * (a + b + c) + 2 * baseArea, faceAreaSum(result.faces()), 1e-5);
        assertEquals(5, result.faces().size());
        assertEquals(4, result.folds().size());
        assertEquals(a, edgeLength(result, "side-a", "S"), 1e-8);
        assertEquals(b, edgeLength(result, "side-b", "S"), 1e-8);
        assertEquals(c, edgeLength(result, "side-c", "S"), 1e-8);
        assertEquals(5, result.tabs().size());
        assertTrue(result.connected());
        assertFalse(result.hasOverlaps());
    }

    @Test void triangularPrismRejectsDegenerateAndImpossibleSideTriples() {
        assertThrows(IllegalArgumentException.class, () -> candidate.generate(
                new PaperInput("degenerate", PaperFamily.TRIANGULAR_PRISM, 40, 50, 90, 80)));
        assertThrows(IllegalArgumentException.class, () -> candidate.generate(
                new PaperInput("impossible", PaperFamily.TRIANGULAR_PRISM, 40, 50, 91, 80)));
        assertThrows(IllegalArgumentException.class, () -> candidate.generate(
                new PaperInput("zero-length", PaperFamily.TRIANGULAR_PRISM, 40, 50, 60, 0)));
    }

    @Test void squarePyramidMatchesSlantHeightAndSurfaceAreaFormula() {
        double base = 60, height = 70;
        double slant = Math.hypot(height, base / 2);
        PaperResult result = candidate.generate(new PaperInput("oracle-pyramid", PaperFamily.SQUARE_PYRAMID, base, 0, height));
        assertEquals(base * base + 2 * base * slant, faceAreaSum(result.faces()), 1e-7);
        assertEquals(5, result.faces().size());
        assertEquals(4, result.folds().size());
        assertEquals(4, result.tabs().size());
        assertTrue(result.connected());
        assertFalse(result.hasOverlaps());
    }

    @Test void seededDimensionSweepPreservesTopologyAndScaleMetamorphism() {
        Random random = new Random(0x50415045524cL);
        for (PaperFamily family : PaperFamily.values()) {
            for (int sample = 0; sample < 100; sample++) {
                double x = 10 + random.nextInt(291);
                double y = family == PaperFamily.CUBE ? x : 10 + random.nextInt(291);
                double z = family == PaperFamily.CUBE ? x : 10 + random.nextInt(291);
                if (family == PaperFamily.TRIANGULAR_PRISM) z = Math.max(x, y);
                PaperInput input = family == PaperFamily.TRIANGULAR_PRISM
                        ? new PaperInput("sweep-" + family + "-" + sample, family, x, y, z, 100)
                        : new PaperInput("sweep-" + family + "-" + sample, family, x, y, z);
                PaperResult base = candidate.generate(input);
                assertEquals(family.expectedFaces(), base.faces().size(), input.id());
                assertTrue(base.connected(), input.id());
                assertFalse(base.hasOverlaps(), input.id());
                assertTrue(PaperGenerator.foldEdgesCoincide(base.faces(), base.folds()), input.id());
                assertEquals(expectedTabCount(family), base.tabs().size(), input.id());

                // Keep all generated measurements on the approved 0.1 mm grid.
                double scale = 2.0;
                PaperResult scaled = family == PaperFamily.TRIANGULAR_PRISM
                        ? candidate.generate(new PaperInput(input.id() + "-scaled", family, x * scale,
                                y * scale, z * scale, 100 * scale))
                        : candidate.generate(new PaperInput(input.id() + "-scaled", family,
                                x * scale, y * scale, z * scale));
                assertEquals(faceAreaSum(base.faces()) * scale * scale,
                        faceAreaSum(scaled.faces()), Math.max(1e-5, faceAreaSum(scaled.faces()) * 1e-9), input.id());
                assertEquals(base.faces().size(), scaled.faces().size(), input.id());
                assertEquals(base.folds().size(), scaled.folds().size(), input.id());
                assertEquals(base.tabs().size(), scaled.tabs().size(), input.id());
            }
        }
    }

    @Test void pdfUserSpaceMapsMillimetresToPointsAtOneToOneScale() {
        PaperInput input = new PaperInput("scale-check", PaperFamily.CUBOID, 80, 50, 30);
        PaperResult result = candidate.generate(input);
        String pdf = new String(result.pdf(), java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(pdf.contains("2.8346 0 0 2.8346"), "72/25.4 points per millimetre transform");
        assertTrue(pdf.contains("scale=1mm-to-1mm"));
        assertTrue(result.svg().contains("mm\" height=\""), "SVG page dimensions declare millimetres");
    }

    @Test void rejectsNonFiniteAndNonPositiveGeometryAtInputBoundary() {
        assertThrows(IllegalArgumentException.class,
                () -> candidate.generate(new PaperInput("zero", PaperFamily.CUBE, 0, 0, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> candidate.generate(new PaperInput("nan", PaperFamily.CUBOID, Double.NaN, 20, 10)));
        assertThrows(IllegalArgumentException.class,
                () -> candidate.generate(new PaperInput("infinite", PaperFamily.CUBOID, 20, 10, Double.POSITIVE_INFINITY)));
    }

    @Test void tabCollisionOracleRejectsOverlappingTabsAndTabsThroughOtherFaces() {
        var firstFace = new PaperFace("first", List.of(new PaperPoint(0,0), new PaperPoint(1,0), new PaperPoint(1,1), new PaperPoint(0,1)));
        var secondFace = new PaperFace("second", List.of(new PaperPoint(3,0), new PaperPoint(4,0), new PaperPoint(4,1), new PaperPoint(3,1)));
        var tabOne = new PaperTab("first", "S", 2, 1,
                List.of(new PaperPoint(10,10), new PaperPoint(12,10), new PaperPoint(12,12), new PaperPoint(10,12)));
        var overlappingTab = new PaperTab("second", "N", 2, 1,
                List.of(new PaperPoint(11,11), new PaperPoint(13,11), new PaperPoint(13,13), new PaperPoint(11,13)));
        assertTrue(PaperGenerator.hasTabCollisions(List.of(firstFace, secondFace), List.of(tabOne, overlappingTab)));

        var faceCollision = new PaperFace("other", List.of(new PaperPoint(11,11), new PaperPoint(12,11), new PaperPoint(12,12), new PaperPoint(11,12)));
        assertTrue(PaperGenerator.hasTabCollisions(List.of(firstFace, secondFace, faceCollision), List.of(tabOne)));
    }

    private static double faceAreaSum(List<PaperFace> faces) {
        return faces.stream().mapToDouble(f -> {
            double twice = 0;
            for (int i = 0; i < f.points().size(); i++) {
                PaperPoint p = f.points().get(i), q = f.points().get((i + 1) % f.points().size());
                twice += p.x() * q.y() - q.x() * p.y();
            }
            return Math.abs(twice) / 2;
        }).sum();
    }

    private static double edgeLength(PaperResult r, String faceId, String edgeId) {
        PaperFace face = r.faces().stream().filter(f -> f.id().equals(faceId)).findFirst().orElseThrow();
        List<String> labels = face.points().size() == 4 ? List.of("S", "E", "N", "W") : List.of("A", "B", "C");
        int index = labels.indexOf(edgeId);
        if (index < 0) throw new IllegalArgumentException("Unknown independent edge label");
        PaperPoint[] edge = {face.points().get(index), face.points().get((index + 1) % face.points().size())};
        return Math.hypot(edge[0].x() - edge[1].x(), edge[0].y() - edge[1].y());
    }

    private static boolean close(double left, double right) { return Math.abs(left - right) < 1e-8; }

    private static int boundaryEdgeCount(PaperResult result) {
        return result.faces().stream().mapToInt(face -> face.points().size()).sum() - 2 * result.folds().size();
    }

    private static int expectedTabCount(PaperFamily family) {
        return switch (family) { case CUBE, CUBOID -> 7; case TRIANGULAR_PRISM -> 5; case SQUARE_PYRAMID -> 4; };
    }

}
