package com.makerverse.paper;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperNetGeneratorTest {
    @Test
    void cuboidUsesApprovedCrossTreeAndSevenFixedTabs() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cuboid(
                mm("20.0"), mm("30.0"), mm("10.0")));

        assertEquals(List.of("base", "north", "top", "south", "west", "east"),
                net.faces().stream().map(PaperNetGenerator.Face::id).toList());
        assertEquals(5, net.folds().size());
        assertEquals(7, net.tabs().size());
        assertEquals(new PaperNetGenerator.Bounds(-10, -10, 30, 70), net.bounds());
        assertTrue(net.folds().stream().anyMatch(fold -> fold.faceA().equals("north")
                && fold.edgeA().equals("N") && fold.faceB().equals("top") && fold.edgeB().equals("S")));
    }

    @Test
    void cubeUsesSameTopologyWithEqualDimensions() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cube(mm("20.0")));

        assertEquals(6, net.faces().size());
        assertEquals(5, net.folds().size());
        assertEquals(new PaperNetGenerator.Bounds(-20, -20, 40, 60), net.bounds());
    }

    @Test
    void triangularPrismUsesGeneralTriangleStripAndOppositeEndFaces() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.TriangularPrism(
                mm("5.0"), mm("5.0"), mm("6.0"), mm("10.0")));

        assertEquals(List.of("side-a", "side-c", "side-b", "end-a", "end-b"),
                net.faces().stream().map(PaperNetGenerator.Face::id).toList());
        assertEquals(4, net.folds().size());
        assertEquals(5, net.tabs().size());
        assertEquals(16, net.bounds().maxX());
        assertEquals(-4.8, net.bounds().minY(), 1e-12);
        assertEquals(14.8, net.bounds().maxY(), 1e-12);
        assertTrue(net.folds().stream().anyMatch(fold -> fold.faceA().equals("end-b")
                && fold.faceB().equals("side-a")));
    }

    @Test
    void asymmetricTriangleUsesSameCanonicalSideOrientationAsTheSolid() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.TriangularPrism(
                mm("5.0"), mm("6.0"), mm("7.0"), mm("10.0")));

        assertEquals(1.2, net.faces().stream().filter(face -> face.id().equals("end-a")).findFirst()
                .orElseThrow().points().get(2).x(), 1e-12);
    }

    @Test
    void squarePyramidUsesCenteredSquareAndFourLateralFaces() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.SquarePyramid(mm("4.0"), mm("3.0")));

        assertEquals(List.of("base", "north", "east", "south", "west"),
                net.faces().stream().map(PaperNetGenerator.Face::id).toList());
        assertEquals(4, net.folds().size());
        assertEquals(4, net.tabs().size());
        assertEquals(-Math.sqrt(13), net.bounds().minX(), 1e-12);
        assertEquals(4 + Math.sqrt(13), net.bounds().maxY(), 1e-12);
    }

    @Test
    void tabsExtendEightMillimetresAndTaperByTenPercentAtBothEnds() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cube(mm("20.0")));
        var tab = net.tabs().getFirst();

        assertEquals(8.0, tab.depthMm());
        assertEquals(tab.seamLengthMm() * .1, tab.endInsetMm(), 1e-12);
        assertEquals(4, tab.points().size());
        assertTrue(net.tabs().stream().allMatch(candidate -> candidate.depthMm() == 8.0));
    }

    @Test
    void everyFamilyUsesTheApprovedTabSeamAssignmentsAndTabInclusiveBounds() {
        var box = PaperNetGenerator.generate(new PaperSolidGenerator.Cube(mm("20.0")));
        var prism = PaperNetGenerator.generate(new PaperSolidGenerator.TriangularPrism(
                mm("5.0"), mm("6.0"), mm("7.0"), mm("10.0")));
        var pyramid = PaperNetGenerator.generate(new PaperSolidGenerator.SquarePyramid(mm("4.0"), mm("3.0")));

        assertEquals(List.of("north:W", "north:E", "south:W", "south:E", "top:N", "top:W", "top:E"),
                tabEdges(box));
        assertEquals(List.of("side-b:E", "end-a:B", "end-a:C", "end-b:B", "end-b:C"), tabEdges(prism));
        assertEquals(List.of("north:B", "east:C", "south:C", "west:B"), tabEdges(pyramid));
        assertEquals(-20, box.cutBounds().minY());
        assertEquals(68, box.cutBounds().maxY());
    }

    @Test
    void netAndItsCollectionsAreDeterministicAndImmutable() {
        var input = new PaperSolidGenerator.TriangularPrism(mm("5.0"), mm("5.0"), mm("6.0"), mm("10.0"));
        var first = PaperNetGenerator.generate(input);
        var second = PaperNetGenerator.generate(input);

        assertEquals(first, second);
        assertThrows(UnsupportedOperationException.class, () -> first.faces().clear());
        assertThrows(UnsupportedOperationException.class, () -> first.tabs().getFirst().points().clear());
    }

    @Test
    void impossibleTriangleAndNullModelAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> PaperNetGenerator.generate(
                new PaperSolidGenerator.TriangularPrism(mm("1.0"), mm("1.0"), mm("2.0"), mm("5.0"))));
        assertThrows(NullPointerException.class, () -> PaperNetGenerator.generate(null));
    }

    @Test
    void geometricallyValidTriangleWithOverlappingFixedTabsIsRejectedAsInvalidNet() {
        var model = new PaperSolidGenerator.TriangularPrism(mm("1.0"), mm("1.9"), mm("1.0"), mm("1.0"));
        PaperSolidGenerator.generate(model); // The solid is valid; its fixed-tab net is not.
        var faceOverlap = assertThrows(IllegalArgumentException.class, () -> PaperNetGenerator.generate(model));
        assertEquals("Generated tab overlaps another face", faceOverlap.getMessage());
        var tabsOverlap = new PaperSolidGenerator.TriangularPrism(mm("1.0"), mm("1.0"), mm("1.5"), mm("1.0"));
        PaperSolidGenerator.generate(tabsOverlap);
        assertEquals("Generated tabs overlap", assertThrows(IllegalArgumentException.class,
                () -> PaperNetGenerator.generate(tabsOverlap)).getMessage());
        // A non-overlapping net remains available without changing the fixed tab geometry.
        assertEquals(5, PaperNetGenerator.generate(new PaperSolidGenerator.TriangularPrism(
                mm("5.0"), mm("6.0"), mm("7.0"), mm("10.0"))).tabs().size());
    }

    @Test
    void everyFamilyKeepsGeneratedTabsClearOfOtherFacesAndTabs() {
        var models = List.of(
                new PaperSolidGenerator.Cube(mm("1.0")), new PaperSolidGenerator.Cube(mm("20.0")),
                new PaperSolidGenerator.Cuboid(mm("1.0"), mm("9.0"), mm("3.0")),
                new PaperSolidGenerator.Cuboid(mm("70.0"), mm("20.0"), mm("11.0")),
                new PaperSolidGenerator.TriangularPrism(mm("5.0"), mm("6.0"), mm("7.0"), mm("10.0")),
                new PaperSolidGenerator.TriangularPrism(mm("10.0"), mm("10.0"), mm("10.0"), mm("20.0")),
                new PaperSolidGenerator.SquarePyramid(mm("4.0"), mm("3.0")),
                new PaperSolidGenerator.SquarePyramid(mm("30.0"), mm("8.0")));
        for (var model : models) {
            var net = PaperNetGenerator.generate(model);
            assertTrue(!net.tabs().isEmpty(), model.toString());
            for (int i = 0; i < net.tabs().size(); i++) {
                var tab = net.tabs().get(i);
                assertEquals(8.0, tab.depthMm());
                for (var face : net.faces()) {
                    if (!face.id().equals(tab.faceId())) assertTrue(
                            intersectionEmpty(tab.points(), face.points()), model + " tab/face " + face.id());
                }
                for (int j = i + 1; j < net.tabs().size(); j++) {
                    assertTrue(intersectionEmpty(tab.points(), net.tabs().get(j).points()), model + " tab/tab");
                }
            }
        }
    }

    @Test
    void validationRejectsMissingDuplicateTabsAndForgedBoundsAcrossFamilies() {
        var models = List.of(new PaperSolidGenerator.Cube(mm("20.0")),
                new PaperSolidGenerator.Cuboid(mm("30.0"), mm("20.0"), mm("15.0")),
                new PaperSolidGenerator.TriangularPrism(mm("5.0"), mm("6.0"), mm("7.0"), mm("10.0")),
                new PaperSolidGenerator.SquarePyramid(mm("30.0"), mm("20.0")));
        for (var model : models) {
            var net = PaperNetGenerator.generate(model);
            PaperNetGenerator.validate(net);
            var missing = net.tabs().subList(1, net.tabs().size());
            assertThrows(IllegalArgumentException.class, () -> PaperNetGenerator.validate(
                    new PaperNetGenerator.Net(net.faces(), net.folds(), missing, net.bounds(), net.cutBounds())));
            var duplicate = new java.util.ArrayList<>(net.tabs());
            duplicate.add(net.tabs().getFirst());
            assertThrows(IllegalArgumentException.class, () -> PaperNetGenerator.validate(
                    new PaperNetGenerator.Net(net.faces(), net.folds(), duplicate, net.bounds(), net.cutBounds())));
            var forged = new PaperNetGenerator.Bounds(0, 0, 1, 1);
            assertThrows(IllegalArgumentException.class, () -> PaperNetGenerator.validate(
                    new PaperNetGenerator.Net(net.faces(), net.folds(), net.tabs(), forged, net.cutBounds())));
            assertThrows(IllegalArgumentException.class, () -> PaperNetGenerator.validate(
                    new PaperNetGenerator.Net(net.faces(), net.folds(), net.tabs(), net.bounds(), forged)));
        }
    }

    private static boolean intersectionEmpty(List<PaperNetGenerator.Point> a, List<PaperNetGenerator.Point> b) {
        var overlap = new java.awt.geom.Area(path(a));
        overlap.intersect(new java.awt.geom.Area(path(b)));
        return overlap.isEmpty();
    }

    private static java.awt.geom.Path2D path(List<PaperNetGenerator.Point> points) {
        var path = new java.awt.geom.Path2D.Double();
        path.moveTo(points.getFirst().x(), points.getFirst().y());
        for (var point : points.subList(1, points.size())) path.lineTo(point.x(), point.y());
        path.closePath();
        return path;
    }

    private static BigDecimal mm(String value) { return new BigDecimal(value); }
    private static List<String> tabEdges(PaperNetGenerator.Net net) {
        return net.tabs().stream().map(tab -> tab.faceId() + ":" + tab.edgeId()).toList();
    }
}
