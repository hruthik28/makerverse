package com.makerverse.feasibility.paper;

/** Explicit single-sheet feasibility input; not a resource catalogue or production profile. */
public record PaperSheetSpec(double widthMm, double heightMm,
                             double topMm, double rightMm, double bottomMm, double leftMm) {
    public PaperSheetSpec {
        positive(widthMm, "widthMm"); positive(heightMm, "heightMm");
        margin(topMm, "topMm"); margin(rightMm, "rightMm");
        margin(bottomMm, "bottomMm"); margin(leftMm, "leftMm");
        if (widthMm > 1200 || heightMm > 1200) throw new IllegalArgumentException("sheet dimensions exceed the approved custom-sheet bound");
    }
    private static void positive(double value, String name) {
        if (!Double.isFinite(value) || value < 1 || value > 1200) throw new IllegalArgumentException(name + " must be within 1..1200 mm");
    }
    private static void margin(double value, String name) {
        if (!Double.isFinite(value) || value < 0 || value > 100) throw new IllegalArgumentException(name + " must be within 0..100 mm");
    }
}
