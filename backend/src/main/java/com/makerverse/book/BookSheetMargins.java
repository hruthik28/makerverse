package com.makerverse.book;

import java.math.BigDecimal;
/** Explicit four-edge printable-area margins in millimetres; no edge is inferred. */
public record BookSheetMargins(BigDecimal topMm, BigDecimal rightMm,
                               BigDecimal bottomMm, BigDecimal leftMm) {
    public BookSheetMargins {
        nonNegative(topMm, "top");
        nonNegative(rightMm, "right");
        nonNegative(bottomMm, "bottom");
        nonNegative(leftMm, "left");
    }

    private static void nonNegative(BigDecimal value, String edge) {
        if (value == null) throw new BookValidationException("SHEET_MARGIN_REQUIRED", "/sheet/margins/" + edge);
        if (value.signum() < 0) throw new BookValidationException("SHEET_MARGIN_INVALID", "/sheet/margins/" + edge);
    }
}
