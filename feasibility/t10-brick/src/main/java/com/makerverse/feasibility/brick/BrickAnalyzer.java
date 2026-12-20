package com.makerverse.feasibility.brick;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Disposable integer-grid candidate evaluator; catalogue and connection rules are synthetic. */
public final class BrickAnalyzer {
    public BrickResult analyze(BrickInput in){
        Map<String,BrickPart> parts=new TreeMap<>(); for(var p:in.catalogue())if(parts.putIfAbsent(p.id(),p)!=null)throw new IllegalArgumentException("duplicate catalogue part");
        Set<String> ids=new HashSet<>(); Map<PartColor,Integer> bom=new TreeMap<>(); Map<String,int[]> boxes=new TreeMap<>();
        for(var p:in.placements()){
            if(!ids.add(p.id()))throw new IllegalArgumentException("duplicate placement identity"); BrickPart part=parts.get(p.partId());
            if(part==null)throw new IllegalArgumentException("unknown catalogue part: "+p.partId()); if(!part.colors().contains(p.color()))throw new IllegalArgumentException("unsupported part color"); if(!part.rotations().contains(p.rotation()))throw new IllegalArgumentException("unsupported rotation");
            int sx=(p.rotation()==90||p.rotation()==270)?part.sizeY():part.sizeX(); int sy=(p.rotation()==90||p.rotation()==270)?part.sizeX():part.sizeY();
            try { boxes.put(p.id(),new int[]{p.x(),p.y(),p.z(),Math.addExact(p.x(),sx),Math.addExact(p.y(),sy),Math.addExact(p.z(),part.sizeZ())}); }
            catch (ArithmeticException overflow) { throw new IllegalArgumentException("placement bounds exceed prototype coordinate range", overflow); }
            bom.merge(new PartColor(p.partId(),p.color()),1,Integer::sum);
        }
        boolean collision=false; List<BrickPlacement> ps=in.placements();
        for(int i=0;i<ps.size();i++)for(int j=i+1;j<ps.size();j++)if(overlaps(boxes.get(ps.get(i).id()),boxes.get(ps.get(j).id())))collision=true;
        boolean connected=isConnected(ps,parts,boxes);
        Map<PartColor,InventoryResult> inv=new TreeMap<>(); for(var e:bom.entrySet()){InventoryValue v=in.inventory().getOrDefault(e.getKey(),InventoryValue.unknown()); InventoryState state=!v.known()?InventoryState.UNKNOWN:v.quantity()>=e.getValue()?InventoryState.SUFFICIENT:InventoryState.SHORTAGE; inv.put(e.getKey(),new InventoryResult(e.getValue(),v.known()?v.quantity():null,state));}
        Map<Integer,List<BrickPlacement>> byStage=new TreeMap<>(); for(var p:ps)byStage.computeIfAbsent(p.stage(),k->new ArrayList<>()).add(p); List<BrickStage> stages=new ArrayList<>(); byStage.forEach((n,list)->{list.sort(Comparator.comparing(BrickPlacement::id));stages.add(new BrickStage(n,list));});
        String csv=csv(ps,boxes,bom,inv,stages); byte[] pdf=pdf(in.id(),stages,parts);
        return new BrickResult(!collision&&connected,connected,collision,bom,inv,stages,csv,pdf);
    }
    private static boolean overlaps(int[]a,int[]b){return Math.min(a[3],b[3])>Math.max(a[0],b[0])&&Math.min(a[4],b[4])>Math.max(a[1],b[1])&&Math.min(a[5],b[5])>Math.max(a[2],b[2]);}
    private static boolean touches(int[]a,int[]b){boolean x=(a[3]==b[0]||b[3]==a[0])&&Math.min(a[4],b[4])>Math.max(a[1],b[1])&&Math.min(a[5],b[5])>Math.max(a[2],b[2]); boolean y=(a[4]==b[1]||b[4]==a[1])&&Math.min(a[3],b[3])>Math.max(a[0],b[0])&&Math.min(a[5],b[5])>Math.max(a[2],b[2]); boolean z=(a[5]==b[2]||b[5]==a[2])&&Math.min(a[3],b[3])>Math.max(a[0],b[0])&&Math.min(a[4],b[4])>Math.max(a[1],b[1]); return x||y||z;}
    private static boolean isConnected(List<BrickPlacement>ps,Map<String,BrickPart>parts,Map<String,int[]>boxes){if(ps.isEmpty())return false;Map<String,BrickPlacement> byId=new HashMap<>();ps.forEach(p->byId.put(p.id(),p));Set<String> seen=new HashSet<>();Deque<String>q=new ArrayDeque<>();q.add(ps.get(0).id());while(!q.isEmpty()){String id=q.remove();if(!seen.add(id))continue;BrickPlacement current=byId.get(id);String connectionClass=parts.get(current.partId()).connectionClass();for(var other:ps)if(!seen.contains(other.id())&&connectionClass.equals(parts.get(other.partId()).connectionClass())&&touches(boxes.get(id),boxes.get(other.id())))q.add(other.id());}return seen.size()==ps.size();}
    private static String csv(List<BrickPlacement>ps,Map<String,int[]>boxes,Map<PartColor,Integer>bom,Map<PartColor,InventoryResult>inventory,List<BrickStage>stages){StringBuilder b=new StringBuilder("record,id,part,color,x,y,z,rotation,stage,bounds_min_x,bounds_min_y,bounds_min_z,bounds_max_x,bounds_max_y,bounds_max_z,required,available,inventoryState\n");for(var p:ps){var box=boxes.get(p.id());b.append(csvRow("placement",p.id(),p.partId(),p.color(),p.x(),p.y(),p.z(),p.rotation(),p.stage(),box[0],box[1],box[2],box[3],box[4],box[5],"","",""));}for(var e:bom.entrySet()){var i=inventory.get(e.getKey());b.append(csvRow("bom","",e.getKey().partId(),e.getKey().color(),"","","","","","","","","","","",e.getValue(),i.available()==null?"UNKNOWN":i.available(),i.state()));}return b.toString();}
    private static String csvRow(Object... values){StringJoiner row=new StringJoiner(",");for(var value:values){String s=String.valueOf(value);if(s.contains(",")||s.contains("\"")||s.contains("\r")||s.contains("\n"))s="\""+s.replace("\"","\"\"")+"\"";row.add(s);}return row+"\n";}
    private static byte[] pdf(String id,List<BrickStage> stages,Map<String,BrickPart> catalogue){
        List<String> streams=new ArrayList<>();
        for(var stage:stages){
            int minX=Integer.MAX_VALUE,minY=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,maxY=Integer.MIN_VALUE;
            Map<String,int[]> footprints=new HashMap<>();
            for(var p:stage.placements()) {var part=catalogue.get(p.partId());int sx=(p.rotation()==90||p.rotation()==270)?part.sizeY():part.sizeX();int sy=(p.rotation()==90||p.rotation()==270)?part.sizeX():part.sizeY();footprints.put(p.id(),new int[]{sx,sy});minX=Math.min(minX,p.x());minY=Math.min(minY,p.y());maxX=Math.max(maxX,p.x()+sx);maxY=Math.max(maxY,p.y()+sy);}
            double scale=Math.min(500.0/Math.max(1,maxX-minX),700.0/Math.max(1,maxY-minY));
            var c=new StringBuilder("BT /F1 10 Tf 30 810 Td (T10 candidate ").append(pdfEscape(id)).append("; stage ").append(stage.number()).append("; scaled view only; not print scale) Tj ET\n");
            c.append("BT /F1 8 Tf 30 790 Td (Candidate grid unit scale ").append(String.format(Locale.ROOT,"%.3f",scale)).append(" pt/unit; z and rotation listed per part) Tj ET\n");
            for(var p:stage.placements()){
                int x= p.x(), y=p.y();int[] footprint=footprints.get(p.id());
                double px=45+(x-minX)*scale, py=70+(y-minY)*scale;
                c.append("0.7 w ").append(fmt(px)).append(' ').append(fmt(py)).append(' ').append(fmt(footprint[0]*scale)).append(' ').append(fmt(footprint[1]*scale)).append(" re S BT /F1 5 Tf ").append(fmt(px+1)).append(' ').append(fmt(py+scale/2)).append(" Td (").append(pdfEscape(p.id()+" "+p.partId()+" z"+p.z()+" r"+p.rotation())).append(") Tj ET\n");
            }
            streams.add(c.toString());
        }
        int pageCount=streams.size();int firstPageId=4;List<String> objects=new ArrayList<>();objects.add("<< /Type /Catalog /Pages 2 0 R >>");
        String kids=java.util.stream.IntStream.range(0,pageCount).mapToObj(i->(firstPageId+i*2)+" 0 R").collect(java.util.stream.Collectors.joining(" "));
        objects.add("<< /Type /Pages /Kids ["+kids+"] /Count "+pageCount+" >>");objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        for(var stream:streams){int pageId=firstPageId+objects.size()-3;int contentId=pageId+1;byte[] bytes=stream.getBytes(StandardCharsets.US_ASCII);objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R >> >> /Contents "+contentId+" 0 R >>");objects.add("<< /Length "+bytes.length+" >>\nstream\n"+stream+"\nendstream");}
        var out=new StringBuilder("%PDF-1.4\n%FEASIBILITY\n");List<Integer>offs=new ArrayList<>();for(int i=0;i<objects.size();i++){offs.add(out.toString().getBytes(StandardCharsets.US_ASCII).length);out.append(i+1).append(" 0 obj\n").append(objects.get(i)).append("\nendobj\n");}int xref=out.toString().getBytes(StandardCharsets.US_ASCII).length;out.append("xref\n0 ").append(objects.size()+1).append("\n0000000000 65535 f \n");for(int n:offs)out.append(String.format(Locale.ROOT,"%010d 00000 n \n",n));out.append("trailer\n<< /Size ").append(objects.size()+1).append(" /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");return out.toString().getBytes(StandardCharsets.US_ASCII);
    }
    private static String fmt(double v){return String.format(Locale.ROOT,"%.3f",v);}
    private static String pdfEscape(String s){return s.replace("\\","\\\\").replace("(","\\(").replace(")","\\)").replaceAll("[^ -~]","?");}
}
