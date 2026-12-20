package com.makerverse.feasibility.book;

import java.util.List;

public record BookResult(BookInput input, List<BookSheet> sheets, List<Integer> imposedPageSequence,
                         boolean pageMultiplicityValid, String csv, String svg, byte[] pdf,
                         byte[] svgZip, String archiveName, List<BookMark> marks,
                         BookMaterialEstimate materialEstimate, List<String> instructions) {
    public BookResult { sheets = List.copyOf(sheets); imposedPageSequence = List.copyOf(imposedPageSequence); pdf = pdf.clone(); svgZip = svgZip.clone(); marks=List.copyOf(marks); instructions=List.copyOf(instructions); }
    @Override public byte[] pdf() { return pdf.clone(); }
    @Override public byte[] svgZip() { return svgZip.clone(); }
    public int signatureCount() { return (input.pageCount() + input.signatureCapacity() - 1) / input.signatureCapacity(); }
}
