package com.makerverse.feasibility.paper;

import java.util.List;

public record PaperSheetPlan(String status, List<PaperFinding> findings, PaperBounds contentBounds,
                             List<PaperInstruction> instructions, String svg, byte[] pdf,
                             byte[] svgZip, String archiveName, int rotationDegrees) {
    public PaperSheetPlan {
        findings = List.copyOf(findings); instructions = List.copyOf(instructions);
        pdf = pdf == null ? null : pdf.clone(); svgZip = svgZip == null ? null : svgZip.clone();
    }
    @Override public byte[] pdf() { return pdf == null ? null : pdf.clone(); }
    @Override public byte[] svgZip() { return svgZip == null ? null : svgZip.clone(); }
}
