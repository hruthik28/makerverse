package com.makerverse.feasibility.book;

import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Bounded comparison prototype. Profile choices are candidates, not approved product rules. */
public final class BookImposition {
    private static final double PT_PER_MM = 72.0 / 25.4;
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
        UUID projectId = UUID.nameUUIDFromBytes(("t09-feasibility:" + in.id()).getBytes(StandardCharsets.UTF_8));
        String archiveName = "makerverse-book-" + projectId.toString().toLowerCase(Locale.ROOT) + "-r1.zip";
        List<BookMark> marks = candidateMarks(in, sheets);
        BookMaterialEstimate material = candidateMaterials(in, sheets, signatureCount);
        List<String> instructions = candidateInstructions(in);
        List<String> sheetSvgs = sheets.stream().map(s -> svgSheet(in, s, marks)).toList();
        String svg = sheetSvgs.isEmpty() ? "" : sheetSvgs.get(0);
        byte[] svgZip = svgZip(in, sheets, sheetSvgs, projectId);
        byte[] pdf = pdf(in, sheets, marks);
        return new BookResult(in, sheets, reading, valid, csv, svg, pdf, svgZip, archiveName, marks, material, instructions);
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
    private String svgSheet(BookInput in, BookSheet sheet, List<BookMark> marks) {
        int w=in.trimWidthMm(), h=in.trimHeightMm();
        double left=(in.sheetWidthMm()-2.0*w)/2.0, top=(in.sheetHeightMm()-h)/2.0;
        StringBuilder b = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(in.sheetWidthMm())
                .append("mm\" height=\"").append(in.sheetHeightMm()).append("mm\" viewBox=\"0 0 ").append(in.sheetWidthMm()).append(' ').append(in.sheetHeightMm()).append("\">\n")
                .append("<title>T09 candidate physical sheet ").append(sheet.sheet()).append("; switch front/back before printing</title>\n")
                .append("<style>#back{display:none}#back:target{display:inline}#back:target~#front{display:none}#front{display:inline}</style>\n")
                .append("<a href=\"#front\"><text x=\"2\" y=\"5\">Front</text></a><a href=\"#back\"><text x=\"24\" y=\"5\">Back</text></a>\n")
                .append(sideSvg("back", sheet.back(), in, sheet, left, top, w, h, marks))
                .append(sideSvg("front", sheet.front(), in, sheet, left, top, w, h, marks))
                .append("</svg>\n");
        return b.toString();
    }

    private String sideSvg(String side, List<Integer> slots, BookInput in, BookSheet sheet,
                           double left, double top, int trimW, int trimH, List<BookMark> marks) {
        StringBuilder b = new StringBuilder("<g id=\"").append(side).append("\" data-side=\"").append(side).append("\">\n")
                .append("<text x=\"2\" y=\"12\">Candidate ").append(in.bindingStyle()).append(" signature ")
                .append(sheet.signature()).append(" sheet ").append(sheet.sheet()).append(" side ").append(side).append("; 0=blank</text>\n")
                .append("<g fill=\"none\" stroke=\"#111\"><rect x=\"").append(fmt(left)).append("\" y=\"").append(fmt(top))
                .append("\" width=\"").append(trimW).append("\" height=\"").append(trimH).append("\"/><rect x=\"")
                .append(fmt(left+trimW)).append("\" y=\"").append(fmt(top)).append("\" width=\"").append(trimW).append("\" height=\"").append(trimH)
                .append("\"/><line data-mark=\"CENTER_FOLD\" x1=\"").append(fmt(left+trimW)).append("\" y1=\"").append(fmt(top))
                .append("\" x2=\"").append(fmt(left+trimW)).append("\" y2=\"").append(fmt(top+trimH)).append("\" stroke-dasharray=\"2 2\"/></g>\n")
                .append("<text data-slots=\"").append(side).append("\" x=\"").append(fmt(left+trimW/2.0)).append("\" y=\"").append(fmt(top+trimH/2.0))
                .append("\" text-anchor=\"middle\">").append(slots.get(0)).append(" / ").append(slots.get(1)).append("</text>\n")
                .append("<g class=\"candidate-binding-marks\" fill=\"#b21f35\">\n");
        for (BookMark mark : marks) if (mark.sheet() == sheet.sheet() && mark.side().equals(side)) {
            b.append("<circle data-mark=\"").append(mark.id()).append("\" cx=\"").append(fmt(mark.xMm())).append("\" cy=\"")
                    .append(fmt(mark.yMm())).append("\" r=\"1\"/>\n");
        }
        b.append("</g>\n")
                .append("<text x=\"2\" y=\"").append(fmt(top+trimH+8)).append("\">Candidate marks: ").append(String.join(",",sheet.marks())).append("; positions provisional</text>\n")
                .append("</g>\n");
        return b.toString();
    }

