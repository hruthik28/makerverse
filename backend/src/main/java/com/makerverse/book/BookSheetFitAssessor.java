package com.makerverse.book;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Assesses generated imposition against an explicitly supplied four-margin printable area. */
public final class BookSheetFitAssessor {
    public BookSheetFit assess(BookImposition imposition, BookSheetMargins margins) {
        if (imposition == null) throw new BookValidationException("IMPOSITION_REQUIRED", "/imposition");
        if (margins == null) throw new BookValidationException("SHEET_MARGINS_REQUIRED", "/sheet/margins");
        List<String> outside = new ArrayList<>();
        for (BookImposition.Signature signature : imposition.signatures()) {
            for (BookImposition.Sheet sheet : signature.sheets()) {
                BigDecimal right = sheet.widthMm().subtract(margins.rightMm());
                BigDecimal bottom = sheet.heightMm().subtract(margins.bottomMm());
                for (BookImposition.Side side : sheet.sides()) {
                    for (BookImposition.PageSlot slot : side.slots()) {
                        BigDecimal slotRight = slot.xMm().add(slot.widthMm());
                        BigDecimal slotBottom = slot.yMm().add(slot.heightMm());
                        if (slot.xMm().compareTo(margins.leftMm()) < 0
                                || slot.yMm().compareTo(margins.topMm()) < 0
                                || slotRight.compareTo(right) > 0
                                || slotBottom.compareTo(bottom) > 0) {
                            outside.add(slot.slotId());
                        }
                    }
                }
            }
        }
        return new BookSheetFit(outside.isEmpty() ? BookSheetFit.Status.FITS : BookSheetFit.Status.DOES_NOT_FIT,
                outside);
    }
}
