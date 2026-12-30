package com.makerverse.book;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Deterministic vector construction guides. Ownership and saved-head checks belong to the caller. */
public final class BookPrintExporter {
    private static final MathContext MATH = MathContext.DECIMAL128;
    private static final BigDecimal POINTS_PER_MM = new BigDecimal("72").divide(new BigDecimal("25.4"), MATH);
    private static final long ZIP_EPOCH = 315_532_800_000L;

    private BookPrintExporter() { }

    public static byte[] pageOrderCsv(BookImposition imposition) {
        var csv = new StringBuilder("signature,sheet,side,slot,page_number\r\n");
        for (var signature : imposition.signatures()) {
            for (var sheet : signature.sheets()) {
                for (var side : sheet.sides()) {
                    int slotNumber = 0;
                    for (var slot : side.slots()) {
                        csv.append(signature.index()).append(',').append(sheet.index()).append(',')
                                .append(side.name()).append(',').append(++slotNumber).append(',');
                        if (slot.pageNumber() != null) csv.append(slot.pageNumber());
                        csv.append("\r\n");
                    }
                }
            }
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] pdf(BookConfiguration config, BookDerivedDesign design) {
        List<PdfPage> pages = new ArrayList<>();
        for (var signature : design.imposition().signatures()) {
            for (var sheet : signature.sheets()) {
                for (var side : sheet.sides()) {
                    StringBuilder stream = new StringBuilder();
                    pdfStart(stream, sheet.heightMm());
                    BigDecimal headerSize = headerSize(config);
                    text(stream, "Signature " + signature.index() + " Sheet " + sheet.index() + " " + side.name(),
                            headerSize, headerSize.multiply(new BigDecimal("1.5")), headerSize);
                    for (var slot : side.slots()) {
                        rect(stream, slot.xMm(), slot.yMm(), slot.widthMm(), slot.heightMm());
                        String label = slot.pageNumber() == null ? "BLANK" : "Page " + slot.pageNumber();
                        centered(stream, label, slot.xMm(), slot.yMm(), slot.widthMm(), slot.heightMm());
                    }
                    for (var mark : design.marks()) {
                        if (mark.signatureIndex() == signature.index() && mark.sheetIndex() == sheet.index()
                                && mark.side() == side.name()) {
                            BigDecimal y = mark.yBaseMm().add(mark.trimHeightMm()
                                    .multiply(BigDecimal.valueOf(mark.yOffsetNumerator()))
                                    .divide(BigDecimal.valueOf(mark.yOffsetDenominator()), MATH));
                            BigDecimal half = mark.kind() == BookMark.MarkKind.STAPLE ? BigDecimal.ONE : new BigDecimal("0.3");
                            line(stream, mark.xMm().subtract(half), y, mark.xMm().add(half), y);
                            if (mark.kind() == BookMark.MarkKind.SEWING_HOLE) {
                                line(stream, mark.xMm(), y.subtract(half), mark.xMm(), y.add(half));
                            }
                            text(stream, mark.kind().name(), mark.xMm().add(BigDecimal.ONE), y,
                                    new BigDecimal("1.6").min(mark.trimHeightMm().divide(BigDecimal.TEN)));
                        }
                    }
                    stream.append("Q\n");
                    pages.add(new PdfPage(sheet.widthMm(), sheet.heightMm(), stream.toString()));
                }
            }
        }
        BigDecimal coverWidth = design.materials().coverWidthMm();
        BigDecimal coverHeight = design.materials().coverHeightMm();
        StringBuilder cover = new StringBuilder();
        pdfStart(cover, coverHeight);
        rect(cover, BigDecimal.ZERO, BigDecimal.ZERO, coverWidth, coverHeight);
        line(cover, config.trimWidthMm(), BigDecimal.ZERO, config.trimWidthMm(), coverHeight);
        line(cover, config.trimWidthMm().add(design.materials().spineWidthMm()), BigDecimal.ZERO,
                config.trimWidthMm().add(design.materials().spineWidthMm()), coverHeight);
        centered(cover, "Back cover", BigDecimal.ZERO, BigDecimal.ZERO, config.trimWidthMm(), coverHeight);
        centered(cover, "Front cover", config.trimWidthMm().add(design.materials().spineWidthMm()),
                BigDecimal.ZERO, config.trimWidthMm(), coverHeight);
        cover.append("Q\n");
        pages.add(new PdfPage(coverWidth, coverHeight, cover.toString()));

        List<String> lines = new ArrayList<>();
        lines.add("MAKERVERSE Book construction guide");
        lines.add("Binding: " + config.bindingType());
        lines.add("Trim: " + dec(config.trimWidthMm()) + " x " + dec(config.trimHeightMm()) + " mm");
        lines.add("Spine: " + dec(design.materials().spineWidthMm()) + " mm");
        lines.add("Cover template: " + dec(coverWidth) + " x " + dec(coverHeight) + " mm");
        lines.add("Body sheets: " + design.materials().bodySheets() + ". Estimated paper mass: "
                + dec(design.materials().bodyPaperMassGrams()) + " g");
        lines.add("Cover mass estimate: " + dec(design.materials().coverMassGrams()) + " g");
        lines.add("Staples: " + design.materials().stapleCount() + ". Thread estimate: "
                + dec(design.materials().threadLengthMm()) + " mm");
        lines.add("Tools: ruler, pencil, folding tool, cutting mat.");
        lines.add(config.bindingType() == BookBinding.SADDLE_STITCH
                ? "Binding tool: long-arm stapler." : "Binding tools: awl and bookbinding needle.");
        lines.add("Verify printer duplex orientation with a test sheet before printing.");
        lines.add("SVG files show the front by default. Open the file with #back to view its back.");
        lines.add("Print at actual size. Check scale and physical suitability before binding.");
        lines.add("Cover is a separate trimmed sheet without wrap allowance.");
        lines.add("Digital guide only. Physical performance is unverified.");
        for (var instruction : design.instructions()) {
            wrap(lines, instruction.index() + ". " + instruction.text(), 86);
        }
        for (int offset = 0; offset < lines.size(); offset += 42) {
            StringBuilder stream = new StringBuilder();
            for (int i = offset; i < Math.min(offset + 42, lines.size()); i++) {
                text(stream, lines.get(i), new BigDecimal("12"),
                        new BigDecimal("15").add(BigDecimal.valueOf((i - offset) * 6L)), new BigDecimal("3.4"));
            }
            pages.add(new PdfPage(new BigDecimal("210"), new BigDecimal("297"),
                    "q\n" + dec(POINTS_PER_MM) + " 0 0 -" + dec(POINTS_PER_MM) + " 0 "
                            + dec(pt(new BigDecimal("297"))) + " cm\n" + stream + "Q\n"));
        }
        return buildPdf(pages);
    }

    public static byte[] svgZip(BookConfiguration config, BookDerivedDesign design, UUID projectId, long revisionVersion) {
        if (projectId == null || revisionVersion < 1) throw new IllegalArgumentException("Invalid revision identity");
        String prefix = "makerverse-book-" + projectId + "-r" + revisionVersion;
        StringBuilder manifest = new StringBuilder("{\"formatVersion\":1,\"studio\":\"BOOK\",\"projectId\":\"")
                .append(projectId).append("\",\"revisionVersion\":").append(revisionVersion)
                .append(",\"unit\":\"mm\",\"sheets\":[");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            int index = 0;
            for (var signature : design.imposition().signatures()) {
                for (var sheet : signature.sheets()) {
                    index++;
                    String filename = prefix + "-sheet-" + String.format(Locale.ROOT, "%03d", index) + ".svg";
                    StringBuilder svg = svgStart(sheet.widthMm(), sheet.heightMm());
                    svg.append("<title>Signature ").append(signature.index()).append(" Sheet ")
                            .append(sheet.index()).append("</title>\n")
                            .append("<desc>Front is shown by default. Open with #back to view the back. Verify duplex orientation on a test sheet.</desc>\n")
                            .append("<style>#back{display:none}#back:target{display:inline}#back:target + #front{display:none}</style>\n");
                    // The back group precedes the front so the fragment selector can switch views.
                    for (var side : sheet.sides().reversed()) {
                        boolean front = side.name() == BookImposition.SideName.FRONT;
                        svg.append("<g id=\"").append(front ? "front" : "back").append("\"");
                        svg.append(">\n<title>").append(side.name()).append("</title>\n");
                        BigDecimal headerSize = headerSize(config);
                        svg.append("<text x=\"").append(dec(headerSize)).append("\" y=\"")
                                .append(dec(headerSize.multiply(new BigDecimal("1.5")))).append("\" font-size=\"")
                                .append(dec(headerSize))
                                .append("\">Signature ").append(signature.index()).append(" Sheet ")
                                .append(sheet.index()).append(' ').append(side.name()).append("</text>\n");
                        for (var slot : side.slots()) {
                            svgRect(svg, slot.xMm(), slot.yMm(), slot.widthMm(), slot.heightMm());
                            svgText(svg, slot.pageNumber() == null ? "BLANK" : "Page " + slot.pageNumber(),
                                    slot.xMm(), slot.yMm(), slot.widthMm(), slot.heightMm());
                        }
                        for (var mark : design.marks()) {
                            if (mark.signatureIndex() == signature.index() && mark.sheetIndex() == sheet.index()
                                    && mark.side() == side.name()) svgMark(svg, mark);
                        }
                        svg.append("</g>\n");
                    }
                    svg.append("</svg>\n");
                    entry(zip, filename, svg.toString());
                    manifestSheet(manifest, index, filename, sheet.widthMm(), sheet.heightMm());
                }
            }
            int coverIndex = ++index;
            String coverName = prefix + "-sheet-" + String.format(Locale.ROOT, "%03d", coverIndex) + ".svg";
            BigDecimal w = design.materials().coverWidthMm(), h = design.materials().coverHeightMm();
            StringBuilder cover = svgStart(w, h).append("<title>Cover template</title>\n");
            svgRect(cover, BigDecimal.ZERO, BigDecimal.ZERO, w, h);
            for (BigDecimal x : List.of(config.trimWidthMm(), config.trimWidthMm().add(design.materials().spineWidthMm()))) {
                cover.append("<line x1=\"").append(dec(x)).append("\" x2=\"").append(dec(x))
                        .append("\" y1=\"0\" y2=\"").append(dec(h)).append("\" stroke=\"black\" stroke-width=\"0.2\"/>\n");
            }
            svgText(cover, "Back cover", BigDecimal.ZERO, BigDecimal.ZERO, config.trimWidthMm(), h);
            svgText(cover, "Front cover", config.trimWidthMm().add(design.materials().spineWidthMm()),
                    BigDecimal.ZERO, config.trimWidthMm(), h);
            entry(zip, coverName, cover.append("</svg>\n").toString());
            manifestSheet(manifest, coverIndex, coverName, w, h);
            entry(zip, "manifest.json", manifest.append("]}").toString());
        } catch (IOException failure) {
            throw new IllegalStateException("Unable to create Book SVG archive", failure);
        }
        return bytes.toByteArray();
    }

