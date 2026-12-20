package com.makerverse.feasibility.book;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Bounded comparison prototype. Profile choices are candidates, not approved product rules. */
public final class BookImposition {
    public BookResult generate(BookInput in) {
        List<BookSheet> sheets = new ArrayList<>();
        List<Integer> reading = new ArrayList<>();
        int signatureCount = (in.pageCount() + in.signatureCapacity() - 1) / in.signatureCapacity();
        for (int sig = 0; sig < signatureCount; sig++) {
            int start = sig * in.signatureCapacity() + 1;
            int end = start + in.signatureCapacity() - 1;
            int sheetCount = in.signatureCapacity() / 4;
            for (int s = 0; s < sheetCount; s++) {
                int left = start + 2 * s, right = end - 2 * s;
                List<Integer> front = List.of(pageOrBlank(right,in.pageCount()), pageOrBlank(left,in.pageCount()));
                List<Integer> back = List.of(pageOrBlank(left + 1,in.pageCount()), pageOrBlank(right - 1,in.pageCount()));
                front.stream().filter(p -> p != 0).forEach(reading::add); back.stream().filter(p -> p != 0).forEach(reading::add);
                List<String> marks = in.bindingStyle() == BindingStyle.SADDLE_STITCH
                        ? List.of("CENTER_FOLD", "STAPLE_AT_FOLD")
                        : List.of("CENTER_FOLD", "SEWING_HOLE_1", "SEWING_HOLE_2", "SEWING_HOLE_3");
                sheets.add(new BookSheet(sig + 1, s + 1, front, back, marks));
            }
        }
        List<Integer> sorted = new ArrayList<>(reading); sorted.sort(Integer::compareTo);
        boolean valid = sorted.size() == in.pageCount();
        for (int i = 0; valid && i < sorted.size(); i++) valid = sorted.get(i) == i + 1;
        String csv = csv(in, sheets);
        String svg = svg(in, sheets);
        byte[] pdf = pdf(in, sheets);
        return new BookResult(in, sheets, reading, valid, csv, svg, pdf);
    }
    private String csv(BookInput in, List<BookSheet> sheets) {
        StringBuilder b = new StringBuilder("case,binding,signature,sheet,side,left_page,right_page,marks,blank_policy,trim_width_mm,trim_height_mm,sheet_width_mm,sheet_height_mm\n");
        for (BookSheet s : sheets) {
            b.append(in.id()).append(',').append(in.bindingStyle()).append(',').append(s.signature()).append(',').append(s.sheet()).append(",front,")
                    .append(s.front().get(0)).append(',').append(s.front().get(1)).append(',').append(String.join("|",s.marks())).append(",PAD_FINAL_SIGNATURE_WITH_ZERO_BLANKS,").append(in.trimWidthMm()).append(',').append(in.trimHeightMm()).append(',').append(in.sheetWidthMm()).append(',').append(in.sheetHeightMm()).append('\n');
            b.append(in.id()).append(',').append(in.bindingStyle()).append(',').append(s.signature()).append(',').append(s.sheet()).append(",back,")
                    .append(s.back().get(0)).append(',').append(s.back().get(1)).append(',').append(String.join("|",s.marks())).append(",PAD_FINAL_SIGNATURE_WITH_ZERO_BLANKS,").append(in.trimWidthMm()).append(',').append(in.trimHeightMm()).append(',').append(in.sheetWidthMm()).append(',').append(in.sheetHeightMm()).append('\n');
        }
        return b.toString();
    }
    private String svg(BookInput in, List<BookSheet> sheets) {
        StringBuilder b = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\""+in.sheetWidthMm()+"mm\" height=\""+in.sheetHeightMm()+"mm\" viewBox=\"0 0 "+in.sheetWidthMm()+" "+in.sheetHeightMm()+"\">\n");
        b.append("<text x=\"2\" y=\"5\">Candidate profile; not production-approved: ").append(in.bindingStyle()).append("</text>\n");
        if (!sheets.isEmpty()) {
            BookSheet s=sheets.get(0); int w=in.trimWidthMm(), h=in.trimHeightMm();
            b.append("<g fill=\"none\" stroke=\"black\"><rect x=\"0\" y=\"8\" width=\"").append(w).append("\" height=\"").append(h).append("\"/><rect x=\"").append(w).append("\" y=\"8\" width=\"").append(w).append("\" height=\"").append(h).append("\"/><line x1=\"").append(w).append("\" y1=\"8\" x2=\"").append(w).append("\" y2=\"").append(8+h).append("\" stroke-dasharray=\"2 2\"/></g>\n");
            b.append("<text x=\"3\" y=\"18\">F: ").append(s.front()).append(" (0=blank)</text><text x=\"").append(w+3).append("\" y=\"18\">B: ").append(s.back()).append(" (0=blank)</text>\n");
            b.append("<text x=\"3\" y=\"").append(h+15).append("\">marks: ").append(String.join(",",s.marks())).append("; other sheets in CSV</text>\n");
        }
        return b.append("</svg>\n").toString();
    }
    private static int pageOrBlank(int page,int pageCount){return page>pageCount?0:page;}
    private byte[] pdf(BookInput in, List<BookSheet> sheets) {
        // Deterministic first-sheet inspection page; CSV is the complete machine-readable imposition.
        BookSheet first=sheets.get(0); int w=in.trimWidthMm(), h=in.trimHeightMm();
        StringBuilder commands=new StringBuilder("BT /F1 10 Tf 30 800 Td (T09 candidate ").append(in.bindingStyle()).append("; dimensions mm; not production-approved) Tj ET\n");
        commands.append("0.6 w 30 500 ").append(w).append(' ').append(h).append(" re S ").append(30+w).append(" 500 ").append(w).append(' ').append(h).append(" re S\n");
        commands.append("BT /F1 12 Tf 45 700 Td (Front pages: ").append(first.front().get(0)).append(" / ").append(first.front().get(1)).append(") Tj ET\n");
        commands.append("BT /F1 12 Tf ").append(45+w).append(" 700 Td (Back pages: ").append(first.back().get(0)).append(" / ").append(first.back().get(1)).append(") Tj ET\n");
        commands.append("BT /F1 8 Tf 30 480 Td (Marks: ").append(pdfText(String.join(", ",first.marks()))).append(") Tj ET\n");
        String stream=commands.toString();
        List<String> objs = List.of("<< /Type /Catalog /Pages 2 0 R >>", "<< /Type /Pages /Kids [3 0 R] /Count 1 >>", "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>", "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>", "<< /Length "+stream.getBytes(StandardCharsets.US_ASCII).length+" >>\nstream\n"+stream+"\nendstream");
        StringBuilder out = new StringBuilder("%PDF-1.4\n"); List<Integer> offsets = new ArrayList<>();
        for(int i=0;i<objs.size();i++){ offsets.add(out.toString().getBytes(StandardCharsets.US_ASCII).length); out.append(i+1).append(" 0 obj\n").append(objs.get(i)).append("\nendobj\n"); }
        int xref=out.toString().getBytes(StandardCharsets.US_ASCII).length; out.append("xref\n0 6\n0000000000 65535 f \n");
        for(int offset:offsets) out.append(String.format(Locale.ROOT,"%010d 00000 n \n",offset));
        out.append("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        return out.toString().getBytes(StandardCharsets.US_ASCII);
    }
    private static String pdfText(String value){return value.replace("\\","\\\\").replace("(","\\(").replace(")","\\)");}
}
