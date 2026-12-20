package com.makerverse.feasibility.book;

public record BookInput(String id, BindingStyle bindingStyle, int pageCount, int signatureCapacity,
                        int trimWidthMm, int trimHeightMm, int sheetWidthMm, int sheetHeightMm) {
    public BookInput {
        if (id == null || !id.matches("[A-Za-z0-9_-]+") || bindingStyle == null) throw new IllegalArgumentException("invalid id or binding style");
        if (pageCount < 8 || pageCount > 64 || pageCount % 4 != 0) throw new IllegalArgumentException("pageCount must be 8..64 in steps of four");
        if (signatureCapacity < 8 || signatureCapacity > 64 || signatureCapacity % 4 != 0) throw new IllegalArgumentException("signatureCapacity must be 8..64 in steps of four");
        if (trimWidthMm <= 0 || trimHeightMm <= 0 || sheetWidthMm < 2 * trimWidthMm || sheetHeightMm < trimHeightMm) throw new IllegalArgumentException("sheet cannot fit two trimmed pages");
    }
}
