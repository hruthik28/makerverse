package com.makerverse.book;

import java.math.BigDecimal;
import java.util.List;

final class PamphletStitchPlan implements BookBindingPlan {
    public BookMark.MarkKind markKind() { return BookMark.MarkKind.SEWING_HOLE; }
    public String markLabel() { return "sewing-hole"; }
    public List<Offset> offsets() { return List.of(new Offset(1, 4), new Offset(1, 2), new Offset(3, 4)); }
    public int stapleCount(int signatureCount) { return 0; }
    public BigDecimal threadLength(BookConfiguration input, BigDecimal spine, int signatureCount) {
        return BigDecimal.valueOf(signatureCount).multiply(input.trimHeightMm()
                .add(input.trimWidthMm()).add(spine).multiply(BigDecimal.valueOf(2)));
    }
    public List<BookToolEstimate> tools() {
        return List.of(new BookToolEstimate("Ruler", 1), new BookToolEstimate("Folding tool", 1),
                new BookToolEstimate("Awl", 1), new BookToolEstimate("Bookbinding needle", 1));
    }
    public String instruction(int signatureIndex) {
        return "Candidate pamphlet sequence: mark and pierce the three listed spine positions through signature %d and the trimmed cover. From inside the middle hole, pass out, in through one end, out through the other end, then in through the middle. Tie around the long stitch and trim."
                .formatted(signatureIndex);
    }
}
