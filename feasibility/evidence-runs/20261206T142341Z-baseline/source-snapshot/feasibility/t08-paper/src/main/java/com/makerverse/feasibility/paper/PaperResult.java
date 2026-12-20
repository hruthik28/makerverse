package com.makerverse.feasibility.paper;

import java.util.List;

public record PaperResult(PaperInput input, List<PaperFace> faces, List<PaperFold> folds, List<PaperTab> tabs,
                          boolean connected, boolean hasOverlaps, boolean hasTabCollisions, String svg, byte[] pdf, List<String> limitations) {
    public PaperResult {
        faces = List.copyOf(faces); folds = List.copyOf(folds); tabs = List.copyOf(tabs);
        pdf = pdf.clone(); limitations = List.copyOf(limitations);
    }
    @Override public byte[] pdf() { return pdf.clone(); }
}
