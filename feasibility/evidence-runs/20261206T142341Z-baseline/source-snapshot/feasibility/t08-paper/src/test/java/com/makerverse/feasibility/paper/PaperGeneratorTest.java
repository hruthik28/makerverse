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
        assertEquals(14, result.tabs().size());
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
                case TRIANGULAR_PRISM -> new PaperInput("prism", family, 80, 50, 43.3);
                case SQUARE_PYRAMID -> new PaperInput("pyramid", family, 60, 60, 70);
            };
            var result = generator.generate(input);
            assertTrue(result.connected(), family.toString());
            assertFalse(result.hasOverlaps(), family.toString());
            assertEquals(family.expectedFaces(), result.faces().size(), family.toString());
            assertFalse(result.tabs().isEmpty(), family.toString());
        }
    }

    @Test
    void rejectsNonPositiveOrNonFiniteDimensions() {
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new PaperInput("bad", PaperFamily.CUBE, 0, 10, 10)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new PaperInput("bad", PaperFamily.CUBE, Double.NaN, 10, 10)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new PaperInput("bad", PaperFamily.CUBOID, 10, 10, 0)));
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
        assertTrue(pdf.contains("% TAB front:"));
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
            var input=switch(family){case CUBE->new PaperInput("cube",family,50,50,50);case CUBOID->new PaperInput("box",family,80,50,30);case TRIANGULAR_PRISM->new PaperInput("prism",family,80,50,43);case SQUARE_PYRAMID->new PaperInput("pyramid",family,60,60,70);};
            var r=generator.generate(input);
            assertTrue(PaperGenerator.foldEdgesCoincide(r.faces(),r.folds()),family.toString());
        }
        var t1=new PaperTab("a","E",10,8,java.util.List.of(new PaperPoint(0,0),new PaperPoint(10,0),new PaperPoint(10,8),new PaperPoint(0,8)));
        var t2=new PaperTab("b","W",10,8,java.util.List.of(new PaperPoint(5,2),new PaperPoint(15,2),new PaperPoint(15,6),new PaperPoint(5,6)));
        assertTrue(PaperGenerator.hasTabCollisions(java.util.List.of(),java.util.List.of(t1,t2)));
    }
}
