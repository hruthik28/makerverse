package com.makerverse.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaperDesignDerivationTest {
    @Test
    void derivesEveryProjectionFromTheSameInputForAllApprovedFamilies() {
        List<PaperSolidGenerator.Model> models = List.of(
                new PaperSolidGenerator.Cube(mm("20.0")),
                new PaperSolidGenerator.Cuboid(mm("30.0"), mm("20.0"), mm("10.0")),
                new PaperSolidGenerator.TriangularPrism(mm("30.0"), mm("40.0"), mm("50.0"), mm("20.0")),
                new PaperSolidGenerator.SquarePyramid(mm("20.0"), mm("30.0")));

        for (var model : models) {
            var result = PaperDesignDerivation.derive(model);
            assertEquals(model, result.model());
            assertEquals(PaperSolidGenerator.generate(model), result.solid());
            assertEquals(PaperNetGenerator.generate(model), result.net());
            assertEquals(result.net().folds().size(), result.instructions().size());
            assertEquals(result.net().folds().size(), result.markings().foldLines().size());
            assertTrue(result.measurements().cutAreaMm2() > 0d);
            assertEquals(result, PaperDesignDerivation.derive(model));
        }
    }

    @Test
    void rejectsNullAndGeometricallyInvalidModelsWithoutPartialResult() {
        assertThrows(NullPointerException.class, () -> PaperDesignDerivation.derive(null));
        assertThrows(IllegalArgumentException.class, () -> PaperDesignDerivation.derive(
                new PaperSolidGenerator.TriangularPrism(mm("10.0"), mm("10.0"), mm("20.0"), mm("15.0"))));
    }

    @Test
    void assessesOneDerivedDesignAgainstSheetAndPreservesValidNonfitDesign() {
        var model = new PaperSolidGenerator.Cube(mm("20.0"));
        var sheet = new PaperSheetLayout.Sheet(mm("210"), mm("297"), mm("10"), mm("10"), mm("10"),
                mm("10"), List.of(PaperSheetLayout.Orientation.PORTRAIT));

        var assessed = PaperDesignDerivation.assess(model, sheet);

        assertEquals(PaperDesignDerivation.derive(model), assessed.design());
        assertEquals(PaperSheetLayout.Status.FITS, assessed.layout().status());
        assertEquals(assessed, PaperDesignDerivation.assess(model, sheet));

        var restrictive = new PaperSheetLayout.Sheet(mm("40"), mm("40"), mm("0"), mm("0"), mm("0"),
                mm("0"), List.of(PaperSheetLayout.Orientation.AS_SUPPLIED));
        var nonfit = PaperDesignDerivation.assess(model, restrictive);
        assertEquals(PaperDesignDerivation.derive(model), nonfit.design());
        assertEquals(PaperSheetLayout.Status.DOES_NOT_FIT, nonfit.layout().status());
        assertEquals("LAYOUT_DOES_NOT_FIT", nonfit.layout().findings().getFirst().code());
    }

    @Test
    void assessmentRetainsZeroPrintableAreaAsInvalidLayoutFinding() {
        var model = new PaperSolidGenerator.Cube(mm("20.0"));
        var zeroArea = new PaperSheetLayout.Sheet(mm("20"), mm("20"), mm("10"), mm("10"), mm("10"),
                mm("10"), List.of(PaperSheetLayout.Orientation.AS_SUPPLIED));

        var assessed = PaperDesignDerivation.assess(model, zeroArea);

        assertEquals(PaperDesignDerivation.derive(model), assessed.design());
        assertEquals(PaperSheetLayout.Status.INVALID, assessed.layout().status());
        assertEquals("ZERO_PRINTABLE_AREA", assessed.layout().findings().getFirst().code());
    }

    @Test
    void labelsUseUniqueFaceIdsAndStayInsideEverySupportedPanel() {
        var models = List.of(new PaperSolidGenerator.Cube(mm("20")),
                new PaperSolidGenerator.Cuboid(mm("30"), mm("20"), mm("10")),
                new PaperSolidGenerator.TriangularPrism(mm("30"), mm("40"), mm("50"), mm("20")),
                new PaperSolidGenerator.SquarePyramid(mm("20"), mm("30")));
        for (var model : models) {
            var net = PaperNetGenerator.generate(model);
            var labels = PaperDesignDerivation.panelLabels(net);
            assertEquals(labels, PaperDesignDerivation.panelLabels(net));
            assertEquals(net.faces().stream().map(PaperNetGenerator.Face::id).toList(),
                    labels.stream().map(PaperDesignDerivation.PanelLabel::faceId).toList());
            for (var label : labels) {
                var face = net.faces().stream().filter(f -> f.id().equals(label.faceId())).findFirst().orElseThrow();
                assertTrue(!label.pixels().isEmpty());
                for (var pixel : label.pixels()) {
                    for (double x : new double[]{pixel.x(), pixel.x() + pixel.size()})
                        for (double y : new double[]{pixel.y(), pixel.y() + pixel.size()}) {
                            double sign = 0;
                            for (int i = 0; i < face.points().size(); i++) {
                                var a = face.points().get(i); var b = face.points().get((i + 1) % face.points().size());
                                double cross = (b.x() - a.x()) * (y - a.y()) - (b.y() - a.y()) * (x - a.x());
                                assertTrue(cross != 0);
                                if (sign == 0) sign = Math.signum(cross);
                                assertEquals(sign, Math.signum(cross));
                            }
                        }
                }
            }
        }
    }

    @Test
    void estimatesUseFullSheetsAndKeepUnknownGsmUnknown() {
        var sheet = new PaperSheetLayout.Sheet(mm("210"), mm("297"), mm("10"), mm("10"), mm("10"),
                mm("10"), List.of(PaperSheetLayout.Orientation.PORTRAIT));
        var model = new PaperSolidGenerator.Cube(mm("20"));
        var result = PaperDesignDerivation.estimate(model, sheet, 3, mm("80"));
        assertEquals(3, result.sheets());
        assertEquals(mm("187110"), result.totalAreaMm2());
        assertEquals(0, result.estimatedMassGrams().compareTo(mm("14.9688")));
        assertEquals(0, result.unusedAreaMm2().add(result.occupiedAreaMm2().multiply(mm("3")))
                .compareTo(result.totalAreaMm2()));
        assertTrue(!result.warnings().isEmpty());
        assertEquals(null, PaperDesignDerivation.estimate(model, sheet, 1, null).estimatedMassGrams());
        assertThrows(IllegalArgumentException.class, () -> PaperDesignDerivation.estimate(model, sheet, 0, mm("80")));
        assertThrows(IllegalArgumentException.class, () -> PaperDesignDerivation.estimate(model, sheet, 1, mm("501")));
        var tiny = new PaperSheetLayout.Sheet(mm("10"), mm("10"), mm("0"), mm("0"), mm("0"), mm("0"),
                List.of(PaperSheetLayout.Orientation.AS_SUPPLIED));
        assertThrows(IllegalArgumentException.class, () -> PaperDesignDerivation.estimate(model, tiny, 1, null));
    }

    @Test
    void smallPanelsKeepLabelsInsideAndWarnWithoutBlockingFit() {
        var model = new PaperSolidGenerator.Cube(mm("1.0"));
        var sheet = new PaperSheetLayout.Sheet(mm("210"), mm("297"), mm("0"), mm("0"), mm("0"), mm("0"),
                List.of(PaperSheetLayout.Orientation.AS_SUPPLIED));
        var labels = PaperDesignDerivation.panelLabels(PaperNetGenerator.generate(model));
        assertEquals(6, labels.size());
        assertTrue(labels.stream().allMatch(label -> !label.pixels().isEmpty()));
        assertTrue(PaperDesignDerivation.estimate(model, sheet, 1, null).warnings().stream()
                .anyMatch(warning -> warning.contains("difficult to read")));
        assertEquals(PaperSheetLayout.Status.FITS, PaperDesignDerivation.assess(model, sheet).layout().status());
    }

    private static BigDecimal mm(String value) { return new BigDecimal(value); }
}
