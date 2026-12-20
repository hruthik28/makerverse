package com.makerverse.paper;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperNetMarkingsTest {
    @Test
    void foldMarksExactlyFollowApprovedFoldEdgesAndCutsAreUnionBoundary() {
        List<PaperSolidGenerator.Model> models = List.of(
                new PaperSolidGenerator.Cube(mm("20.0")),
                new PaperSolidGenerator.Cuboid(mm("20.0"), mm("30.0"), mm("10.0")),
                new PaperSolidGenerator.TriangularPrism(mm("5.0"), mm("6.0"), mm("7.0"), mm("10.0")),
                new PaperSolidGenerator.SquarePyramid(mm("4.0"), mm("3.0")));

        for (var model : models) {
            var net = PaperNetGenerator.generate(model);
            var markings = PaperNetMarkings.generate(net);

            assertEquals(net.folds().size(), markings.foldLines().size());
            assertFalse(markings.cutLines().isEmpty());
            assertTrue(markings.foldLines().stream().allMatch(line -> line.type() == PaperNetMarkings.Type.FOLD));
            assertTrue(markings.cutLines().stream().allMatch(line -> line.type() == PaperNetMarkings.Type.CUT));
            assertTrue(markings.lines().stream().allMatch(line -> line.start().x() != line.end().x()
                    || line.start().y() != line.end().y()));
            assertEquals(markings, PaperNetMarkings.generate(net));

            for (var fold : net.folds()) {
                var face = net.faces().stream().filter(candidate -> candidate.id().equals(fold.faceA()))
                        .findFirst().orElseThrow();
                var edgePoints = edge(face, fold.edgeA());
                assertTrue(markings.foldLines().stream().anyMatch(line -> sameSegment(line, edgePoints)),
                        fold.toString());
            }
            for (var cut : markings.cutLines()) {
                assertFalse(markings.foldLines().stream().anyMatch(fold -> sameSegment(cut, fold)));
            }
        }
    }

    @Test
    void markingCollectionsAreImmutableAndNullNetsAreRejected() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cube(mm("20.0")));
        var markings = PaperNetMarkings.generate(net);

        assertTrue(markings.lines().size() > 0);
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class,
                () -> markings.lines().clear());
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> PaperNetMarkings.generate(null));
    }

    @Test
    void rejectsDegenerateFacePolygons() {
        var face = new PaperNetGenerator.Face("flat", List.of(new PaperNetGenerator.Point(0, 0),
                new PaperNetGenerator.Point(1, 0), new PaperNetGenerator.Point(2, 0)));
        var bounds = new PaperNetGenerator.Bounds(0, 0, 2, 0);
        var net = new PaperNetGenerator.Net(List.of(face), List.of(), List.of(), bounds, bounds);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> PaperNetMarkings.generate(net));
    }

    private static BigDecimal mm(String value) { return new BigDecimal(value); }

    private static PaperNetGenerator.Point[] edge(PaperNetGenerator.Face face, String edgeId) {
        List<String> names = face.points().size() == 4 ? List.of("S", "E", "N", "W") : List.of("A", "B", "C");
        int index = names.indexOf(edgeId);
        return new PaperNetGenerator.Point[]{face.points().get(index), face.points().get((index + 1) % face.points().size())};
    }

    private static boolean sameSegment(PaperNetMarkings.Line line, PaperNetGenerator.Point[] points) {
        return sameEndpoints(line.start(), line.end(), points[0], points[1]);
    }

    private static boolean sameSegment(PaperNetMarkings.Line first, PaperNetMarkings.Line second) {
        return sameEndpoints(first.start(), first.end(), second.start(), second.end());
    }

    private static boolean sameEndpoints(PaperNetGenerator.Point a, PaperNetGenerator.Point b,
                                         PaperNetGenerator.Point c, PaperNetGenerator.Point d) {
        return a.equals(c) && b.equals(d) || a.equals(d) && b.equals(c);
    }
}