    private static void pdfStart(StringBuilder out, BigDecimal height) {
        out.append("q\n").append(dec(POINTS_PER_MM)).append(" 0 0 -").append(dec(POINTS_PER_MM))
                .append(" 0 ").append(dec(pt(height))).append(" cm\n0 G 0 g 0.2 w\n");
    }
    private static void rect(StringBuilder out, BigDecimal x, BigDecimal y, BigDecimal w, BigDecimal h) {
        out.append(dec(x)).append(' ').append(dec(y)).append(' ').append(dec(w)).append(' ')
                .append(dec(h)).append(" re S\n");
    }
    private static void line(StringBuilder out, BigDecimal x1, BigDecimal y1, BigDecimal x2, BigDecimal y2) {
        out.append(dec(x1)).append(' ').append(dec(y1)).append(" m ").append(dec(x2)).append(' ')
                .append(dec(y2)).append(" l S\n");
    }
    private static void centered(StringBuilder out, String label, BigDecimal x, BigDecimal y, BigDecimal w, BigDecimal h) {
        BigDecimal size = labelSize(label, w, h);
        BigDecimal textWidth = size.multiply(BigDecimal.valueOf(label.length())).multiply(new BigDecimal("0.6"));
        text(out, label, x.add(w.subtract(textWidth).divide(BigDecimal.TWO)), y.add(h.divide(BigDecimal.TWO)), size);
    }
    private static void text(StringBuilder out, String label, BigDecimal x, BigDecimal y, BigDecimal size) {
        String safe = label.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
                .replaceAll("[^\\x20-\\x7E]", "-");
        out.append("BT /F1 ").append(dec(size)).append(" Tf 1 0 0 -1 ").append(dec(x)).append(' ')
                .append(dec(y)).append(" Tm (").append(safe).append(") Tj ET\n");
    }
    private static BigDecimal labelSize(String label, BigDecimal w, BigDecimal h) {
        return new BigDecimal("3").min(h.divide(BigDecimal.TEN))
                .min(w.divide(BigDecimal.valueOf(label.length() * 2L), MATH));
    }
    private static BigDecimal headerSize(BookConfiguration config) {
        BigDecimal topSpace = config.sheetHeightMm().subtract(config.trimHeightMm()).divide(BigDecimal.TWO);
        return new BigDecimal("2").min(topSpace.divide(new BigDecimal("2"), MATH).max(new BigDecimal("0.5")))
                .min(config.sheetWidthMm().divide(BigDecimal.TEN));
    }
    private static StringBuilder svgStart(BigDecimal w, BigDecimal h) {
        return new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(dec(w))
                .append("mm\" height=\"").append(dec(h)).append("mm\" viewBox=\"0 0 ")
                .append(dec(w)).append(' ').append(dec(h)).append("\">\n");
    }
    private static void svgRect(StringBuilder out, BigDecimal x, BigDecimal y, BigDecimal w, BigDecimal h) {
        out.append("<rect x=\"").append(dec(x)).append("\" y=\"").append(dec(y)).append("\" width=\"")
                .append(dec(w)).append("\" height=\"").append(dec(h))
                .append("\" fill=\"none\" stroke=\"black\" stroke-width=\"0.2\"/>\n");
    }
    private static void svgText(StringBuilder out, String label, BigDecimal x, BigDecimal y, BigDecimal w, BigDecimal h) {
        out.append("<text x=\"").append(dec(x.add(w.divide(BigDecimal.TWO)))).append("\" y=\"")
                .append(dec(y.add(h.divide(BigDecimal.TWO)))).append("\" text-anchor=\"middle\" font-family=\"sans-serif\" font-size=\"")
                .append(dec(labelSize(label, w, h))).append("\">").append(label).append("</text>\n");
    }
    private static void svgMark(StringBuilder out, BookMark mark) {
        // A nested viewport preserves the exact rational position, including thirds.
        BigDecimal half = mark.kind() == BookMark.MarkKind.STAPLE ? BigDecimal.ONE : new BigDecimal("0.3");
        out.append("<svg x=\"").append(dec(mark.xMm().subtract(BigDecimal.ONE))).append("\" y=\"")
                .append(dec(mark.yBaseMm())).append("\" width=\"2\" height=\"").append(dec(mark.trimHeightMm()))
                .append("\" viewBox=\"0 0 2 ").append(mark.yOffsetDenominator())
                .append("\" preserveAspectRatio=\"none\"><title>").append(mark.kind()).append("</title>")
                .append("<line x1=\"").append(dec(BigDecimal.ONE.subtract(half))).append("\" x2=\"")
                .append(dec(BigDecimal.ONE.add(half))).append("\" y1=\"").append(mark.yOffsetNumerator()).append("\" y2=\"")
                .append(mark.yOffsetNumerator()).append("\" stroke=\"black\" stroke-width=\"0.002\"/>");
        if (mark.kind() == BookMark.MarkKind.SEWING_HOLE) {
            BigDecimal y = BigDecimal.valueOf(mark.yOffsetNumerator());
            BigDecimal dy = new BigDecimal("0.002");
            out.append("<line x1=\"1\" x2=\"1\" y1=\"").append(dec(y.subtract(dy))).append("\" y2=\"")
                    .append(dec(y.add(dy))).append("\" stroke=\"black\" stroke-width=\"0.2\"/>");
        }
        out.append("</svg>\n");
    }
    private static void manifestSheet(StringBuilder out, int index, String filename, BigDecimal width, BigDecimal height) {
        if (index > 1) out.append(',');
        out.append("{\"index\":").append(index).append(",\"filename\":\"").append(filename)
                .append("\",\"width\":\"").append(dec(width)).append("\",\"height\":\"")
                .append(dec(height)).append("\",\"unit\":\"mm\"}");
    }
    private static void entry(ZipOutputStream zip, String name, String text) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(ZIP_EPOCH);
        zip.putNextEntry(entry);
        zip.write(text.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
    private static void wrap(List<String> lines, String text, int width) {
        StringBuilder line = new StringBuilder();
        for (String word : text.split("\\s+")) {
            if (!line.isEmpty() && line.length() + word.length() + 1 > width) {
                lines.add(line.toString()); line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) lines.add(line.toString());
    }
    private record PdfPage(BigDecimal width, BigDecimal height, String stream) { }
    private static byte[] buildPdf(List<PdfPage> pages) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(out, "%PDF-1.4\n%MAKERVERSE\n");
        List<Integer> offsets = new ArrayList<>();
        offsets.add(0);
        object(out, offsets, 1, "<< /Type /Catalog /Pages 2 0 R >>");
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) kids.append(4 + 2 * i).append(" 0 R ");
        object(out, offsets, 2, "<< /Type /Pages /Count " + pages.size() + " /Kids [" + kids + "] >>");
        object(out, offsets, 3, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        for (int i = 0; i < pages.size(); i++) {
            PdfPage p = pages.get(i);
            int id = 4 + 2 * i;
            object(out, offsets, id, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + dec(pt(p.width()))
                    + " " + dec(pt(p.height())) + "] /Resources << /Font << /F1 3 0 R >> >> /Contents " + (id + 1) + " 0 R >>");
            byte[] stream = p.stream().getBytes(StandardCharsets.US_ASCII);
            object(out, offsets, id + 1, "<< /Length " + stream.length + " >>\nstream\n" + p.stream() + "endstream");
        }
        int xref = out.size();
        write(out, "xref\n0 " + offsets.size() + "\n0000000000 65535 f \n");
        for (int i = 1; i < offsets.size(); i++) write(out, String.format(Locale.ROOT, "%010d 00000 n \n", offsets.get(i)));
        write(out, "trailer\n<< /Size " + offsets.size() + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
        return out.toByteArray();
    }
    private static void object(ByteArrayOutputStream out, List<Integer> offsets, int id, String body) {
        if (id != offsets.size()) throw new IllegalStateException("PDF object order");
        offsets.add(out.size());
        write(out, id + " 0 obj\n" + body + "\nendobj\n");
    }
    private static void write(ByteArrayOutputStream out, String value) {
        out.writeBytes(value.getBytes(StandardCharsets.US_ASCII));
    }
    private static BigDecimal pt(BigDecimal mm) { return mm.multiply(POINTS_PER_MM, MATH); }
    private static String dec(BigDecimal value) { return value.stripTrailingZeros().toPlainString(); }
}
