package com.makerverse.paper;

import java.math.BigDecimal;
import java.util.List;

/** Internal experiment only. No saved-project or HTTP export contract. */
public final class PaperCanvasPreviewExport {
    private PaperCanvasPreviewExport() { }

    public static String svg(PaperCanvasDraft.Draft draft) {
        var layout = checked(draft);
        double w = draft.sheet().width()/1000d, h = draft.sheet().height()/1000d;
        var out = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"")
                .append(n(w)).append("mm\" height=\"").append(n(h)).append("mm\" viewBox=\"0 0 ")
                .append(n(w)).append(' ').append(n(h)).append("\">");
        for (var object : layout.objects()) {
            out.append("<g id=\"object-").append(object.item().id()).append("\">");
            for (var line : object.design().markings().lines()) {
                var a = object.transform(line.start()); var b = object.transform(line.end());
                out.append("<path fill=\"none\" stroke=\"").append(line.type() == PaperNetMarkings.Type.CUT ? "black" : "#176b5c")
                        .append("\" stroke-width=\"0.25\"");
                if (line.type() == PaperNetMarkings.Type.FOLD) out.append(" stroke-dasharray=\"2 1\"");
                out.append(" d=\"M ").append(n(a.x())).append(' ').append(n(a.y())).append(" L ")
                        .append(n(b.x())).append(' ').append(n(b.y())).append("\"/>");
            }
            for (var pixel : pixels(object)) {
                out.append("<path fill=\"black\" d=\"");
                for (int i=0; i<pixel.size(); i++) {
                    var p = pixel.get(i); out.append(i == 0 ? "M " : " L ").append(n(p.x())).append(' ').append(n(p.y()));
                }
                out.append(" Z\"/>");
            }
            out.append("</g>");
        }
        return out.append("</svg>").toString();
    }

    public static byte[] pdf(PaperCanvasDraft.Draft draft) {
        var layout = checked(draft);
        double w = draft.sheet().width()/1000d, h = draft.sheet().height()/1000d;
        var out = new StringBuilder("q\n0.708661417 w\n");
        for (var object : layout.objects()) {
            for (var line : object.design().markings().lines()) {
                boolean fold = line.type() == PaperNetMarkings.Type.FOLD;
                out.append(fold ? "0.09 0.42 0.36 RG\n[5.66929134 2.83464567] 0 d\n" : "0 G\n[] 0 d\n");
                var a = object.transform(line.start()); var b = object.transform(line.end());
                point(out, a, h); out.append(" m "); point(out, b, h); out.append(" l S\n");
            }
            out.append("0 g\n");
            for (var pixel : pixels(object)) {
                for (int i=0; i<pixel.size(); i++) {
                    point(out, pixel.get(i), h); out.append(i == 0 ? " m " : " l ");
                }
                out.append("h f\n");
            }
        }
        out.append("Q\n");
        return PaperPdfExport.pdf(BigDecimal.valueOf(w), BigDecimal.valueOf(h), out.toString());
    }

    private static List<List<PaperNetGenerator.Point>> pixels(PaperCanvasDraft.Projected object) {
        return PaperDesignDerivation.panelLabels(object.design().net()).stream().flatMap(label -> label.pixels().stream())
                .map(p -> List.of(new PaperNetGenerator.Point(p.x(), p.y()),
                        new PaperNetGenerator.Point(p.x()+p.size(), p.y()),
                        new PaperNetGenerator.Point(p.x()+p.size(), p.y()+p.size()),
                        new PaperNetGenerator.Point(p.x(), p.y()+p.size())).stream().map(object::transform).toList()).toList();
    }
    private static void point(StringBuilder out, PaperNetGenerator.Point p, double height) {
        out.append(n(p.x()*72/25.4)).append(' ').append(n((height-p.y())*72/25.4));
    }
    private static String n(double value) { return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString(); }
    private static PaperCanvasDraft.Layout checked(PaperCanvasDraft.Draft draft) {
        var layout = PaperCanvasDraft.assess(draft);
        if (!layout.fits()) throw new IllegalArgumentException("Canvas contains overlapping or out-of-sheet objects");
        return layout;
    }
}
