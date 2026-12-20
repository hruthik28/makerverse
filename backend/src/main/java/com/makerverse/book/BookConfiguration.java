package com.makerverse.book;

import java.math.BigDecimal;
import java.util.Objects;

/** Immutable Book inputs. Dimensions enter only as validated direct millimetre decimal tokens. */
public final class BookConfiguration {
    private final BookBinding bindingType;
    private final int printedPageCount;
    private final int signatureCapacity;
    private final BigDecimal trimWidthMm;
    private final BigDecimal trimHeightMm;
    private final BigDecimal sheetWidthMm;
    private final BigDecimal sheetHeightMm;
    private final BigDecimal stockThicknessMm;

    private BookConfiguration(BookBinding bindingType, int printedPageCount, int signatureCapacity,
                              BigDecimal trimWidthMm, BigDecimal trimHeightMm,
                              BigDecimal sheetWidthMm, BigDecimal sheetHeightMm, BigDecimal stockThicknessMm) {
        this.bindingType = bindingType;
        this.printedPageCount = printedPageCount;
        this.signatureCapacity = signatureCapacity;
        this.trimWidthMm = trimWidthMm;
        this.trimHeightMm = trimHeightMm;
        this.sheetWidthMm = sheetWidthMm;
        this.sheetHeightMm = sheetHeightMm;
        this.stockThicknessMm = stockThicknessMm;
    }

    public static BookConfiguration parse(BookBinding bindingType, int printedPageCount, int signatureCapacity,
                                          String trimWidthMm, String trimHeightMm,
                                          String sheetWidthMm, String sheetHeightMm) {
        return parse(bindingType, printedPageCount, signatureCapacity, trimWidthMm, trimHeightMm,
                sheetWidthMm, sheetHeightMm, "0.10");
    }

    public static BookConfiguration parse(BookBinding bindingType, int printedPageCount, int signatureCapacity,
                                          String trimWidthMm, String trimHeightMm, String sheetWidthMm,
                                          String sheetHeightMm, String stockThicknessMm) {
        BigDecimal thickness;
        try {
            if (stockThicknessMm == null || !stockThicknessMm.matches("[0-9](\\.[0-9]{1,2})?")) throw new NumberFormatException();
            thickness = new BigDecimal(stockThicknessMm);
            if (thickness.compareTo(new BigDecimal("0.01")) < 0 || thickness.compareTo(new BigDecimal("2.00")) > 0) throw new NumberFormatException();
        } catch (NumberFormatException malformed) {
            throw new BookValidationException("STOCK_THICKNESS_INVALID", "/stockThicknessMm");
        }
        return new BookConfiguration(bindingType, printedPageCount, signatureCapacity,
                BookDimensionToken.parse(trimWidthMm, "/trim/width", "TRIM_DIMENSION_INVALID"),
                BookDimensionToken.parse(trimHeightMm, "/trim/height", "TRIM_DIMENSION_INVALID"),
                BookDimensionToken.parse(sheetWidthMm, "/sheet/width", "SHEET_DIMENSION_INVALID"),
                BookDimensionToken.parse(sheetHeightMm, "/sheet/height", "SHEET_DIMENSION_INVALID"), thickness);
    }

    public BookBinding bindingType() { return bindingType; }
    public int printedPageCount() { return printedPageCount; }
    public int signatureCapacity() { return signatureCapacity; }
    public BigDecimal trimWidthMm() { return trimWidthMm; }
    public BigDecimal trimHeightMm() { return trimHeightMm; }
    public BigDecimal sheetWidthMm() { return sheetWidthMm; }
    public BigDecimal sheetHeightMm() { return sheetHeightMm; }
    public BigDecimal stockThicknessMm() { return stockThicknessMm; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof BookConfiguration that)) return false;
        return printedPageCount == that.printedPageCount
                && signatureCapacity == that.signatureCapacity
                && bindingType == that.bindingType
                && trimWidthMm.equals(that.trimWidthMm)
                && trimHeightMm.equals(that.trimHeightMm)
                && sheetWidthMm.equals(that.sheetWidthMm)
                && sheetHeightMm.equals(that.sheetHeightMm) && stockThicknessMm.equals(that.stockThicknessMm);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bindingType, printedPageCount, signatureCapacity,
                trimWidthMm, trimHeightMm, sheetWidthMm, sheetHeightMm, stockThicknessMm);
    }

    @Override
    public String toString() {
        return "BookConfiguration[bindingType=" + bindingType + ", printedPageCount=" + printedPageCount
                + ", signatureCapacity=" + signatureCapacity + ", trimWidthMm=" + trimWidthMm
                + ", trimHeightMm=" + trimHeightMm + ", sheetWidthMm=" + sheetWidthMm
                + ", sheetHeightMm=" + sheetHeightMm + "]";
    }
}
