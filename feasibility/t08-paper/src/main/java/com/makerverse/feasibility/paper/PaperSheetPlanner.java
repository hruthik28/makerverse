package com.makerverse.feasibility.paper;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Deterministic single-sheet feasibility export planner; no multi-sheet join rule is inferred. */
public final class PaperSheetPlanner {
    private static final double PT_PER_MM = 72.0 / 25.4;

    public PaperSheetPlan plan(PaperResult net, PaperSheetSpec sheet, UUID projectId, int revisionVersion) {
        Objects.requireNonNull(net); Objects.requireNonNull(sheet); Objects.requireNonNull(projectId);
        if (revisionVersion < 1) throw new IllegalArgumentException("revisionVersion must be positive");
        var findings = new ArrayList<PaperFinding>();
        double printableWidth = sheet.widthMm() - sheet.leftMm() - sheet.rightMm();
        double printableHeight = sheet.heightMm() - sheet.topMm() - sheet.bottomMm();
        if (printableWidth <= 0 || printableHeight <= 0) {
            findings.add(new PaperFinding("ZERO_PRINTABLE_AREA", "ERROR", null));
            return blocked(findings, bounds(net, 0));
        }
        if (!net.connected() || net.hasOverlaps()) {
            findings.add(new PaperFinding("NET_INVALID", "ERROR", null));
            return blocked(findings, bounds(net, 0));
        }
        if (net.hasTabCollisions()) {
            findings.add(new PaperFinding("TAB_OVERLAP", "ERROR", null));
            return blocked(findings, bounds(net, 0));
        }

        int rotation = fits(net, printableWidth, printableHeight, 0) ? 0
                : fits(net, printableWidth, printableHeight, 90) ? 90 : -1;
        if (rotation < 0) {
            findings.add(new PaperFinding("LAYOUT_DOES_NOT_FIT", "ERROR", null));
            return blocked(findings, bounds(net, 0));
        }
        PaperBounds content = bounds(net, rotation);
        double offsetX = sheet.leftMm() + (printableWidth - content.widthMm()) / 2.0 - content.minX();
        double offsetY = sheet.bottomMm() + (printableHeight - content.heightMm()) / 2.0 - content.minY();
        var instructions = instructions(net.folds());
        String svg = renderSvg(net, sheet, rotation, offsetX, offsetY);
        byte[] pdf = renderPdf(net, sheet, rotation, offsetX, offsetY);
        String archiveName = "makerverse-paper-" + projectId.toString().toLowerCase(Locale.ROOT)
                + "-r" + revisionVersion + ".zip";
        String svgName = "makerverse-paper-" + projectId.toString().toLowerCase(Locale.ROOT)
                + "-r" + revisionVersion + "-sheet-001.svg";
        byte[] zip = svgZip(archiveName, svgName, svg, sheet, projectId, revisionVersion);
        return new PaperSheetPlan("READY", findings, content, instructions, svg, pdf, zip, archiveName, rotation);
    }

    private static PaperSheetPlan blocked(List<PaperFinding> findings, PaperBounds bounds) {
        return new PaperSheetPlan("BLOCKED", findings, bounds, List.of(), null, null, null, null, 0);
    }

    private static boolean fits(PaperResult net, double width, double height, int rotation) {
        PaperBounds bounds = bounds(net, rotation);
        return bounds.widthMm() <= width && bounds.heightMm() <= height;
    }

    private static PaperBounds bounds(PaperResult net, int rotation) {
        double minX = Double.POSITIVE_INFINITY, minY = minX;
        double maxX = Double.NEGATIVE_INFINITY, maxY = maxX;
        for (var p : points(net)) {
            PaperPoint r = rotate(p, rotation);
            minX = Math.min(minX, r.x()); minY = Math.min(minY, r.y());
            maxX = Math.max(maxX, r.x()); maxY = Math.max(maxY, r.y());
        }
        return new PaperBounds(minX, minY, maxX - minX, maxY - minY);
    }

    private static List<PaperPoint> points(PaperResult net) {
        var out = new ArrayList<PaperPoint>();
        net.faces().forEach(f -> out.addAll(f.points()));
        net.tabs().forEach(t -> out.addAll(t.polygon()));
        return out;
    }

