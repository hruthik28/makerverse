package com.makerverse.book;

import java.math.BigDecimal;
import java.util.List;

/** Binding-specific rules for the supported digital construction model. */
interface BookBindingPlan {
    static BookBindingPlan forBinding(BookBinding binding) {
        return switch (binding) {
            case SADDLE_STITCH -> new SaddleStitchPlan();
            case PAMPHLET_STITCH -> new PamphletStitchPlan();
        };
    }

    BookMark.MarkKind markKind();
    String markLabel();
    List<Offset> offsets();
    int stapleCount(int signatureCount);
    BigDecimal threadLength(BookConfiguration input, BigDecimal spine, int signatureCount);
    List<BookToolEstimate> tools();
    String instruction(int signatureIndex);

    record Offset(int numerator, int denominator) {}
}
