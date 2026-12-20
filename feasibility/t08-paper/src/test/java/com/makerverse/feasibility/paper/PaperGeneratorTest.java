package com.makerverse.feasibility.paper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaperGeneratorTest {
    private final PaperGenerator generator = new PaperGenerator();

    @Test
    void cubeHasSixStableFacesAndConnectedNet() {
        var result = generator.generate(new PaperInput("cube-50", PaperFamily.CUBE, 50, 50, 50));
        assertEquals(6, result.faces().size());
        assertEquals(5, result.folds().size());
        assertEquals(7, result.tabs().size());
        assertTrue(result.connected());
        assertFalse(result.hasOverlaps());
        assertEquals(6, result.faces().stream().map(PaperFace::id).distinct().count());
    }

    @Test
    void allApprovedFamiliesProduceConnectedNonOverlappingNets() {
        for (var family : PaperFamily.values()) {
            var input = switch (family) {
                case CUBE -> new PaperInput("cube", family, 50, 50, 50);
                case CUBOID -> new PaperInput("cuboid", family, 80, 50, 30);
                case TRIANGULAR_PRISM -> new PaperInput("prism", family, 40, 45, 60, 80);
                case SQUARE_PYRAMID -> new PaperInput("pyramid", family, 60, 60, 70);
            };
            var result = generator.generate(input);
            assertTrue(result.connected(), family.toString());
            assertFalse(result.hasOverlaps(), family.toString());
            assertFalse(result.hasTabCollisions(), family.toString());
            assertEquals(family.expectedFaces(), result.faces().size(), family.toString());
            assertFalse(result.tabs().isEmpty(), family.toString());
        }
    }

    @Test
    void candidateTabSeamsMatchTheApprovedPerFamilyAssignments() {
        var expected = java.util.Map.of(
                PaperFamily.CUBE, java.util.List.of("north:W", "north:E", "south:W", "south:E", "top:N", "top:W", "top:E"),
                PaperFamily.CUBOID, java.util.List.of("north:W", "north:E", "south:W", "south:E", "top:N", "top:W", "top:E"),
                PaperFamily.TRIANGULAR_PRISM, java.util.List.of("side-b:E", "end-a:B", "end-a:C", "end-b:B", "end-b:C"),
                PaperFamily.SQUARE_PYRAMID, java.util.List.of("north:B", "east:C", "south:C", "west:B"));
        for (var family : PaperFamily.values()) {
            var input = switch (family) {
                case CUBE -> new PaperInput("cube-tabs", family, 20, 20, 20);
                case CUBOID -> new PaperInput("cuboid-tabs", family, 30, 20, 10);
                case TRIANGULAR_PRISM -> new PaperInput("prism-tabs", family, 20, 25, 30, 40);
                case SQUARE_PYRAMID -> new PaperInput("pyramid-tabs", family, 20, 20, 25);
            };
            var actual = generator.generate(input).tabs().stream()
                    .map(t -> t.faceId() + ":" + t.edgeId()).toList();
            assertEquals(expected.get(family), actual, family.toString());
        }
    }

    @Test
    void twoAnalyticalConfigurationsPerFamilyPreserveSurfaceAreaAndFitStandardSheets() {
        var cases = java.util.List.of(
                new Case(new PaperInput("cube-small", PaperFamily.CUBE, 20, 20, 20), 6 * 20 * 20),
                new Case(new PaperInput("cube-large", PaperFamily.CUBE, 25, 25, 25), 6 * 25 * 25),
                new Case(new PaperInput("cuboid-small", PaperFamily.CUBOID, 80, 50, 30), 2 * (80 * 50 + 80 * 30 + 50 * 30)),
                new Case(new PaperInput("cuboid-large", PaperFamily.CUBOID, 90, 50, 25), 2 * (90 * 50 + 90 * 25 + 50 * 25)),
                new Case(new PaperInput("prism-small", PaperFamily.TRIANGULAR_PRISM, 40, 45, 60, 80),
                        triangularPrismArea(40, 45, 60, 80)),
                new Case(new PaperInput("prism-large", PaperFamily.TRIANGULAR_PRISM, 30, 40, 50, 70),
                        triangularPrismArea(30, 40, 50, 70)),
                new Case(new PaperInput("pyramid-small", PaperFamily.SQUARE_PYRAMID, 60, 60, 70),
                        squarePyramidArea(60, 70)),
                new Case(new PaperInput("pyramid-large", PaperFamily.SQUARE_PYRAMID, 80, 80, 100),
                        squarePyramidArea(80, 100)));
        var planner = new PaperSheetPlanner();
        var projectId = java.util.UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458");
        for (var testCase : cases) {
            var result = generator.generate(testCase.input());
            var repeated = generator.generate(testCase.input());
            assertEquals(testCase.surfaceArea(), result.faces().stream().mapToDouble(PaperGeneratorTest::area).sum(), 1e-7,
                    testCase.input().id() + " independent surface area");
            assertEquals(testCase.input().family().expectedFaces(), result.faces().size(), testCase.input().id());
            assertEquals(result.faces().size(), result.faces().stream().map(PaperFace::id).distinct().count(), testCase.input().id());
            assertTrue(result.connected(), testCase.input().id());
            assertFalse(result.hasOverlaps(), testCase.input().id());
            assertFalse(result.hasTabCollisions(), testCase.input().id());
            assertTrue(PaperGenerator.foldEdgesCoincide(result.faces(), result.folds()), testCase.input().id());
            assertEquals(result.svg(), repeated.svg(), testCase.input().id());
            assertArrayEquals(result.pdf(), repeated.pdf(), testCase.input().id());
            for (var sheet : java.util.List.of(
                    new PaperSheetSpec(210, 297, 8, 8, 8, 8),
                    new PaperSheetSpec(297, 210, 8, 8, 8, 8),
                    new PaperSheetSpec(297, 420, 8, 8, 8, 8),
                    new PaperSheetSpec(420, 297, 8, 8, 8, 8))) {
                var plan = planner.plan(result, sheet, projectId, 1);
                var bounds = plan.contentBounds();
                double availableWidth = sheet.widthMm() - sheet.leftMm() - sheet.rightMm();
                double availableHeight = sheet.heightMm() - sheet.topMm() - sheet.bottomMm();
                boolean expectedFit = bounds.widthMm() <= availableWidth && bounds.heightMm() <= availableHeight
                        || bounds.heightMm() <= availableWidth && bounds.widthMm() <= availableHeight;
                assertEquals(expectedFit ? "READY" : "BLOCKED", plan.status(),
                        testCase.input().id() + " standard sheet " + sheet);
                if (expectedFit) {
                    assertEquals(result.folds().size(), plan.instructions().size(), testCase.input().id());
                    assertNotNull(plan.svg(), testCase.input().id());
                    assertNotNull(plan.pdf(), testCase.input().id());
                    assertNotNull(plan.svgZip(), testCase.input().id());
                    var repeatedPlan = planner.plan(repeated, sheet, projectId, 1);
                    assertEquals(plan.svg(), repeatedPlan.svg(), testCase.input().id());
                    assertArrayEquals(plan.pdf(), repeatedPlan.pdf(), testCase.input().id());
                    assertArrayEquals(plan.svgZip(), repeatedPlan.svgZip(), testCase.input().id());
                    assertTrue(plan.svg().contains("width=\"" + decimal(sheet.widthMm()) + "mm\" height=\"" + decimal(sheet.heightMm()) + "mm\""), testCase.input().id());
                    String pdf = new String(plan.pdf(), java.nio.charset.StandardCharsets.US_ASCII);
                    assertTrue(pdf.contains("/MediaBox [0 0 " + pt(sheet.widthMm()) + " " + pt(sheet.heightMm()) + "]"), testCase.input().id());
                    try (var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(plan.svgZip()))) {
                        var entries = new java.util.ArrayList<String>();
                        for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) entries.add(entry.getName());
                        assertEquals(java.util.List.of("makerverse-paper-" + projectId + "-r1-sheet-001.svg", "manifest.json"), entries, testCase.input().id());
                    } catch (java.io.IOException ex) { throw new AssertionError("ZIP read failed", ex); }
                }
                else assertEquals("LAYOUT_DOES_NOT_FIT", plan.findings().get(0).code(), testCase.input().id());
                if (expectedFit) assertTrue(plan.instructions().stream().allMatch(instruction ->
                        instruction.targetIds().size() == 2 && instruction.targetIds().stream().allMatch(faceId ->
                                result.faces().stream().anyMatch(face -> face.id().equals(faceId)))), testCase.input().id());
            }
        }
    }

    @Test
    void rejectsNonPositiveOrNonFiniteDimensions() {
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new PaperInput("bad", PaperFamily.CUBE, 0, 10, 10)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new PaperInput("bad", PaperFamily.CUBE, Double.NaN, 10, 10)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new PaperInput("bad", PaperFamily.CUBOID, 10, 10, 0)));
    }

    @Test
    void approvedGeometryBoundsAndTenthMillimetrePrecisionAreEnforced() {
        assertDoesNotThrow(() -> generator.generate(new PaperInput("minimum", PaperFamily.CUBE, 1, 1, 1)));
        assertDoesNotThrow(() -> generator.generate(new PaperInput("maximum", PaperFamily.CUBE, 10_000, 10_000, 10_000)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new PaperInput("below-min", PaperFamily.CUBE, 0.9, 0.9, 0.9)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new PaperInput("above-max", PaperFamily.CUBE, 10_000.1, 10_000, 10_000)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new PaperInput("excess-precision", PaperFamily.CUBE, 1.05, 1.0, 1.0)));
    }

    @Test
    void frozenLegacyTriangleFixtureRemainsIsolatedAndReproducible() {
        var input = new PaperInput("legacy-triangle", PaperFamily.TRIANGULAR_PRISM, 80, 50, 43.301270);
        var first = generator.generate(input);
        var second = generator.generate(input);
        assertEquals(5, first.faces().size());
        assertEquals(4, first.folds().size());
        assertFalse(first.tabs().isEmpty());
        assertArrayEquals(first.pdf(), second.pdf());
    }

    @Test
    void repeatedGenerationHasIdenticalSvgAndPdfBytes() {
        var input = new PaperInput("repeat", PaperFamily.CUBOID, 80, 50, 30);
        var first = generator.generate(input);
        var second = generator.generate(input);
        assertArrayEquals(first.svg().getBytes(java.nio.charset.StandardCharsets.UTF_8), second.svg().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertArrayEquals(first.pdf(), second.pdf());
    }

    @Test
    void candidateTabsHaveExplicitGeometryInExport() {
        var result = generator.generate(new PaperInput("tabs", PaperFamily.CUBE, 50, 50, 50));
        assertTrue(result.svg().contains("class=\"candidate-tabs\""));
        assertEquals(result.tabs().size(), result.svg().split("data-edge=", -1).length - 1);
        assertTrue(result.tabs().stream().allMatch(t -> t.polygon().size() == 4 && t.candidateDepthMm() > 0));
        var pdf = new String(result.pdf(), java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(pdf.contains("% TAB north:"));
        assertTrue(pdf.contains("h\nf"));
        assertTrue(result.svg().contains("class=\"candidate-folds\""));
    }

    @Test
    void overlapValidatorRejectsIntersectingFaceInteriors() {
        var left = new PaperFace("left", java.util.List.of(new PaperPoint(0, 0), new PaperPoint(10, 0), new PaperPoint(10, 10), new PaperPoint(0, 10)));
        var overlapping = new PaperFace("overlapping", java.util.List.of(new PaperPoint(5, 5), new PaperPoint(15, 5), new PaperPoint(15, 15), new PaperPoint(5, 15)));
        assertTrue(PaperGenerator.hasOverlaps(java.util.List.of(left, overlapping)));
    }

    @Test
    void connectivityValidatorRejectsDisconnectedFaceGraph() {
        var a = new PaperFace("a", java.util.List.of(new PaperPoint(0, 0), new PaperPoint(10, 0), new PaperPoint(10, 10), new PaperPoint(0, 10)));
        var b = new PaperFace("b", java.util.List.of(new PaperPoint(20, 0), new PaperPoint(30, 0), new PaperPoint(30, 10), new PaperPoint(20, 10)));
        assertFalse(PaperGenerator.isConnectedNet(java.util.List.of(a, b), java.util.List.of()));
    }

    @Test
    void polygonOverlapUsesActualConvexShapeNotOnlyBoundingBoxes() {
        var a = new PaperFace("a", java.util.List.of(new PaperPoint(0, 0), new PaperPoint(10, 0), new PaperPoint(0, 10)));
        var b = new PaperFace("b", java.util.List.of(new PaperPoint(10, 10), new PaperPoint(10, 5), new PaperPoint(5, 10)));
        assertFalse(PaperGenerator.hasOverlaps(java.util.List.of(a,b)));
    }

    @Test
    void allGeneratedFoldEdgesCoincideAndCandidateTabCollisionsAreReported() {
        for(var family:PaperFamily.values()){
            var input=switch(family){case CUBE->new PaperInput("cube",family,50,50,50);case CUBOID->new PaperInput("box",family,80,50,30);case TRIANGULAR_PRISM->new PaperInput("prism",family,40,45,60,80);case SQUARE_PYRAMID->new PaperInput("pyramid",family,60,60,70);};
            var r=generator.generate(input);
            assertTrue(PaperGenerator.foldEdgesCoincide(r.faces(),r.folds()),family.toString());
        }
        var t1=new PaperTab("a","E",10,8,java.util.List.of(new PaperPoint(0,0),new PaperPoint(10,0),new PaperPoint(10,8),new PaperPoint(0,8)));
        var t2=new PaperTab("b","W",10,8,java.util.List.of(new PaperPoint(5,2),new PaperPoint(15,2),new PaperPoint(15,6),new PaperPoint(5,6)));
        assertTrue(PaperGenerator.hasTabCollisions(java.util.List.of(),java.util.List.of(t1,t2)));
    }

    private static double triangularPrismArea(double a, double b, double c, double length) {
        double s = (a + b + c) / 2.0;
        double base = Math.sqrt(s * (s - a) * (s - b) * (s - c));
        return 2 * base + length * (a + b + c);
    }

    private static double squarePyramidArea(double edge, double verticalHeight) {
        double slant = Math.hypot(verticalHeight, edge / 2.0);
        return edge * edge + 2 * edge * slant;
    }

    private static double area(PaperFace face) {
        double twice = 0;
        for (int i = 0; i < face.points().size(); i++) {
            PaperPoint a = face.points().get(i);
            PaperPoint b = face.points().get((i + 1) % face.points().size());
            twice += a.x() * b.y() - b.x() * a.y();
        }
        return Math.abs(twice) / 2.0;
    }

    private static String pt(double mm) { return String.format(java.util.Locale.ROOT, "%.4f", mm * 72.0 / 25.4); }
    private static String decimal(double value) { return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString(); }

    private record Case(PaperInput input, double surfaceArea) { }
}
