package com.makerverse.paper;

import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Pure, single-sheet print-scale vector PDF generation. No persistence or HTTP behavior. */
public final class PaperPdfExport {
    private static final MathContext PDF_MATH = MathContext.DECIMAL128;
    private static final BigDecimal POINTS_PER_MM = new BigDecimal("72").divide(new BigDecimal("25.4"), PDF_MATH);

    private PaperPdfExport() { }

    public record Export(String filename, byte[] bytes) {
        public Export {
            if (filename == null || filename.isBlank() || bytes == null || bytes.length == 0) {
                throw new IllegalArgumentException("Export requires a filename and non-empty bytes");
            }
            bytes = bytes.clone();
        }
        @Override public byte[] bytes() { return bytes.clone(); }
    }

    public static final class ExportBlockedException extends IllegalStateException {
        private final List<PaperSheetLayout.Finding> findings;
        private ExportBlockedException(List<PaperSheetLayout.Finding> findings) {
            super("Paper PDF export requires a valid fitting layout");
            this.findings = List.copyOf(findings);
        }
        public List<PaperSheetLayout.Finding> findings() { return findings; }
    }

    /** Generates the current pure-domain sheet projection; callers enforce ownership and saved-head policy. */
    public static Export generate(UUID projectId, int revisionVersion,
                                  PaperDesignDerivation.Assessment assessment,
                                  PaperSheetLayout.Sheet sheet) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(assessment, "assessment");
        Objects.requireNonNull(sheet, "sheet");
        if (revisionVersion < 1) throw new IllegalArgumentException("revisionVersion must be positive");

        PaperDesignDerivation.Result design = PaperDesignDerivation.derive(assessment.design().model());
        if (!design.equals(assessment.design())) {
            throw new IllegalArgumentException("Assessment design projections do not match their source model");
        }
        PaperSheetLayout.Assessment layout = PaperSheetLayout.assess(design.net(), sheet);
        if (layout.status() != PaperSheetLayout.Status.FITS) throw new ExportBlockedException(layout.findings());
        if (!layout.equals(assessment.layout())) {
            throw new IllegalArgumentException("Assessment layout does not match the selected sheet");
        }

