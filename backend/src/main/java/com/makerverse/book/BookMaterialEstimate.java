package com.makerverse.book;

import java.math.BigDecimal;
import java.util.Objects;

/** OD-10 provisional estimate; quantities are digital arithmetic, not physical suitability claims. */
public record BookMaterialEstimate(String basis, int bodySheets, BigDecimal stockGsm,
                                   BigDecimal stockThicknessMm, BigDecimal bodyPaperMassGrams,
                                   BigDecimal spineWidthMm, BigDecimal coverWidthMm,
                                   BigDecimal coverHeightMm, BigDecimal coverMassGrams,
                                   int stapleCount, BigDecimal threadLengthMm) {
    public BookMaterialEstimate {
        Objects.requireNonNull(basis, "basis");
        Objects.requireNonNull(stockGsm, "stockGsm");
        Objects.requireNonNull(stockThicknessMm, "stockThicknessMm");
        Objects.requireNonNull(bodyPaperMassGrams, "bodyPaperMassGrams");
        Objects.requireNonNull(spineWidthMm, "spineWidthMm");
        Objects.requireNonNull(coverWidthMm, "coverWidthMm");
        Objects.requireNonNull(coverHeightMm, "coverHeightMm");
        Objects.requireNonNull(coverMassGrams, "coverMassGrams");
        Objects.requireNonNull(threadLengthMm, "threadLengthMm");
    }
}
