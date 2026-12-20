package com.makerverse.feasibility.paper;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Candidate 1:1-mm PDF output. It is not a printer/driver or physical-scale certification. */
final class PdfNetRenderer {
    private static final double PT_PER_MM = 72.0 / 25.4;
    private PdfNetRenderer() { }

    static byte[] render(PaperInput input,List<PaperFace> faces,List<PaperFold> folds,List<PaperTab> tabs) {
        double minX=Double.POSITIVE_INFINITY,minY=minX,maxX=Double.NEGATIVE_INFINITY,maxY=maxX;
        for(var face:faces){var b=PaperGenerator.bounds(face);minX=Math.min(minX,b[0]);minY=Math.min(minY,b[1]);maxX=Math.max(maxX,b[2]);maxY=Math.max(maxY,b[3]);}
        for(var tab:tabs)for(var p:tab.polygon()){minX=Math.min(minX,p.x());minY=Math.min(minY,p.y());maxX=Math.max(maxX,p.x());maxY=Math.max(maxY,p.y());}
        var c=new StringBuilder("q\n").append(n(PT_PER_MM)).append(" 0 0 ").append(n(PT_PER_MM)).append(' ').append(n((20-minX)*PT_PER_MM)).append(' ').append(n((20-minY)*PT_PER_MM)).append(" cm\n0.45 w\n");
        for(var face:faces){path(c,face.points());c.append("S\n");var b=PaperGenerator.bounds(face);c.append("BT /F1 3 Tf ").append(n((b[0]+b[2])/2)).append(' ').append(n((b[1]+b[3])/2)).append(" Td (").append(escape(face.id())).append(") Tj ET\n");}
        Map<String,PaperFace> byId=new HashMap<>();faces.forEach(f->byId.put(f.id(),f));
        c.append("0.1 0.42 0.36 RG\n[2 1] 0 d\n");
        for(var fold:folds){var e=PaperGenerator.edge(byId.get(fold.faceA()),fold.edgeA());c.append(n(e[0].x())).append(' ').append(n(e[0].y())).append(" m ").append(n(e[1].x())).append(' ').append(n(e[1].y())).append(" l S\n");}
        c.append("[] 0 d\n0.82 0.9 1 rg\n");
        for(var tab:tabs){path(c,tab.polygon());c.append("f\n% TAB ").append(escape(tab.faceId()+":"+tab.edgeId())).append(" depthMm=candidate-").append(n(tab.candidateDepthMm())).append('\n');}
        c.append("Q\n% experimental fixture=").append(escape(input.id())).append(" folds=").append(folds.size()).append(" tabs=").append(tabs.size()).append(" scale=1mm-to-1mm\n");
        byte[] stream=c.toString().getBytes(StandardCharsets.US_ASCII);
        double pageW=(maxX-minX+40)*PT_PER_MM,pageH=(maxY-minY+40)*PT_PER_MM;
        var objects=List.of("<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "+n(pageW)+" "+n(pageH)+"] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
                "<< /Length "+stream.length+" >>\nstream\n"+c+"endstream");
        var out=new ByteArrayOutputStream(); write(out,"%PDF-1.4\n%FEASIBILITY\n"); int[] offsets=new int[objects.size()+1];
        for(int i=0;i<objects.size();i++){offsets[i+1]=out.size();write(out,(i+1)+" 0 obj\n"+objects.get(i)+"\nendobj\n");}
        int xref=out.size();write(out,"xref\n0 "+offsets.length+"\n0000000000 65535 f \n");
        for(int i=1;i<offsets.length;i++)write(out,String.format(Locale.ROOT,"%010d 00000 n \n",offsets[i]));
        write(out,"trailer\n<< /Size "+offsets.length+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF\n"); return out.toByteArray();
    }
    private static void path(StringBuilder c,List<PaperPoint> ps){for(int i=0;i<ps.size();i++){var p=ps.get(i);c.append(n(p.x())).append(' ').append(n(p.y())).append(i==0?" m\n":" l\n");}c.append("h\n");}
    private static String n(double v){return String.format(Locale.ROOT,"%.4f",Math.abs(v)<0.00005?0:v);}
    private static String escape(String s){return s.replace("\\","\\\\").replace("(","\\(").replace(")","\\)").replaceAll("[^ -~]","?");}
    private static void write(ByteArrayOutputStream out,String s){out.writeBytes(s.getBytes(StandardCharsets.US_ASCII));}
}
