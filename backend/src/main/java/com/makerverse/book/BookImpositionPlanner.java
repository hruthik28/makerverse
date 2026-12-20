package com.makerverse.book;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Pure two-binding signature imposition under the provisional digital rules approved by OD-10. */
public final class BookImpositionPlanner {
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    public BookImposition derive(BookConfiguration input) {
        validate(input);
        int pageCount = input.printedPageCount();
        int capacity = input.signatureCapacity();
        int signatureCount = (pageCount + capacity - 1) / capacity;
        BigDecimal leftOrigin = input.sheetWidthMm().subtract(input.trimWidthMm().multiply(TWO)).divide(TWO);
        BigDecimal topOrigin = input.sheetHeightMm().subtract(input.trimHeightMm()).divide(TWO);
        List<BookImposition.Signature> signatures = new ArrayList<>(signatureCount);

        for (int signatureIndex = 0; signatureIndex < signatureCount; signatureIndex++) {
            int signatureStart = signatureIndex * capacity + 1;
            int signatureEnd = signatureStart + capacity - 1;
            int physicalSheets = capacity / 4;
            List<BookImposition.Sheet> sheets = new ArrayList<>(physicalSheets);
            for (int sheetIndex = 0; sheetIndex < physicalSheets; sheetIndex++) {
                int leftPage = signatureStart + 2 * sheetIndex;
                int rightPage = signatureEnd - 2 * sheetIndex;
                String prefix = "signature-%03d-sheet-%03d-".formatted(signatureIndex + 1, sheetIndex + 1);
                List<BookImposition.PageSlot> front = List.of(
                        slot(prefix + "front-left", pageOrBlank(rightPage, pageCount), leftOrigin, topOrigin, input),
                        slot(prefix + "front-right", pageOrBlank(leftPage, pageCount), leftOrigin.add(input.trimWidthMm()), topOrigin, input));
                List<BookImposition.PageSlot> back = List.of(
                        slot(prefix + "back-left", pageOrBlank(leftPage + 1, pageCount), leftOrigin, topOrigin, input),
                        slot(prefix + "back-right", pageOrBlank(rightPage - 1, pageCount), leftOrigin.add(input.trimWidthMm()), topOrigin, input));
                List<BookImposition.Side> sides = List.of(
                        new BookImposition.Side(BookImposition.SideName.FRONT, front),
                        new BookImposition.Side(BookImposition.SideName.BACK, back));
                sheets.add(new BookImposition.Sheet(sheetIndex + 1, input.sheetWidthMm(), input.sheetHeightMm(), sides));
            }
            signatures.add(new BookImposition.Signature(signatureIndex + 1, sheets));
        }
        return new BookImposition(input.bindingType(), "mm", signatures);
    }

    private static BookImposition.PageSlot slot(String id, Integer page, BigDecimal x, BigDecimal y,
                                                 BookConfiguration input) {
        return new BookImposition.PageSlot(id, page, x, y, input.trimWidthMm(), input.trimHeightMm(), ZERO);
    }

    private static Integer pageOrBlank(int candidate, int pageCount) {
        return candidate > pageCount ? null : candidate;
    }

    private static void validate(BookConfiguration input) {
        if (input == null) throw invalid("CONFIGURATION_REQUIRED", "/configuration");
        if (input.bindingType() == null) throw invalid("BINDING_REQUIRED", "/binding/type");
        if (input.printedPageCount() < 8 || input.printedPageCount() > 64 || input.printedPageCount() % 4 != 0) {
            throw invalid("PAGE_COUNT_INVALID", "/printedPageCount");
        }
        if (input.signatureCapacity() < 8 || input.signatureCapacity() > 64 || input.signatureCapacity() % 4 != 0) {
            throw invalid("SIGNATURE_CAPACITY_INVALID", "/signatureCapacity");
        }
        positive(input.trimWidthMm(), "/trim/width", "TRIM_DIMENSION_INVALID");
        positive(input.trimHeightMm(), "/trim/height", "TRIM_DIMENSION_INVALID");
        positive(input.sheetWidthMm(), "/sheet/width", "SHEET_DIMENSION_INVALID");
        positive(input.sheetHeightMm(), "/sheet/height", "SHEET_DIMENSION_INVALID");
        if (input.sheetWidthMm().compareTo(input.trimWidthMm().multiply(TWO)) < 0) {
            throw invalid("SHEET_TOO_SMALL", "/sheet/width");
        }
        if (input.sheetHeightMm().compareTo(input.trimHeightMm()) < 0) {
            throw invalid("SHEET_TOO_SMALL", "/sheet/height");
        }
    }

    private static void positive(BigDecimal value, String field, String code) {
        if (value == null || value.compareTo(ZERO) <= 0) throw invalid(code, field);
    }

    private static BookValidationException invalid(String code, String field) {
        return new BookValidationException(code, field);
    }
}
