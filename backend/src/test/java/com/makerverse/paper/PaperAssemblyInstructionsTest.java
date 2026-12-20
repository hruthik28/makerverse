package com.makerverse.paper;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperAssemblyInstructionsTest {
    @Test
    void mapsEachApprovedFoldToOneOrderedInstructionAndBothFaceIds() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cuboid(
                new BigDecimal("20.0"), new BigDecimal("30.0"), new BigDecimal("10.0")));

        var instructions = PaperAssemblyInstructions.generate(net);

        assertEquals(net.folds().size(), instructions.size());
        for (int i = 0; i < instructions.size(); i++) {
            var fold = net.folds().get(i);
            var instruction = instructions.get(i);
            assertEquals(i + 1, instruction.index());
            assertEquals("Join face " + fold.faceA() + " edge " + fold.edgeA()
                    + " to face " + fold.faceB() + " edge " + fold.edgeB() + ".", instruction.text());
            assertEquals(List.of(fold.faceA(), fold.faceB()), instruction.targetIds());
        }
    }

    @Test
    void producesDeterministicImmutableInstructionsAcrossAllFamilies() {
        List<PaperSolidGenerator.Model> models = List.of(
                new PaperSolidGenerator.Cube(new BigDecimal("20.0")),
                new PaperSolidGenerator.TriangularPrism(new BigDecimal("5.0"), new BigDecimal("6.0"),
                        new BigDecimal("7.0"), new BigDecimal("10.0")),
                new PaperSolidGenerator.SquarePyramid(new BigDecimal("4.0"), new BigDecimal("3.0")));

        for (var model : models) {
            var net = PaperNetGenerator.generate(model);
            var first = PaperAssemblyInstructions.generate(net);
            assertEquals(first, PaperAssemblyInstructions.generate(net));
            assertTrue(first.stream().allMatch(instruction -> instruction.index() > 0
                    && !instruction.targetIds().isEmpty()));
            assertThrows(UnsupportedOperationException.class, () -> first.clear());
            assertThrows(UnsupportedOperationException.class, () -> first.getFirst().targetIds().clear());
        }
    }

    @Test
    void rejectsNullNet() {
        assertThrows(NullPointerException.class, () -> PaperAssemblyInstructions.generate(null));
    }

    @Test
    void rejectsFoldReferencesOutsideTheNet() {
        var face = new PaperNetGenerator.Face("base", List.of(new PaperNetGenerator.Point(0, 0),
                new PaperNetGenerator.Point(1, 0), new PaperNetGenerator.Point(1, 1),
                new PaperNetGenerator.Point(0, 1)));
        var bounds = new PaperNetGenerator.Bounds(0, 0, 1, 1);
        assertThrows(IllegalArgumentException.class, () -> PaperAssemblyInstructions.generate(
                new PaperNetGenerator.Net(List.of(face, new PaperNetGenerator.Face("side", face.points())),
                        List.of(new PaperNetGenerator.Fold("base", "N", "missing", "S")), List.of(), bounds, bounds)));
    }
}
