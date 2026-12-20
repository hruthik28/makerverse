package com.makerverse.paper;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Synthetic local observations, not a production capacity or physical validation test. */
class PaperLocalWorkloadTest {
    private static final UUID PROJECT = UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458");
    private static final PaperSheetLayout.Sheet SHEET = new PaperSheetLayout.Sheet(
            mm("210"), mm("297"), mm("5"), mm("5"), mm("5"), mm("5"),
            List.of(PaperSheetLayout.Orientation.PORTRAIT, PaperSheetLayout.Orientation.LANDSCAPE));

    @Test
    void repeatedDigitalDerivationAndExportsRemainDeterministic() {
        List<PaperSolidGenerator.Model> models = List.of(
                new PaperSolidGenerator.Cube(mm("20")),
                new PaperSolidGenerator.Cuboid(mm("30"), mm("20"), mm("10")),
                new PaperSolidGenerator.TriangularPrism(mm("30"), mm("40"), mm("50"), mm("20")),
                new PaperSolidGenerator.SquarePyramid(mm("20"), mm("30")));
        for (var model : models) {
            byte[] expectedPdf = null, expectedZip = null;
            long started = System.nanoTime();
            for (int run = 0; run < 3; run++) {
                var assessment = PaperDesignDerivation.assess(model, SHEET);
                assertEquals(PaperSheetLayout.Status.FITS, assessment.layout().status());
                var pdf = PaperPdfExport.generate(PROJECT, 1, assessment, SHEET).bytes();
                var zip = PaperSvgZipExport.generate(PROJECT, 1, assessment, SHEET).bytes();
                assertTrue(pdf.length > 0 && zip.length > 0);
                if (run == 0) { expectedPdf = pdf; expectedZip = zip; }
                else { assertArrayEquals(expectedPdf, pdf); assertArrayEquals(expectedZip, zip); }
            }
            System.out.printf(java.util.Locale.ROOT,
                    "Local Paper workload: family=%s runs=3 pdfBytes=%d zipBytes=%d elapsedMs=%.3f%n",
                    model.getClass().getSimpleName(), expectedPdf.length, expectedZip.length,
                    (System.nanoTime() - started) / 1_000_000.0);
        }
    }

    @Test
    void maximumDimensionsRemainValidButDoNotFitOrdinarySheet() {
        var maximum = new PaperSolidGenerator.Cuboid(mm("10000.0"), mm("10000.0"), mm("10000.0"));
        var assessment = PaperDesignDerivation.assess(maximum, SHEET);
        assertEquals(PaperSheetLayout.Status.DOES_NOT_FIT, assessment.layout().status());
        org.junit.jupiter.api.Assertions.assertThrows(PaperPdfExport.ExportBlockedException.class,
                () -> PaperPdfExport.generate(PROJECT, 1, assessment, SHEET));
    }

    private static BigDecimal mm(String value) { return new BigDecimal(value); }
}
