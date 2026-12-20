package com.makerverse.brick;

/** Digital projection for one calculation. Blocked designs have no instructions or export bytes. */
public record BrickDerivedDesign(BrickAssessment assessment, BrickInstructionSequence instructions,
                                 String partsCsv, byte[] stagedPdf) {
    public BrickDerivedDesign {
        if (assessment == null || instructions == null || partsCsv == null || stagedPdf == null) {
            throw new IllegalArgumentException("Brick derived outputs are required");
        }
        stagedPdf = stagedPdf.clone();
    }

    @Override public byte[] stagedPdf() { return stagedPdf.clone(); }
}