        boolean landscape = layout.placement().sheetOrientation() == PaperSheetLayout.Orientation.LANDSCAPE;
        BigDecimal widthMm = landscape ? sheet.heightMm() : sheet.widthMm();
        BigDecimal heightMm = landscape ? sheet.widthMm() : sheet.heightMm();
        String project = projectId.toString().toLowerCase(Locale.ROOT);
        String filename = "makerverse-paper-" + project + "-r" + revisionVersion + ".pdf";
        String content = content(design.markings(), PaperDesignDerivation.panelLabels(design.net()), layout.placement(), heightMm);
        return new Export(filename, pdf(widthMm, heightMm, content));
    }

    private static String content(PaperNetMarkings.Markings markings, List<PaperDesignDerivation.PanelLabel> labels,
                                  PaperSheetLayout.Placement placement,
                                  BigDecimal sheetHeightMm) {
        StringBuilder result = new StringBuilder(4096)
                .append("q\n0 G\n").append(decimal(mmToPoints(new BigDecimal("0.25")))).append(" w\n");
        for (PaperNetMarkings.Line line : markings.cutLines()) appendLine(result, line, placement, sheetHeightMm);
        result.append("0.09 0.42 0.36 RG\n[")
                .append(decimal(mmToPoints(new BigDecimal("2")))).append(' ')
                .append(decimal(mmToPoints(BigDecimal.ONE))).append("] 0 d\n");
        for (PaperNetMarkings.Line line : markings.foldLines()) appendLine(result, line, placement, sheetHeightMm);
        result.append("0 g\n");
        for (var label : labels) {
            result.append("% panel ").append(label.faceId()).append('\n');
            double minY = label.pixels().stream().mapToDouble(PaperDesignDerivation.Pixel::y).min().orElseThrow();
            double maxY = label.pixels().stream().mapToDouble(p -> p.y() + p.size()).max().orElseThrow();
            for (var pixel : label.pixels()) {
                double glyphY = minY + maxY - pixel.y() - pixel.size();
                var a = transform(new PaperNetGenerator.Point(pixel.x(), glyphY), placement);
                var b = transform(new PaperNetGenerator.Point(pixel.x() + pixel.size(), glyphY + pixel.size()), placement);
                BigDecimal x = mmToPoints(BigDecimal.valueOf(Math.min(a.x(), b.x())));
                BigDecimal y = mmToPoints(BigDecimal.valueOf(Math.min(a.y(), b.y())));
                BigDecimal size = mmToPoints(BigDecimal.valueOf(pixel.size()));
                result.append(decimal(x)).append(' ').append(decimal(y)).append(' ')
                        .append(decimal(size)).append(' ').append(decimal(size)).append(" re f\n");
            }
        }
        return result.append("Q\n").toString();
    }

    private static void appendLine(StringBuilder output, PaperNetMarkings.Line line,
                                   PaperSheetLayout.Placement placement, BigDecimal sheetHeightMm) {
        PaperNetGenerator.Point start = transform(line.start(), placement);
        PaperNetGenerator.Point end = transform(line.end(), placement);
        BigDecimal startX = mmToPoints(BigDecimal.valueOf(start.x()));
        BigDecimal startY = mmToPoints(BigDecimal.valueOf(start.y()));
        BigDecimal endX = mmToPoints(BigDecimal.valueOf(end.x()));
        BigDecimal endY = mmToPoints(BigDecimal.valueOf(end.y()));
        output.append(decimal(startX)).append(' ').append(decimal(startY)).append(" m ")
                .append(decimal(endX)).append(' ').append(decimal(endY)).append(" l S\n");
    }

    private static PaperNetGenerator.Point transform(PaperNetGenerator.Point point,
                                                      PaperSheetLayout.Placement placement) {
        double x = placement.netRotationDegrees() == 90 ? -point.y() : point.x();
        double y = placement.netRotationDegrees() == 90 ? point.x() : point.y();
        return new PaperNetGenerator.Point(x + placement.offsetXmm(), y + placement.offsetYmm());
    }

    static byte[] pdf(BigDecimal widthMm, BigDecimal heightMm, String stream) {
        String width = decimal(mmToPoints(widthMm));
        String height = decimal(mmToPoints(heightMm));
        byte[] streamBytes = stream.getBytes(StandardCharsets.US_ASCII);
        String[] objects = {
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + width + " " + height + "] /Contents 4 0 R >>",
                "<< /Length " + streamBytes.length + " >>\nstream\n" + stream + "endstream"
        };
        StringBuilder output = new StringBuilder(8192).append("%PDF-1.4\n%MAKERVERSE\n");
        int[] offsets = new int[objects.length + 1];
        for (int i = 0; i < objects.length; i++) {
            offsets[i + 1] = output.toString().getBytes(StandardCharsets.US_ASCII).length;
            output.append(i + 1).append(" 0 obj\n").append(objects[i]).append("\nendobj\n");
        }
        int xrefOffset = output.toString().getBytes(StandardCharsets.US_ASCII).length;
        output.append("xref\n0 5\n0000000000 65535 f \n");
        for (int i = 1; i < offsets.length; i++) {
            output.append(String.format(Locale.ROOT, "%010d 00000 n \n", offsets[i]));
        }
        output.append("trailer\n<< /Size 5 /Root 1 0 R >>\nstartxref\n")
                .append(xrefOffset).append("\n%%EOF\n");
        return output.toString().getBytes(StandardCharsets.US_ASCII);
    }

    private static BigDecimal mmToPoints(BigDecimal value) { return value.multiply(POINTS_PER_MM, PDF_MATH); }
    private static String decimal(BigDecimal value) { return value.stripTrailingZeros().toPlainString(); }
}
