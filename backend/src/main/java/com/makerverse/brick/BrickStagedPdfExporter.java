package com.makerverse.brick;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Deterministic PDF 1.4 digital sequence report with a schematic top-down grid view. */
public final class BrickStagedPdfExporter {
    private static final int LINES_PER_PAGE = 42;
    private final BrickDesignAnalyzer analyzer = new BrickDesignAnalyzer();
    private final BrickInstructionGenerator instructionGenerator = new BrickInstructionGenerator(analyzer);

    public byte[] export(BrickDesign design, BrickCatalogueRelease catalogue) {
        BrickAssessment assessment = analyzer.assess(design, catalogue);
        return export(design, catalogue, assessment, instructionGenerator.generate(design, catalogue, assessment));
    }

    byte[] export(BrickDesign design, BrickCatalogueRelease catalogue, BrickAssessment assessment,
                  BrickInstructionSequence instructions) {
        return export(design, catalogue, assessment, instructions, null);
    }

    /** PDF for one already verified saved revision, with stable identity on its first page. */
    public byte[] exportSavedRevision(BrickDesign design, BrickCatalogueRelease catalogue,
                                      BrickSavedExportMetadata metadata, int maximumBytes) {
        if (maximumBytes < 1) throw new IllegalArgumentException("maximumBytes must be positive");
        BrickAssessment assessment = analyzer.assess(design, catalogue);
        BrickInstructionSequence instructions = instructionGenerator.generate(design, catalogue, assessment);
        byte[] pdf = export(design, catalogue, assessment, instructions, metadata);
        if (pdf.length > maximumBytes) throw new BrickExportLimitException();
        return pdf;
    }

    private byte[] export(BrickDesign design, BrickCatalogueRelease catalogue, BrickAssessment assessment,
                          BrickInstructionSequence instructions, BrickSavedExportMetadata metadata) {
        if (assessment.status() != BrickValidationStatus.READY) {
            throw new BrickInputException("BLOCKED_DESIGN", "/placements");
        }
        List<PdfPage> pages = new ArrayList<>();
        if (metadata != null) {
            pages.add(new PdfPage(List.of("MAKERVERSE BRICK SAVED REVISION EXPORT v1",
                    "Project ID: " + metadata.projectId(),
                    "Revision ID: " + metadata.revisionId(),
                    "Revision version: " + metadata.revisionVersion(),
                    "Catalogue release ID: " + metadata.catalogueReleaseId(),
                    "Catalogue version: " + metadata.catalogueVersion(),
                    "Catalogue digest: " + metadata.catalogueDigest(),
                    "Synthetic digital output; not physically validated."), List.of()));
        }
        for (BrickStage stage : assessment.stages()) {
            checkInterrupted();
            List<String> lines = new ArrayList<>();
            lines.add("Stage " + stage.number() + " - digital placement sequence only");
            lines.add("Top-down XY grid schematic; not a physical assembly drawing");
            for (BrickInstructionStep step : instructions.steps()) {
                checkInterrupted();
                if (step.stage() == stage.number()) {
                    lines.add("#" + step.sequence() + " " + step.placementId() + " - " + step.partCode() + " ("
                            + step.color() + ") at " + step.x() + "," + step.y() + "," + step.z()
                            + " rotation " + step.rotationDegrees() + " degrees");
                }
            }
            List<BrickPlacement> stagePlacements = design.placements().stream()
                    .filter(p -> stage.placementIds().contains(p.placementId()))
                    .sorted(Comparator.comparing(BrickPlacement::placementId)).toList();
            List<String> diagram = topDownDiagram(stagePlacements, assessment);
            int firstPageLines = diagram.isEmpty() ? LINES_PER_PAGE : 21;
            pages.add(new PdfPage(List.copyOf(lines.subList(0, Math.min(firstPageLines, lines.size()))), diagram));
            for (int offset = firstPageLines; offset < lines.size(); offset += LINES_PER_PAGE) {
                checkInterrupted();
                List<String> continued = new ArrayList<>();
                continued.add("Stage " + stage.number() + " - continued");
                continued.addAll(lines.subList(offset, Math.min(offset + LINES_PER_PAGE - 1, lines.size())));
                pages.add(new PdfPage(List.copyOf(continued), List.of()));
            }
        }
        List<String> parts = new ArrayList<>();
        parts.add("Parts list - synthetic catalogue quantities");
        for (var entry : assessment.billOfMaterials().entrySet()) {
            BrickInventoryRequirement inventory = assessment.inventory().get(entry.getKey());
            String available = inventory.availableQuantity() == null ? "unknown" : inventory.availableQuantity().toString();
            String missing = inventory.availableQuantity() == null ? "unknown"
                    : Integer.toString(Math.max(0, inventory.requiredQuantity() - inventory.availableQuantity()));
            parts.add(entry.getKey().partCode() + " (" + entry.getKey().color() + "): required " + entry.getValue()
                    + ", available " + available + ", missing " + missing);
        }
        addPaginated(pages, parts);
        return buildPdf(pages);
    }

    private static void addPaginated(List<PdfPage> pages, List<String> lines) {
        for (int offset = 0; offset < lines.size(); offset += LINES_PER_PAGE) {
            pages.add(new PdfPage(List.copyOf(lines.subList(offset, Math.min(offset + LINES_PER_PAGE, lines.size()))), List.of()));
        }
    }

