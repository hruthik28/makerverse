package com.makerverse.brick;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Deterministic UTF-8-ready CSV for a valid synthetic design and its parts inventory. */
public final class BrickPartsCsvExporter {
    private final BrickDesignAnalyzer analyzer;

    public BrickPartsCsvExporter() {
        this(new BrickDesignAnalyzer());
    }

    BrickPartsCsvExporter(BrickDesignAnalyzer analyzer) {
        this.analyzer = analyzer;
    }

    public String export(BrickDesign design, BrickCatalogueRelease catalogue) {
        BrickAssessment assessment = analyzer.assess(design, catalogue);
        return export(design, catalogue, assessment);
    }

    String export(BrickDesign design, BrickCatalogueRelease catalogue, BrickAssessment assessment) {
        if (assessment.status() != BrickValidationStatus.READY) {
            throw new BrickInputException("BLOCKED_DESIGN", "/placements");
        }
        StringBuilder csv = new StringBuilder("partId,description,color,requiredQuantity,availableQuantity,missingQuantity\r\n");
        for (Map.Entry<BrickInventoryKey, Integer> entry : assessment.billOfMaterials().entrySet()) {
            checkInterrupted();
            BrickInventoryKey key = entry.getKey();
            BrickPart part = catalogue.parts().get(key.partCode());
            BrickInventoryRequirement inventory = assessment.inventory().get(key);
            String description = part.description() == null
                    ? "Synthetic catalogue part " + part.partCode() : part.description();
            Integer available = inventory.availableQuantity();
            Integer missing = available == null ? null : Math.max(0, inventory.requiredQuantity() - available);
            csv.append(cell(key.partCode())).append(',')
                    .append(cell(description)).append(',')
                    .append(cell(key.color())).append(',')
                    .append(inventory.requiredQuantity()).append(',')
                    .append(available == null ? "" : available).append(',')
                    .append(missing == null ? "" : missing).append("\r\n");
        }
        return csv.toString();
    }

    /** CSV for one already verified saved revision; the identity preamble precedes the stable column header. */
    public byte[] exportSavedRevision(BrickDesign design, BrickCatalogueRelease catalogue,
                                      BrickSavedExportMetadata metadata, int maximumBytes) {
        if (maximumBytes < 1) throw new IllegalArgumentException("maximumBytes must be positive");
        String data = export(design, catalogue);
        String output = "# MAKERVERSE BRICK SAVED REVISION EXPORT v1\r\n"
                + "# projectId: " + metadata.projectId() + "\r\n"
                + "# revisionId: " + metadata.revisionId() + "\r\n"
                + "# revisionVersion: " + metadata.revisionVersion() + "\r\n"
                + "# catalogueReleaseId: " + metadata.catalogueReleaseId() + "\r\n"
                + "# catalogueVersion: " + metadata.catalogueVersion() + "\r\n"
                + "# catalogueDigest: " + metadata.catalogueDigest() + "\r\n"
                + data;
        byte[] bytes = output.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > maximumBytes) throw new BrickExportLimitException();
        return bytes;
    }

    private static String cell(String value) {
        boolean quote = value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0;
        if (!quote) return value;
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) throw new BrickExportInterruptedException();
    }
}
