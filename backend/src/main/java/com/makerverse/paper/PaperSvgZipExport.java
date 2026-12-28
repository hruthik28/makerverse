package com.makerverse.paper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Pure, single-sheet Paper SVG archive generation. It has no project persistence or HTTP behavior. */
public final class PaperSvgZipExport {
    private static final long ZIP_EPOCH_MILLIS = 315_532_800_000L; // 1980-01-01 UTC

    private PaperSvgZipExport() { }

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
            super("Paper SVG export requires a valid fitting layout");
            this.findings = List.copyOf(findings);
        }

        public List<PaperSheetLayout.Finding> findings() { return findings; }
    }

    /**
     * Generates the contract-defined one-download SVG ZIP for the existing single-sheet layout projection.
     * The immutable revision identity is metadata only; callers must enforce ownership/current-head policy.
     */
    public static Export generate(UUID projectId, int revisionVersion,
                                  PaperDesignDerivation.Assessment assessment,
                                  PaperSheetLayout.Sheet sheet) {
        return generate(projectId, revisionVersion, assessment, sheet, 1);
    }

    /** Export one validated net per sheet, matching the material estimate. */
    public static Export generate(UUID projectId, int revisionVersion,
                                  PaperDesignDerivation.Assessment assessment,
                                  PaperSheetLayout.Sheet sheet, int copies) {
        if (copies < 1 || copies > 100) throw new IllegalArgumentException("Copies must be 1–100");
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(assessment, "assessment");
        Objects.requireNonNull(sheet, "sheet");
        if (revisionVersion < 1) throw new IllegalArgumentException("revisionVersion must be positive");

        PaperDesignDerivation.Result expected = PaperDesignDerivation.derive(assessment.design().model());
        if (!expected.equals(assessment.design())) {
            throw new IllegalArgumentException("Assessment design projections do not match their source model");
        }
        PaperSheetLayout.Assessment layout = PaperSheetLayout.assess(expected.net(), sheet);
        if (layout.status() != PaperSheetLayout.Status.FITS) {
            throw new ExportBlockedException(layout.findings());
        }
        if (!layout.equals(assessment.layout())) {
            throw new IllegalArgumentException("Assessment layout does not match the selected sheet");
        }

        int rotation = layout.placement().netRotationDegrees();
        BigDecimal sheetWidth = layout.placement().sheetOrientation() == PaperSheetLayout.Orientation.LANDSCAPE
                ? sheet.heightMm() : sheet.widthMm();
        BigDecimal sheetHeight = layout.placement().sheetOrientation() == PaperSheetLayout.Orientation.LANDSCAPE
                ? sheet.widthMm() : sheet.heightMm();
        String project = projectId.toString().toLowerCase(Locale.ROOT);
        String filename = "makerverse-paper-" + project + "-r" + revisionVersion + ".zip";
        String svg = renderSvg(expected.markings(), PaperDesignDerivation.panelLabels(expected.net()),
                layout.placement(), sheetWidth, sheetHeight);
        List<String> filenames = java.util.stream.IntStream.rangeClosed(1, copies)
                .mapToObj(i -> "makerverse-paper-" + project + "-r" + revisionVersion + "-sheet-"
                        + String.format(Locale.ROOT, "%03d", i) + ".svg").toList();
        String manifest = manifest(project, revisionVersion, filenames, sheetWidth, sheetHeight);
        return new Export(filename, archive(filenames, svg, manifest));
    }

    private static String renderSvg(PaperNetMarkings.Markings markings, List<PaperDesignDerivation.PanelLabel> labels,
                                    PaperSheetLayout.Placement placement,
                                    BigDecimal width, BigDecimal height) {
        String w = decimal(width), h = decimal(height);
        StringBuilder svg = new StringBuilder(2048)
                .append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(w)
                .append("mm\" height=\"").append(h).append("mm\" viewBox=\"0 0 ")
                .append(w).append(' ').append(h).append("\">\n")
                .append("<g id=\"cut-lines\" fill=\"none\" stroke=\"#111111\" stroke-width=\"0.25\">\n");
        for (PaperNetMarkings.Line line : markings.cutLines()) appendLine(svg, line, placement, height);
        svg.append("</g>\n<g id=\"fold-lines\" fill=\"none\" stroke=\"#176b5d\" stroke-width=\"0.25\" stroke-dasharray=\"2 1\">\n");
        for (PaperNetMarkings.Line line : markings.foldLines()) appendLine(svg, line, placement, height);
        svg.append("</g>\n<g id=\"panel-labels\" fill=\"#111111\">\n");
        for (var label : labels) {
            svg.append("<g data-panel=\"").append(xml(label.faceId())).append("\">\n");
            double minY = label.pixels().stream().mapToDouble(PaperDesignDerivation.Pixel::y).min().orElseThrow();
            double maxY = label.pixels().stream().mapToDouble(p -> p.y() + p.size()).max().orElseThrow();
            for (var pixel : label.pixels()) {
                // SVG has a downward Y axis. Reflect the glyph locally before applying the net transform.
                double y = minY + maxY - pixel.y() - pixel.size();
                var a = transform(new PaperNetGenerator.Point(pixel.x(), y), placement);
                var b = transform(new PaperNetGenerator.Point(pixel.x() + pixel.size(), y + pixel.size()), placement);
                svg.append("<rect x=\"").append(decimal(Math.min(a.x(), b.x())))
                        .append("\" y=\"").append(decimal(height.doubleValue() - Math.max(a.y(), b.y())))
                        .append("\" width=\"").append(decimal(pixel.size())).append("\" height=\"")
                        .append(decimal(pixel.size())).append("\"/>\n");
            }
            svg.append("</g>\n");
        }
        return svg.append("</g>\n</svg>\n").toString();
    }

    private static void appendLine(StringBuilder svg, PaperNetMarkings.Line line,
                                   PaperSheetLayout.Placement placement, BigDecimal sheetHeight) {
        PaperNetGenerator.Point start = transform(line.start(), placement);
        PaperNetGenerator.Point end = transform(line.end(), placement);
        svg.append("<line data-mark=\"").append(xml(line.id())).append("\" x1=\"")
                .append(decimal(start.x())).append("\" y1=\"").append(decimal(sheetHeight.doubleValue() - start.y()))
                .append("\" x2=\"").append(decimal(end.x())).append("\" y2=\"")
                .append(decimal(sheetHeight.doubleValue() - end.y())).append("\"/>\n");
    }

    private static PaperNetGenerator.Point transform(PaperNetGenerator.Point point,
                                                      PaperSheetLayout.Placement placement) {
        double x = placement.netRotationDegrees() == 90 ? -point.y() : point.x();
        double y = placement.netRotationDegrees() == 90 ? point.x() : point.y();
        return new PaperNetGenerator.Point(x + placement.offsetXmm(), y + placement.offsetYmm());
    }

    private static String manifest(String projectId, int revisionVersion, List<String> filenames,
                                   BigDecimal width, BigDecimal height) {
        String sheets = java.util.stream.IntStream.range(0, filenames.size()).mapToObj(i ->
                "{\"index\":" + (i + 1) + ",\"filename\":\"" + filenames.get(i)
                        + "\",\"width\":\"" + decimal(width) + "\",\"height\":\"" + decimal(height)
                        + "\",\"unit\":\"mm\"}").collect(java.util.stream.Collectors.joining(","));
        return "{\"formatVersion\":1,\"studio\":\"PAPER\",\"projectId\":\"" + projectId
                + "\",\"revisionVersion\":" + revisionVersion + ",\"unit\":\"mm\",\"sheets\":[" + sheets + "]}";
    }

    private static byte[] archive(List<String> filenames, String svg, String manifest) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
                zip.setLevel(Deflater.BEST_COMPRESSION);
                byte[] sheet = svg.getBytes(StandardCharsets.UTF_8);
                for (String filename : filenames) put(zip, filename, sheet);
                put(zip, "manifest.json", manifest.getBytes(StandardCharsets.UTF_8));
            }
            return bytes.toByteArray();
        } catch (IOException impossibleForMemoryStream) {
            throw new IllegalStateException("In-memory Paper SVG archive generation failed", impossibleForMemoryStream);
        }
    }

    private static void put(ZipOutputStream zip, String name, byte[] value) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(ZIP_EPOCH_MILLIS);
        zip.putNextEntry(entry);
        zip.write(value);
        zip.closeEntry();
    }

    private static String decimal(BigDecimal value) { return value.stripTrailingZeros().toPlainString(); }
    private static String decimal(double value) { return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString(); }
    private static String xml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