    /** Schematic of the synthetic integer XY grid for a single derived Z stage; not a physical assembly drawing. */
    private static List<String> topDownDiagram(List<BrickPlacement> placements, BrickAssessment assessment) {
        if (placements.isEmpty()) return List.of();
        long minX = placements.stream().mapToLong(p -> assessment.bounds().get(p.placementId()).minX()).min().orElseThrow();
        long maxX = placements.stream().mapToLong(p -> assessment.bounds().get(p.placementId()).maxX()).max().orElseThrow();
        long minY = placements.stream().mapToLong(p -> assessment.bounds().get(p.placementId()).minY()).min().orElseThrow();
        long maxY = placements.stream().mapToLong(p -> assessment.bounds().get(p.placementId()).maxY()).max().orElseThrow();
        double scale = Math.min(480.0 / (double) (maxX - minX), 210.0 / (double) (maxY - minY));
        double offsetX = 66.0 + (480.0 - (maxX - minX) * scale) / 2.0;
        double offsetY = 450.0 + (210.0 - (maxY - minY) * scale) / 2.0;
        List<String> commands = new ArrayList<>();
        commands.add("0.25 w 0.22 0.38 0.28 RG 0.88 0.92 0.87 rg");
        for (BrickPlacement placement : placements) {
            BrickBounds b = assessment.bounds().get(placement.placementId());
            double x = offsetX + (b.minX() - minX) * scale;
            double y = offsetY + (maxY - b.maxY()) * scale;
            double width = (b.maxX() - b.minX()) * scale;
            double height = (b.maxY() - b.minY()) * scale;
            commands.add(fmt(x) + " " + fmt(y) + " " + fmt(width) + " " + fmt(height) + " re B");
            commands.add("BT /F1 7 Tf " + fmt(x + 2) + " " + fmt(y + height / 2) + " Td ("
                    + pdfText(placement.partCode()) + ") Tj ET");
        }
        commands.add("0 0 0 rg 0 0 0 RG");
        return List.copyOf(commands);
    }

    private static String fmt(double value) { return String.format(Locale.ROOT, "%.3f", value); }

    private static byte[] buildPdf(List<PdfPage> pages) {
        int count = pages.size();
        int pagesId = 2;
        int fontId = 3;
        int firstPageId = 4;
        int objectCount = 3 + count * 2;
        List<byte[]> objects = new ArrayList<>(objectCount + 1);
        objects.add(new byte[0]);
        objects.add(ascii("<< /Type /Catalog /Pages " + pagesId + " 0 R >>"));
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < count; i++) kids.append(firstPageId + i * 2).append(" 0 R ");
        objects.add(ascii("<< /Type /Pages /Kids [" + kids + "] /Count " + count + " >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"));
        for (int i = 0; i < count; i++) {
            checkInterrupted();
            int pageId = firstPageId + i * 2;
            int streamId = pageId + 1;
            objects.add(ascii("<< /Type /Page /Parent " + pagesId + " 0 R /MediaBox [0 0 612 792] "
                    + "/Resources << /Font << /F1 " + fontId + " 0 R >> >> /Contents " + streamId + " 0 R >>"));
            byte[] stream = content(pages.get(i), i + 1, count);
            ByteArrayOutputStream object = new ByteArrayOutputStream();
            write(object, ascii("<< /Length " + stream.length + " >>\nstream\n"));
            write(object, stream);
            write(object, ascii("\nendstream"));
            objects.add(object.toByteArray());
        }

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        write(pdf, ascii("%PDF-1.4\n%MAKERVERSE\n"));
        long[] offsets = new long[objectCount + 1];
        for (int i = 1; i <= objectCount; i++) {
            checkInterrupted();
            offsets[i] = pdf.size();
            write(pdf, ascii(i + " 0 obj\n"));
            write(pdf, objects.get(i));
            write(pdf, ascii("\nendobj\n"));
        }
        long xref = pdf.size();
        write(pdf, ascii("xref\n0 " + (objectCount + 1) + "\n0000000000 65535 f \n"));
        for (int i = 1; i <= objectCount; i++) {
            write(pdf, ascii(String.format(java.util.Locale.ROOT, "%010d 00000 n \n", offsets[i])));
        }
        write(pdf, ascii("trailer\n<< /Size " + (objectCount + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n"));
        return pdf.toByteArray();
    }

    private static byte[] content(PdfPage page, int pageNumber, int pageCount) {
        StringBuilder stream = new StringBuilder();
        page.diagram().forEach(command -> stream.append(command).append('\n'));
        stream.append(page.diagram().isEmpty() ? "BT\n/F1 10 Tf\n50 750 Td\n14 TL\n"
                : "BT\n/F1 10 Tf\n50 410 Td\n14 TL\n");
        stream.append("(MAKERVERSE - Synthetic Brick digital sequence - not physically validated) Tj\nT*\n");
        for (String line : page.lines()) stream.append('(').append(pdfText(line)).append(") Tj\nT*\n");
        stream.append("(Page ").append(pageNumber).append(" of ").append(pageCount).append(") Tj\nET");
        return ascii(stream.toString());
    }

    private record PdfPage(List<String> lines, List<String> diagram) { }

    private static String pdfText(String value) {
        StringBuilder escaped = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 32 || c > 126) c = '?';
            if (c == '(' || c == ')' || c == '\\') escaped.append('\\');
            escaped.append(c);
        }
        return escaped.toString();
    }

    private static byte[] ascii(String value) { return value.getBytes(StandardCharsets.US_ASCII); }
    private static void write(ByteArrayOutputStream out, byte[] bytes) { out.write(bytes, 0, bytes.length); }

    private static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) throw new BrickExportInterruptedException();
    }
}
