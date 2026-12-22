package com.makerverse.paper;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaperPdfExportTest {
    private static final UUID PROJECT_ID = UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458");
    private static final PaperSheetLayout.Sheet A4 = new PaperSheetLayout.Sheet(mm("210"), mm("297"),
            mm("8"), mm("8"), mm("8"), mm("8"), List.of(PaperSheetLayout.Orientation.PORTRAIT));

    @Test
    void createsDeterministicPrintScaleVectorPdfForEachApprovedFamily() {
        List<PaperSolidGenerator.Model> models = List.of(
                new PaperSolidGenerator.Cube(mm("20.0")),
                new PaperSolidGenerator.Cuboid(mm("30.0"), mm("20.0"), mm("10.0")),
                new PaperSolidGenerator.TriangularPrism(mm("30.0"), mm("40.0"), mm("50.0"), mm("20.0")),
                new PaperSolidGenerator.SquarePyramid(mm("20.0"), mm("30.0")));

        for (var model : models) {
            var assessment = PaperDesignDerivation.assess(model, A4);
            var first = PaperPdfExport.generate(PROJECT_ID, 4, assessment, A4);
            var repeated = PaperPdfExport.generate(PROJECT_ID, 4, assessment, A4);
            String pdf = new String(first.bytes(), StandardCharsets.US_ASCII);

            assertEquals("makerverse-paper-" + PROJECT_ID + "-r4.pdf", first.filename());
            assertArrayEquals(first.bytes(), repeated.bytes());
            assertTrue(pdf.startsWith("%PDF-1.4\n"));
            assertTrue(pdf.endsWith("%%EOF\n"));
            assertTrue(pdf.contains("/MediaBox [0 0 " + points(mm("210")) + " " + points(mm("297")) + "]"));
            assertTrue(pdf.contains("[" + points(mm("2")) + " " + points(mm("1")) + "] 0 d"));
            int foldStyle = pdf.indexOf("0.09 0.42 0.36 RG\n");
            assertTrue(foldStyle > 0);
            assertEquals(assessment.design().markings().cutLines().size(),
                    occurrences(pdf.substring(0, foldStyle), " l S\n"));
            assertEquals(assessment.design().markings().foldLines().size(),
                    occurrences(pdf.substring(foldStyle), " l S\n"));
            var labels = PaperDesignDerivation.panelLabels(assessment.design().net());
            for (var label : labels) assertTrue(pdf.contains("% panel " + label.faceId() + "\n"));
            assertEquals(labels.stream().mapToInt(label -> label.pixels().size()).sum(), occurrences(pdf, " re f\n"));
            assertTrue(pdf.contains("xref\n0 5\n"));
            assertValidCrossReference(pdf);
        }
    }

    @Test
    void usesLandscapePhysicalPageAndRejectsBlockedOrMismatchedAssessment() {
        var landscape = new PaperSheetLayout.Sheet(mm("210"), mm("297"), mm("5"), mm("5"), mm("5"), mm("5"),
                List.of(PaperSheetLayout.Orientation.LANDSCAPE));
        var model = new PaperSolidGenerator.Cube(mm("20.0"));
        var assessment = PaperDesignDerivation.assess(model, landscape);
        String pdf = new String(PaperPdfExport.generate(PROJECT_ID, 1, assessment, landscape).bytes(),
                StandardCharsets.US_ASCII);
        assertTrue(pdf.contains("/MediaBox [0 0 " + points(mm("297")) + " " + points(mm("210")) + "]"));

        var nonfitSheet = new PaperSheetLayout.Sheet(mm("40"), mm("40"), mm("0"), mm("0"), mm("0"), mm("0"),
                List.of(PaperSheetLayout.Orientation.AS_SUPPLIED));
        var nonfit = PaperDesignDerivation.assess(model, nonfitSheet);
        assertThrows(PaperPdfExport.ExportBlockedException.class,
                () -> PaperPdfExport.generate(PROJECT_ID, 1, nonfit, nonfitSheet));
        assertThrows(IllegalArgumentException.class,
                () -> PaperPdfExport.generate(PROJECT_ID, 1, assessment, A4));
        assertThrows(IllegalArgumentException.class,
                () -> PaperPdfExport.generate(PROJECT_ID, 0, assessment, landscape));
    }

    @Test
    void preservesBottomOriginPlacementAndGlyphOrientationOnAsymmetricSheets() {
        var model = new PaperSolidGenerator.Cuboid(mm("50.0"), mm("10.0"), mm("10.0"));
        var sheets = List.of(
                new PaperSheetLayout.Sheet(mm("210"), mm("297"), mm("35"), mm("4"), mm("5"), mm("3"),
                        List.of(PaperSheetLayout.Orientation.AS_SUPPLIED)),
                new PaperSheetLayout.Sheet(mm("60"), mm("200"), mm("35"), mm("4"), mm("5"), mm("3"),
                        List.of(PaperSheetLayout.Orientation.AS_SUPPLIED)));
        for (var sheet : sheets) {
            var assessment = PaperDesignDerivation.assess(model, sheet);
            var placement = assessment.layout().placement();
            assertEquals(sheet == sheets.getFirst() ? 0 : 90, placement.netRotationDegrees());
            String pdf = new String(PaperPdfExport.generate(PROJECT_ID, 1, assessment, sheet).bytes(),
                    StandardCharsets.US_ASCII);
            var line = assessment.design().markings().cutLines().getFirst();
            var start = placed(line.start(), placement);
            var end = placed(line.end(), placement);
            String command = points(BigDecimal.valueOf(start.x())) + " " + points(BigDecimal.valueOf(start.y()))
                    + " m " + points(BigDecimal.valueOf(end.x())) + " " + points(BigDecimal.valueOf(end.y())) + " l S\n";
            assertTrue(pdf.contains(command), "PDF cut lines must use bottom-origin layout coordinates");

            var label = PaperDesignDerivation.panelLabels(assessment.design().net()).getFirst();
            var pixel = label.pixels().getFirst();
            double minY = label.pixels().stream().mapToDouble(PaperDesignDerivation.Pixel::y).min().orElseThrow();
            double maxY = label.pixels().stream().mapToDouble(p -> p.y() + p.size()).max().orElseThrow();
            double y = minY + maxY - pixel.y() - pixel.size();
            var a = placed(new PaperNetGenerator.Point(pixel.x(), y), placement);
            var b = placed(new PaperNetGenerator.Point(pixel.x() + pixel.size(), y + pixel.size()), placement);
            String rectangle = points(BigDecimal.valueOf(Math.min(a.x(), b.x()))) + " "
                    + points(BigDecimal.valueOf(Math.min(a.y(), b.y()))) + " "
                    + points(BigDecimal.valueOf(pixel.size())) + " " + points(BigDecimal.valueOf(pixel.size())) + " re f\n";
            assertTrue(pdf.contains(rectangle), "PDF glyph placement must match the shared SVG convention");
        }
    }

    private static PaperNetGenerator.Point placed(PaperNetGenerator.Point point, PaperSheetLayout.Placement placement) {
        return placement.netRotationDegrees() == 90
                ? new PaperNetGenerator.Point(-point.y() + placement.offsetXmm(), point.x() + placement.offsetYmm())
                : new PaperNetGenerator.Point(point.x() + placement.offsetXmm(), point.y() + placement.offsetYmm());
    }

    private static int occurrences(String text, String token) {
        int count = 0, offset = 0;
        while ((offset = text.indexOf(token, offset)) >= 0) { count++; offset += token.length(); }
        return count;
    }

    private static void assertValidCrossReference(String pdf) {
        int marker = pdf.lastIndexOf("startxref\n");
        int xref = Integer.parseInt(pdf.substring(marker + 10, pdf.indexOf('\n', marker + 10)).trim());
        assertTrue(pdf.startsWith("xref\n0 5\n", xref));
        String[] lines = pdf.substring(xref).split("\n");
        for (int object = 1; object <= 4; object++) {
            int offset = Integer.parseInt(lines[2 + object].substring(0, 10));
            assertTrue(pdf.startsWith(object + " 0 obj\n", offset));
        }
    }

    private static BigDecimal mm(String value) { return new BigDecimal(value); }
    private static String points(BigDecimal millimetres) {
        return millimetres.multiply(new BigDecimal("72")
                .divide(new BigDecimal("25.4"), MathContext.DECIMAL128), MathContext.DECIMAL128)
                .stripTrailingZeros().toPlainString();
    }
}
