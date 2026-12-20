package com.makerverse.feasibility.book;

import java.util.List;

public record BookResult(BookInput input, List<BookSheet> sheets, List<Integer> imposedPageSequence,
                         boolean pageMultiplicityValid, String csv, String svg, byte[] pdf) {
    public BookResult { sheets = List.copyOf(sheets); imposedPageSequence = List.copyOf(imposedPageSequence); pdf = pdf.clone(); }
    @Override public byte[] pdf() { return pdf.clone(); }
    public int signatureCount() { return (input.pageCount() + input.signatureCapacity() - 1) / input.signatureCapacity(); }
}
