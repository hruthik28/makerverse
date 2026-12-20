package com.makerverse.book;

import java.math.BigDecimal;
import java.util.Objects;

/** Exact digital candidate mark. The longitudinal coordinate is kept as a rational offset. */
public record BookMark(int signatureIndex, int sheetIndex, BookImposition.SideName side,
                       MarkKind kind, String id, BigDecimal xMm,
                       BigDecimal yBaseMm, int yOffsetNumerator, int yOffsetDenominator,
                       BigDecimal trimHeightMm) {
    public BookMark {
        if (signatureIndex < 1 || sheetIndex < 1) throw new IllegalArgumentException("mark location must be one-based");
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(xMm, "xMm");
        Objects.requireNonNull(yBaseMm, "yBaseMm");
        Objects.requireNonNull(trimHeightMm, "trimHeightMm");
        if (id.isBlank() || yOffsetNumerator <= 0 || yOffsetDenominator <= 0
                || yOffsetNumerator >= yOffsetDenominator) {
            throw new IllegalArgumentException("invalid candidate mark coordinate");
        }
    }

    public enum MarkKind { STAPLE, SEWING_HOLE }
}