    private static PaperPoint rotate(PaperPoint p, int rotation) {
        return rotation == 90 ? new PaperPoint(-p.y(), p.x()) : p;
    }

    private static PaperPoint point(PaperPoint p, int rotation, double dx, double dy) {
        PaperPoint r = rotate(p, rotation);
        return new PaperPoint(r.x() + dx, r.y() + dy);
    }

    private static List<PaperInstruction> instructions(List<PaperFold> folds) {
        var out = new ArrayList<PaperInstruction>();
        for (int i = 0; i < folds.size(); i++) {
            PaperFold f = folds.get(i);
            out.add(new PaperInstruction(i + 1,
                    "Join face " + f.faceA() + " edge " + f.edgeA() + " to face " + f.faceB() + " edge " + f.edgeB() + ".",
                    List.of(f.faceA(), f.faceB())));
        }
        return List.copyOf(out);
    }

    private static String renderSvg(PaperResult net, PaperSheetSpec sheet, int rotation, double dx, double dy) {
        StringBuilder s = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"")
                .append(decimal(sheet.widthMm())).append("mm\" height=\"").append(decimal(sheet.heightMm()))
                .append("mm\" viewBox=\"0 0 ").append(decimal(sheet.widthMm())).append(' ').append(decimal(sheet.heightMm())).append("\">\n")
                .append("<g class=\"candidate-faces\" fill=\"none\" stroke=\"#111\" stroke-width=\"0.25\">\n");
        for (var face : net.faces()) {
            s.append("<polygon data-face=\"").append(xml(face.id())).append("\" points=\"");
            for (var p : face.points()) { var q = point(p, rotation, dx, dy); s.append(fmt(q.x())).append(',').append(fmt(sheet.heightMm()-q.y())).append(' '); }
            s.append("\"/>\n");
        }
        s.append("</g><g class=\"candidate-folds\" fill=\"none\" stroke=\"#176b5d\" stroke-dasharray=\"2 1\">\n");
        Map<String,PaperFace> byId = new HashMap<>(); net.faces().forEach(f -> byId.put(f.id(), f));
        for (var fold : net.folds()) {
            var e = PaperGenerator.edge(byId.get(fold.faceA()), fold.edgeA());
            var a = point(e[0], rotation, dx, dy); var b = point(e[1], rotation, dx, dy);
            s.append("<line data-fold=\"").append(xml(fold.faceA()+":"+fold.edgeA()+":"+fold.faceB()+":"+fold.edgeB()))
                    .append("\" x1=\"").append(fmt(a.x())).append("\" y1=\"").append(fmt(sheet.heightMm()-a.y()))
                    .append("\" x2=\"").append(fmt(b.x())).append("\" y2=\"").append(fmt(sheet.heightMm()-b.y())).append("\"/>\n");
        }
        s.append("</g><g class=\"candidate-tabs\" fill=\"#d9e8ff\" stroke=\"#245\">\n");
        for (var tab : net.tabs()) {
            s.append("<polygon data-tab=\"").append(xml(tab.faceId()+":"+tab.edgeId())).append("\" points=\"");
            for (var p : tab.polygon()) { var q = point(p, rotation, dx, dy); s.append(fmt(q.x())).append(',').append(fmt(sheet.heightMm()-q.y())).append(' '); }
            s.append("\"/>\n");
        }
        return s.append("</g></svg>\n").toString();
    }

    private static byte[] renderPdf(PaperResult net, PaperSheetSpec sheet, int rotation, double dx, double dy) {
        StringBuilder c = new StringBuilder("q\n0.35 w\n");
        for (var face : net.faces()) { path(c, face.points(), rotation, dx, dy); c.append("S\n"); }
        Map<String,PaperFace> byId = new HashMap<>(); net.faces().forEach(f -> byId.put(f.id(), f));
        c.append("0.1 0.42 0.36 RG\n[2 1] 0 d\n");
        for (var fold : net.folds()) {
            var e = PaperGenerator.edge(byId.get(fold.faceA()), fold.edgeA());
            var a = point(e[0], rotation, dx, dy); var b = point(e[1], rotation, dx, dy);
            c.append(fmt(pt(a.x()))).append(' ').append(fmt(pt(a.y()))).append(" m ")
                    .append(fmt(pt(b.x()))).append(' ').append(fmt(pt(b.y()))).append(" l S\n");
        }
        c.append("[] 0 d\n0.82 0.9 1 rg\n");
        for (var tab : net.tabs()) { path(c, tab.polygon(), rotation, dx, dy); c.append("f\n"); }
        c.append("Q\n% experimental-paper-sheet=1 scale=1mm-to-1mm rotation=").append(rotation).append("\n");
        String stream = c.toString();
        double width = pt(sheet.widthMm()), height = pt(sheet.heightMm());
        List<String> objects = List.of("<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + fmt(width) + " " + fmt(height) + "] /Resources << >> /Contents 4 0 R >>",
                "<< /Length " + stream.getBytes(StandardCharsets.US_ASCII).length + " >>\nstream\n" + stream + "endstream");
        var out = new ByteArrayOutputStream(); write(out, "%PDF-1.4\n%FEASIBILITY\n"); int[] offsets = new int[objects.size()+1];
        for (int i=0;i<objects.size();i++) { offsets[i+1]=out.size(); write(out,(i+1)+" 0 obj\n"+objects.get(i)+"\nendobj\n"); }
        int xref=out.size(); write(out,"xref\n0 "+offsets.length+"\n0000000000 65535 f \n");
        for(int i=1;i<offsets.length;i++) write(out,String.format(Locale.ROOT,"%010d 00000 n \n",offsets[i]));
        write(out,"trailer\n<< /Size "+offsets.length+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF\n"); return out.toByteArray();
    }

    private static void path(StringBuilder c, List<PaperPoint> points, int rotation, double dx, double dy) {
        for(int i=0;i<points.size();i++) { var p=point(points.get(i),rotation,dx,dy); c.append(fmt(pt(p.x()))).append(' ').append(fmt(pt(p.y()))).append(i==0?" m\n":" l\n"); }
        c.append("h\n");
    }

    private static byte[] svgZip(String archiveName, String svgName, String svg, PaperSheetSpec sheet,
                                 UUID projectId, int revisionVersion) {
        String width = decimal(sheet.widthMm()), height = decimal(sheet.heightMm());
        String manifest = "{\"formatVersion\":1,\"studio\":\"PAPER\",\"projectId\":\""+projectId.toString().toLowerCase(Locale.ROOT)
                +"\",\"revisionVersion\":"+revisionVersion+",\"unit\":\"mm\",\"sheets\":[{\"index\":1,\"filename\":\""+svgName
                +"\",\"width\":\""+width+"\",\"height\":\""+height+"\",\"unit\":\"mm\"}]}";
        try {
            var bytes = new ByteArrayOutputStream();
            try (var zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
                put(zip, svgName, svg.getBytes(StandardCharsets.UTF_8));
                put(zip, "manifest.json", manifest.getBytes(StandardCharsets.UTF_8));
            }
            return bytes.toByteArray();
        } catch (java.io.IOException ex) { throw new IllegalStateException("in-memory SVG archive failed", ex); }
    }
    private static void put(ZipOutputStream zip, String name, byte[] value) throws java.io.IOException {
        ZipEntry entry = new ZipEntry(name); entry.setTime(0L); zip.putNextEntry(entry); zip.write(value); zip.closeEntry();
    }
    private static String decimal(double value) { return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString(); }
    private static String fmt(double value) { return String.format(Locale.ROOT,"%.4f",Math.abs(value)<0.00005?0:value); }
    private static double pt(double mm) { return mm * PT_PER_MM; }
    private static String xml(String value) { return value.replace("&","&amp;").replace("\"","&quot;").replace("<","&lt;").replace(">","&gt;"); }
    private static void write(ByteArrayOutputStream out,String value) { out.writeBytes(value.getBytes(StandardCharsets.US_ASCII)); }
}
