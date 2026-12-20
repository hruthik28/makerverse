package com.makerverse.book;

import java.math.BigDecimal;
import java.util.List;

final class SaddleStitchPlan implements BookBindingPlan {
    public BookMark.MarkKind markKind() { return BookMark.MarkKind.STAPLE; }
    public String markLabel() { return "staple"; }
    public List<Offset> offsets() { return List.of(new Offset(1, 3), new Offset(2, 3)); }
    public int stapleCount(int signatureCount) { return 2 * signatureCount; }
    public BigDecimal threadLength(BookConfiguration input, BigDecimal spine, int signatureCount) {
        return BigDecimal.ZERO;
    }
    public List<BookToolEstimate> tools() {
        return List.of(new BookToolEstimate("Ruler", 1), new BookToolEstimate("Folding tool", 1),
                new BookToolEstimate("Long-reach stapler", 1));
    }
    public String instruction(int signatureIndex) {
        return "Candidate saddle sequence: align signature %d's center fold with the two staple marks. Staple through the nested fold and cover, then check the legs are closed inside."
                .formatted(signatureIndex);
    }
}
