package com.makerverse.book;

import java.util.List;

/** Exact page/signature totals derived from imposed slots; leaves include blank-imposed pages. */
public record BookSummary(int printedPageCount, int blankPageCount, int physicalSheetCount,
                          int physicalLeafCount, int signatureCount, List<SignatureSummary> signatures) {
    public BookSummary {
        if (printedPageCount < 1 || blankPageCount < 0 || physicalSheetCount < 1
                || physicalLeafCount != physicalSheetCount * 2 || signatureCount < 1
                || signatures == null || signatures.size() != signatureCount) {
            throw new IllegalArgumentException("invalid Book summary totals");
        }
        signatures = List.copyOf(signatures);
        int signaturePrinted = signatures.stream().mapToInt(SignatureSummary::printedPageCount).sum();
        int signatureBlanks = signatures.stream().mapToInt(SignatureSummary::blankPageCount).sum();
        int signatureSheets = signatures.stream().mapToInt(SignatureSummary::physicalSheetCount).sum();
        if (printedPageCount != signaturePrinted || blankPageCount != signatureBlanks
                || physicalSheetCount != signatureSheets
                || printedPageCount + blankPageCount != physicalSheetCount * 4) {
            throw new IllegalArgumentException("Book summary totals do not match signature breakdown");
        }
    }

    public record SignatureSummary(int index, int printedPageCount, int blankPageCount,
                                   int physicalSheetCount, int physicalLeafCount) {
        public SignatureSummary {
            if (index < 1 || printedPageCount < 0 || blankPageCount < 0 || physicalSheetCount < 1
                    || physicalLeafCount != physicalSheetCount * 2
                    || printedPageCount + blankPageCount != physicalSheetCount * 4) {
                throw new IllegalArgumentException("invalid Book signature summary");
            }
        }
    }
}