    private byte[] svgZip(BookInput in, List<BookSheet> sheets, List<String> svgs, UUID projectId) {
        StringBuilder manifest = new StringBuilder("{\"formatVersion\":1,\"studio\":\"BOOK\",\"projectId\":\"")
                .append(projectId.toString().toLowerCase(Locale.ROOT)).append("\",\"revisionVersion\":1,\"unit\":\"mm\",\"sheets\":[");
        StringBuilder zipNamePrefix = new StringBuilder("makerverse-book-").append(projectId.toString().toLowerCase(Locale.ROOT)).append("-r1-sheet-");
        for (int i=0;i<sheets.size();i++) {
            if (i>0) manifest.append(',');
            String filename=zipNamePrefix+String.format(Locale.ROOT,"%03d.svg",i+1);
            manifest.append("{\"index\":").append(i+1).append(",\"filename\":\"").append(filename)
                    .append("\",\"width\":\"").append(in.sheetWidthMm()).append("\",\"height\":\"").append(in.sheetHeightMm())
                    .append("\",\"unit\":\"mm\"}");
        }
        manifest.append("]}");
        try {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try (ZipOutputStream zip=new ZipOutputStream(bytes,StandardCharsets.UTF_8)) {
                zip.setLevel(9);
                for (int i=0;i<svgs.size();i++) {
                    String name=zipNamePrefix+String.format(Locale.ROOT,"%03d.svg",i+1);
                    ZipEntry entry=new ZipEntry(name); entry.setTime(0L); zip.putNextEntry(entry);
                    zip.write(svgs.get(i).getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
                }
                ZipEntry entry=new ZipEntry("manifest.json"); entry.setTime(0L); zip.putNextEntry(entry);
                zip.write(manifest.toString().getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
            }
            return bytes.toByteArray();
        } catch (IOException impossible) { throw new IllegalStateException("in-memory SVG ZIP generation failed",impossible); }
    }

    private static String fmt(double n) { return String.format(Locale.ROOT,"%.3f",Math.abs(n)<0.0005?0:n); }
    private static int pageOrBlank(int page,int pageCount){return page>pageCount?0:page;}
    private byte[] pdf(BookInput in, List<BookSheet> sheets, List<BookMark> marks) {
        // A printed physical sheet has two press sides. Emit both as separate PDF pages;
        // the trim and sheet dimensions remain candidate millimetre inputs.
        double trimW=in.trimWidthMm()*PT_PER_MM, trimH=in.trimHeightMm()*PT_PER_MM;
        double sheetW=in.sheetWidthMm()*PT_PER_MM, sheetH=in.sheetHeightMm()*PT_PER_MM;
        double left=(in.sheetWidthMm()-2.0*in.trimWidthMm())/2.0*PT_PER_MM;
        double bottom=(in.sheetHeightMm()-in.trimHeightMm())/2.0*PT_PER_MM;
        List<String> streams = new ArrayList<>();
        for (BookSheet sheet : sheets) for (String side : List.of("front", "back")) {
            List<Integer> slots = side.equals("front") ? sheet.front() : sheet.back();
            StringBuilder commands=new StringBuilder("% T09 candidate binding=").append(in.bindingStyle())
                    .append(" signature=").append(sheet.signature()).append(" sheet=").append(sheet.sheet())
                    .append(" side=").append(side).append(" marks=")
                    .append(pdfText(String.join("|",sheet.marks()))).append("; positions remain provisional\n")
                    .append("q\n0.6 w ").append(n(left)).append(' ').append(n(bottom)).append(' ').append(n(trimW)).append(' ').append(n(trimH)).append(" re S ")
                    .append(n(left+trimW)).append(' ').append(n(bottom)).append(' ').append(n(trimW)).append(' ').append(n(trimH)).append(" re S\n")
                    .append(n(left+trimW)).append(' ').append(n(bottom)).append(" m ").append(n(left+trimW)).append(' ').append(n(bottom+trimH)).append(" l S\nQ\n")
                    .append("BT /F1 10 Tf ").append(n(left+trimW/2-4)).append(' ').append(n(bottom+trimH/2)).append(" Td (")
                    .append(slots.get(0)).append(" / ").append(slots.get(1)).append(") Tj ET\n");
            for (BookMark mark : marks) if (mark.sheet() == sheet.sheet() && mark.side().equals(side)) {
                double mx=mark.xMm()*PT_PER_MM, my=(in.sheetHeightMm()-mark.yMm())*PT_PER_MM;
                commands.append("0.72 0.12 0.2 rg ").append(n(mx-1)).append(' ').append(n(my-1)).append(" 2 2 re f % candidate-mark=")
                        .append(mark.id()).append("\n");
            }
            streams.add(commands.toString());
        }
        int pageCount=streams.size();
        String kids=java.util.stream.IntStream.range(0,pageCount).mapToObj(i->(4+i*2)+" 0 R").collect(java.util.stream.Collectors.joining(" "));
        List<String> objs = new ArrayList<>();
        objs.add("<< /Type /Catalog /Pages 2 0 R >>");
        objs.add("<< /Type /Pages /Kids ["+kids+"] /Count "+pageCount+" >>");
        objs.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        for (String stream : streams) {
            int pageId=4+objs.size()-3, contentId=pageId+1;
            objs.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "+n(sheetW)+" "+n(sheetH)+"] /Resources << /Font << /F1 3 0 R >> >> /Contents "+contentId+" 0 R >>");
            objs.add("<< /Length "+stream.getBytes(StandardCharsets.US_ASCII).length+" >>\nstream\n"+stream+"\nendstream");
        }
        StringBuilder out = new StringBuilder("%PDF-1.4\n"); List<Integer> offsets = new ArrayList<>();
        for(int i=0;i<objs.size();i++){ offsets.add(out.toString().getBytes(StandardCharsets.US_ASCII).length); out.append(i+1).append(" 0 obj\n").append(objs.get(i)).append("\nendobj\n"); }
        int xref=out.toString().getBytes(StandardCharsets.US_ASCII).length; out.append("xref\n0 ").append(objs.size()+1).append("\n0000000000 65535 f \n");
        for(int offset:offsets) out.append(String.format(Locale.ROOT,"%010d 00000 n \n",offset));
        out.append("trailer\n<< /Size ").append(objs.size()+1).append(" /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        return out.toString().getBytes(StandardCharsets.US_ASCII);
    }

    private static List<BookMark> candidateMarks(BookInput in, List<BookSheet> sheets) {
        List<BookMark> out=new ArrayList<>();
        double x=(in.sheetWidthMm()-2.0*in.trimWidthMm())/2.0+in.trimWidthMm();
        double top=(in.sheetHeightMm()-in.trimHeightMm())/2.0;
        double[] positions=in.bindingStyle()==BindingStyle.SADDLE_STITCH?new double[]{1.0/3,2.0/3}:new double[]{1.0/4,1.0/2,3.0/4};
        String prefix=in.bindingStyle()==BindingStyle.SADDLE_STITCH?"STAPLE":"SEWING_HOLE";
        for(BookSheet sheet:sheets) for(String side:List.of("front","back")) for(int i=0;i<positions.length;i++)
            out.add(new BookMark(sheet.sheet(),side,"S"+sheet.sheet()+"-"+prefix+"-"+(i+1),x,top+positions[i]*in.trimHeightMm()));
        return List.copyOf(out);
    }

    private static BookMaterialEstimate candidateMaterials(BookInput in, List<BookSheet> sheets, int signatures) {
        // Synthetic 80 gsm / 0.10 mm stock and simple geometry formulas are for feasibility only.
        double gsm=80.0, thickness=0.10;
        double bodyMass=sheets.size()*in.sheetWidthMm()*in.sheetHeightMm()*gsm/1_000_000.0;
        double spine=(in.pageCount()/2.0)*thickness;
        double coverWidth=2.0*in.trimWidthMm()+spine;
        double coverMass=coverWidth*in.trimHeightMm()*gsm/1_000_000.0;
        int staples=in.bindingStyle()==BindingStyle.SADDLE_STITCH?2*signatures:0;
        double thread=in.bindingStyle()==BindingStyle.PAMPHLET_STITCH
                ? signatures*(2.0*in.trimHeightMm()+2.0*in.trimWidthMm()+2.0*spine) : 0.0;
        return new BookMaterialEstimate("T09-CANDIDATE-80GSM-0.10MM; geometric formulas only",sheets.size(),gsm,thickness,
                bodyMass,spine,coverWidth,in.trimHeightMm(),coverMass,staples,thread);
    }

    private static List<String> candidateInstructions(BookInput in) {
        List<String> out=new ArrayList<>();
        out.add("Print each listed sheet front and back at 100% using the candidate sheet dimensions.");
        out.add("Keep sheets in signature and sheet order, then fold each sheet at the marked center fold.");
        if(in.bindingStyle()==BindingStyle.SADDLE_STITCH)
            out.add("Candidate saddle path: align the two staple marks on the center fold for each signature.");
        else out.add("Candidate pamphlet path: punch the three marked spine holes and use the estimated thread length per signature.");
        out.add("Trim, stock, mark and binding assumptions are feasibility candidates, not physical instructions or approved product rules.");
        return List.copyOf(out);
    }
    private static String pdfText(String value){return value.replace("\\","\\\\").replace("(","\\(").replace(")","\\)");}
    private static String n(double value){return String.format(Locale.ROOT,"%.4f",Math.abs(value)<0.00005?0:value);}
}
