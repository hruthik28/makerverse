package com.makerverse.brick;

/** Runs the private Brick calculation pipeline without persistence or cross-studio calls. */
public final class BrickDesignDeriver {
    private final BrickDesignAnalyzer analyzer = new BrickDesignAnalyzer();
    private final BrickInstructionGenerator instructions = new BrickInstructionGenerator(analyzer);
    private final BrickPartsCsvExporter csvExporter = new BrickPartsCsvExporter(analyzer);
    private final BrickStagedPdfExporter pdfExporter = new BrickStagedPdfExporter();

    public BrickDerivedDesign derive(BrickDesign design, BrickCatalogueRelease catalogue) {
        BrickAssessment assessment = analyzer.assess(design, catalogue);
        if (assessment.status() == BrickValidationStatus.BLOCKED) {
            return new BrickDerivedDesign(assessment,
                    new BrickInstructionSequence(catalogue.releaseId(), java.util.List.of()), "", new byte[0]);
        }
        BrickInstructionSequence sequence = instructions.generate(design, catalogue, assessment);
        String csv = csvExporter.export(design, catalogue, assessment);
        byte[] pdf = pdfExporter.export(design, catalogue, assessment, sequence);
        return new BrickDerivedDesign(assessment, sequence, csv, pdf);
    }
}
