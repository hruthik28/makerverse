package com.makerverse.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaperSheetLayoutTest {
    @Test
    void everyApprovedFamilyFitsItsExactTabInclusiveBoundaryDeterministically() {
        for (var model : models()) {
            var net = PaperNetGenerator.generate(model);
            var size = PaperNetMeasurements.measure(net);
            var sheet = sheet(size.widthMm(), size.heightMm(), 0, 0, 0, 0,
                    List.of(PaperSheetLayout.Orientation.AS_SUPPLIED));

            var first = PaperSheetLayout.assess(net, sheet);
            assertEquals(PaperSheetLayout.Status.FITS, first.status());
            assertEquals(first, PaperSheetLayout.assess(net, sheet));
            assertEquals(0, first.placement().netRotationDegrees());
            assertEquals(size.widthMm(), first.placement().placedBounds().maxX(), 0.0);
            assertEquals(size.heightMm(), first.placement().placedBounds().maxY(), 0.0);
            assertEquals(PaperSheetLayout.Status.FITS, PaperSheetLayout.assess(net,
                    sheet(Math.nextUp(size.widthMm()), Math.nextUp(size.heightMm()), 0, 0, 0, 0,
                            List.of(PaperSheetLayout.Orientation.AS_SUPPLIED))).status());
            assertEquals(PaperSheetLayout.Status.DOES_NOT_FIT, PaperSheetLayout.assess(net,
                    sheet(Math.nextDown(size.widthMm()), Math.nextDown(size.heightMm()), 0, 0, 0, 0,
                            List.of(PaperSheetLayout.Orientation.AS_SUPPLIED))).status());
        }
    }

    @Test
    void justOutsideBoundaryDoesNotFitAndWholeNetQuarterTurnCanFit() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cuboid(mm("30.0"), mm("20.0"), mm("10.0")));
        var size = PaperNetMeasurements.measure(net);
        assertEquals(PaperSheetLayout.Status.DOES_NOT_FIT, PaperSheetLayout.assess(net,
                sheet(Math.nextDown(size.widthMm()), Math.nextDown(size.heightMm()), 0, 0, 0, 0,
                        List.of(PaperSheetLayout.Orientation.AS_SUPPLIED))).status());

        var rotated = PaperSheetLayout.assess(net, sheet(size.heightMm(), size.widthMm(), 0, 0, 0, 0,
                List.of(PaperSheetLayout.Orientation.AS_SUPPLIED)));
        assertEquals(PaperSheetLayout.Status.FITS, rotated.status());
        assertEquals(90, rotated.placement().netRotationDegrees());
    }

    @Test
    void profileOrientationIsChosenInCanonicalOrderAndPlacementHonorsMargins() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cube(mm("20.0")));
        var size = PaperNetMeasurements.measure(net);
        var margins = sheet(size.widthMm() + 20, size.heightMm() + 20, 5, 5, 5, 5,
                List.of(PaperSheetLayout.Orientation.LANDSCAPE, PaperSheetLayout.Orientation.PORTRAIT));

        var placed = PaperSheetLayout.assess(net, margins);

        assertEquals(PaperSheetLayout.Status.FITS, placed.status());
        assertEquals(PaperSheetLayout.Orientation.PORTRAIT, placed.placement().sheetOrientation());
        assertEquals(5.0, placed.placement().printableBounds().minX(), 0.0);
        assertEquals(5.0, placed.placement().printableBounds().minY(), 0.0);
        assertTrue(placed.placement().placedBounds().minX() >= placed.placement().printableBounds().minX());
        assertTrue(placed.placement().placedBounds().maxX() <= placed.placement().printableBounds().maxX());
        assertTrue(placed.placement().placedBounds().minY() >= placed.placement().printableBounds().minY());
        assertTrue(placed.placement().placedBounds().maxY() <= placed.placement().printableBounds().maxY());
        assertAllPointsContained(net, placed.placement());
    }

    @Test
    void landscapeOnlyProfileOrientationSwapsSheetDimensions() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cuboid(mm("30.0"), mm("20.0"), mm("10.0")));
        var size = PaperNetMeasurements.measure(net);
        var result = PaperSheetLayout.assess(net, sheet(size.heightMm(), size.widthMm(), 0, 0, 0, 0,
                List.of(PaperSheetLayout.Orientation.LANDSCAPE)));
        assertEquals(PaperSheetLayout.Status.FITS, result.status());
        assertEquals(PaperSheetLayout.Orientation.LANDSCAPE, result.placement().sheetOrientation());
        assertEquals(0, result.placement().netRotationDegrees());
    }

    @Test
    void zeroPrintableAreaIsInvalidAndMalformedDimensionsAreRejected() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cube(mm("20.0")));
        var invalidArea = PaperSheetLayout.assess(net, sheet(20, 20, 10, 0, 10, 0,
                List.of(PaperSheetLayout.Orientation.AS_SUPPLIED)));
        assertEquals(PaperSheetLayout.Status.INVALID, invalidArea.status());
        assertEquals("ZERO_PRINTABLE_AREA", invalidArea.findings().getFirst().code());
        assertThrows(IllegalArgumentException.class, () -> sheet(.9, 20, 0, 0, 0, 0,
                List.of(PaperSheetLayout.Orientation.AS_SUPPLIED)));
        assertThrows(IllegalArgumentException.class, () -> sheet(20, 20, -0.1, 0, 0, 0,
                List.of(PaperSheetLayout.Orientation.AS_SUPPLIED)));
        assertThrows(IllegalArgumentException.class, () -> sheet(20, 20, 0, 0, 0, 0, List.of()));
    }

    @Test
    void malformedDisconnectedNetIsRejectedInsteadOfClassifiedAsFit() {
        var first = new PaperNetGenerator.Face("first", List.of(new PaperNetGenerator.Point(0, 0),
                new PaperNetGenerator.Point(10, 0), new PaperNetGenerator.Point(10, 10),
                new PaperNetGenerator.Point(0, 10)));
        var second = new PaperNetGenerator.Face("second", List.of(new PaperNetGenerator.Point(20, 0),
                new PaperNetGenerator.Point(30, 0), new PaperNetGenerator.Point(30, 10),
                new PaperNetGenerator.Point(20, 10)));
        var net = new PaperNetGenerator.Net(List.of(first, second),
                List.of(new PaperNetGenerator.Fold("first", "N", "second", "S")), List.of(),
                new PaperNetGenerator.Bounds(0, 0, 30, 10), new PaperNetGenerator.Bounds(0, 0, 30, 10));
        assertThrows(IllegalArgumentException.class, () -> PaperSheetLayout.assess(net,
                sheet(100, 100, 0, 0, 0, 0, List.of(PaperSheetLayout.Orientation.AS_SUPPLIED))));
    }

    @Test
    void permittedProfileOrientationsAreCanonicalizedRatherThanInputOrdered() {
        var net = PaperNetGenerator.generate(new PaperSolidGenerator.Cube(mm("20.0")));
        var size = PaperNetMeasurements.measure(net);
        var a = sheet(size.widthMm() + 20, size.heightMm() + 20, 0, 0, 0, 0,
                List.of(PaperSheetLayout.Orientation.LANDSCAPE, PaperSheetLayout.Orientation.PORTRAIT));
        var b = sheet(size.widthMm() + 20, size.heightMm() + 20, 0, 0, 0, 0,
                List.of(PaperSheetLayout.Orientation.PORTRAIT, PaperSheetLayout.Orientation.LANDSCAPE));
        assertEquals(PaperSheetLayout.assess(net, a), PaperSheetLayout.assess(net, b));
    }

    private static List<PaperSolidGenerator.Model> models() {
        return List.of(new PaperSolidGenerator.Cube(mm("20.0")),
                new PaperSolidGenerator.Cuboid(mm("30.0"), mm("20.0"), mm("10.0")),
                new PaperSolidGenerator.TriangularPrism(mm("30.0"), mm("40.0"), mm("50.0"), mm("20.0")),
                new PaperSolidGenerator.SquarePyramid(mm("20.0"), mm("30.0")));
    }

    private static void assertAllPointsContained(PaperNetGenerator.Net net, PaperSheetLayout.Placement placement) {
        for (var face : net.faces()) for (var point : face.points()) {
            assertPointContained(point.x(), point.y(), placement);
        }
        for (var tab : net.tabs()) for (var point : tab.points()) {
            assertPointContained(point.x(), point.y(), placement);
        }
    }

    private static void assertPointContained(double x, double y, PaperSheetLayout.Placement placement) {
        double rotatedX = placement.netRotationDegrees() == 90 ? -y : x;
        double rotatedY = placement.netRotationDegrees() == 90 ? x : y;
        double sheetX = rotatedX + placement.offsetXmm();
        double sheetY = rotatedY + placement.offsetYmm();
        assertTrue(sheetX >= placement.printableBounds().minX());
        assertTrue(sheetX <= placement.printableBounds().maxX());
        assertTrue(sheetY >= placement.printableBounds().minY());
        assertTrue(sheetY <= placement.printableBounds().maxY());
    }

    private static PaperSheetLayout.Sheet sheet(double width, double height, double top, double right,
                                                 double bottom, double left,
                                                 List<PaperSheetLayout.Orientation> orientations) {
        return new PaperSheetLayout.Sheet(BigDecimal.valueOf(width), BigDecimal.valueOf(height),
                BigDecimal.valueOf(top), BigDecimal.valueOf(right), BigDecimal.valueOf(bottom),
                BigDecimal.valueOf(left), orientations);
    }

    private static BigDecimal mm(String value) { return new BigDecimal(value); }
}
