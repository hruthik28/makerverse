package com.makerverse.feasibility.paper;

import java.util.*;

/** Disposable geometry/net probe. Candidate tab depth and planar net conventions are not product policy. */
public final class PaperGenerator {
    private static final double EPSILON = 1e-8;
    private static final double CANDIDATE_TAB_DEPTH_MM = 8.0;

    public PaperResult generate(PaperInput input) {
        requirePositiveFinite(input.xMm(), "xMm");
        switch (input.family()) {
            case CUBE, CUBOID, TRIANGULAR_PRISM -> { requirePositiveFinite(input.yMm(), "yMm"); requirePositiveFinite(input.zMm(), "zMm"); }
            case SQUARE_PYRAMID -> requirePositiveFinite(input.zMm(), "zMm");
        }
        if (input.family() == PaperFamily.CUBE && Math.abs(input.xMm()-input.yMm()) > EPSILON ||
            input.family() == PaperFamily.CUBE && Math.abs(input.xMm()-input.zMm()) > EPSILON) {
            throw new IllegalArgumentException("Cube candidate fixture requires equal side dimensions");
        }

        var layout = switch (input.family()) {
            case CUBE, CUBOID -> box(input.xMm(), input.yMm(), input.zMm());
            case TRIANGULAR_PRISM -> triangularPrism(input.xMm(), input.yMm(), input.zMm());
            case SQUARE_PYRAMID -> squarePyramid(input.xMm(), input.zMm());
        };
        var tabs = boundaryTabs(layout.faces, layout.folds);
        boolean overlaps = hasOverlaps(layout.faces);
        boolean connected = isConnectedNet(layout.faces, layout.folds);
        boolean foldsCoincide = foldEdgesCoincide(layout.faces, layout.folds);
        boolean tabCollisions = hasTabCollisions(layout.faces, tabs);
        if (overlaps) throw new IllegalStateException("Generated candidate net contains overlapping face interiors");
        if (!connected) throw new IllegalStateException("Generated face adjacency is disconnected");
        if (!foldsCoincide) throw new IllegalStateException("Generated candidate fold edges do not coincide geometrically: "+foldMismatch(layout.faces,layout.folds));
        var svg = renderSvg(input, layout.faces, layout.folds, tabs);
        var pdf = PdfNetRenderer.render(input, layout.faces, layout.folds, tabs);
        return new PaperResult(input, layout.faces, layout.folds, tabs, connected, overlaps, tabCollisions, svg, pdf,
                List.of("Unfolding topology is a fixed candidate tree, not a general net search.",
                        "Tabs use a candidate 8 mm depth; tab collision screening is reported separately and no approved stock/sheet profile or physical validation is included.",
                        "PDF geometry uses candidate 1:1 mm user-space output; printer/driver scaling and printable-area fit are not verified.",
                        "Triangle dimensions use x=prism length, y=base width, z=triangle altitude; pyramid uses x=base side, z=height."));
    }

    private static Net box(double x, double y, double z) {
        var f = new ArrayList<PaperFace>(); var e = new ArrayList<PaperFold>();
        add(f,"front",rect(0,0,x,z)); add(f,"right",rect(x,0,y,z)); add(f,"back",rect(x+y,0,x,z)); add(f,"left",rect(2*x+y,0,y,z));
        add(f,"top",rect(0,z,x,y)); add(f,"bottom",rect(0,-y,x,y));
        e.add(new PaperFold("front","E","right","W")); e.add(new PaperFold("right","E","back","W"));
        e.add(new PaperFold("back","E","left","W")); e.add(new PaperFold("top","S","front","N"));
        e.add(new PaperFold("bottom","N","front","S"));
        return new Net(f,e);
    }

    private static Net triangularPrism(double length, double base, double altitude) {
        double side = Math.hypot(base/2.0, altitude); var f = new ArrayList<PaperFace>(); var e = new ArrayList<PaperFold>();
        add(f,"side-base",rect(0,0,base,length)); add(f,"side-right",rect(base,0,side,length)); add(f,"side-left",rect(base+side,0,side,length));
        add(f,"end-a",polygon(new PaperPoint(0,0),new PaperPoint(base,0),new PaperPoint(base/2,-altitude)));
        add(f,"end-b",polygon(new PaperPoint(base+2*side,length),new PaperPoint(base+side,length),new PaperPoint(base+1.5*side,length+altitude)));
        e.add(new PaperFold("side-base","E","side-right","W")); e.add(new PaperFold("side-right","E","side-left","W"));
        e.add(new PaperFold("end-a","A","side-base","S")); e.add(new PaperFold("end-b","A","side-left","N"));
        return new Net(f,e);
    }

    private static Net squarePyramid(double base, double height) {
        double slant = Math.hypot(height, base/2.0); var f = new ArrayList<PaperFace>(); var e = new ArrayList<PaperFold>();
        add(f,"base",rect(0,0,base,base));
        add(f,"north",polygon(new PaperPoint(0,base),new PaperPoint(base,base),new PaperPoint(base/2,base+slant)));
        add(f,"south",polygon(new PaperPoint(0,0),new PaperPoint(base,0),new PaperPoint(base/2,-slant)));
        add(f,"west",polygon(new PaperPoint(0,0),new PaperPoint(0,base),new PaperPoint(-slant,base/2)));
        add(f,"east",polygon(new PaperPoint(base,0),new PaperPoint(base,base),new PaperPoint(base+slant,base/2)));
        e.add(new PaperFold("base","N","north","A")); e.add(new PaperFold("base","S","south","A"));
        e.add(new PaperFold("base","W","west","A")); e.add(new PaperFold("base","E","east","A"));
        return new Net(f,e);
    }

    private static List<PaperTab> boundaryTabs(List<PaperFace> faces, List<PaperFold> folds) {
        var folded = new HashSet<String>();
        for (var fold : folds) { folded.add(fold.faceA()+":"+fold.edgeA()); folded.add(fold.faceB()+":"+fold.edgeB()); }
        var tabs = new ArrayList<PaperTab>();
        for (var face : faces) for (int i=0;i<face.points().size();i++) {
            String edge = edgeName(face.points().size(), i);
            if (!folded.contains(face.id()+":"+edge)) {
                var a=face.points().get(i); var b=face.points().get((i+1)%face.points().size());
                double dx=b.x()-a.x(), dy=b.y()-a.y(), length=Math.hypot(dx,dy);
                double area=0; for(int j=0;j<face.points().size();j++){var p=face.points().get(j);var q=face.points().get((j+1)%face.points().size());area+=p.x()*q.y()-q.x()*p.y();}
                double winding=area>=0?1:-1; double nx=winding*dy/length, ny=-winding*dx/length;
                double inset=Math.min(CANDIDATE_TAB_DEPTH_MM,length/3.0), ux=dx/length, uy=dy/length;
                tabs.add(new PaperTab(face.id(),edge,length,CANDIDATE_TAB_DEPTH_MM,List.of(a,b,
                        new PaperPoint(b.x()+nx*CANDIDATE_TAB_DEPTH_MM-ux*inset,b.y()+ny*CANDIDATE_TAB_DEPTH_MM-uy*inset),
                        new PaperPoint(a.x()+nx*CANDIDATE_TAB_DEPTH_MM+ux*inset,a.y()+ny*CANDIDATE_TAB_DEPTH_MM+uy*inset))));
            }
        }
        return tabs;
    }

    private static String edgeName(int count,int i) { return count==4 ? List.of("S","E","N","W").get(i) : List.of("A","B","C").get(i); }
    static boolean isConnectedNet(List<PaperFace> faces,List<PaperFold> folds) {
        if (faces.isEmpty()) return false;
        var seen=new HashSet<String>(); var queue=new ArrayDeque<String>(); queue.add(faces.get(0).id());
        while(!queue.isEmpty()){var id=queue.remove(); if(!seen.add(id))continue; for(var e:folds){if(e.faceA().equals(id))queue.add(e.faceB()); if(e.faceB().equals(id))queue.add(e.faceA());}}
        return seen.size()==faces.size() && folds.size()==faces.size()-1;
    }
    static boolean hasOverlaps(List<PaperFace> faces) {
        for(int i=0;i<faces.size();i++) for(int j=i+1;j<faces.size();j++) {
            var a=bounds(faces.get(i));var b=bounds(faces.get(j));
            if(Math.min(a[2],b[2])-Math.max(a[0],b[0])>EPSILON && Math.min(a[3],b[3])-Math.max(a[1],b[1])>EPSILON
                    && polygonsOverlap(faces.get(i).points(), faces.get(j).points())) return true;
        }
        return false;
    }
    static boolean polygonsOverlap(List<PaperPoint> a, List<PaperPoint> b) {
        // Convex-polygon separating-axis test. Boundary contact is permitted; only positive-area overlap fails.
        return !hasSeparatingAxis(a,b) && !hasSeparatingAxis(b,a);
    }
    static boolean hasTabCollisions(List<PaperFace> faces,List<PaperTab> tabs){
        for(int i=0;i<tabs.size();i++){
            var a=tabs.get(i);
            for(int j=i+1;j<tabs.size();j++)if(polygonsOverlap(a.polygon(),tabs.get(j).polygon()))return true;
            for(var face:faces)if(!face.id().equals(a.faceId())&&polygonsOverlap(a.polygon(),face.points()))return true;
        }
        return false;
    }
    private static boolean hasSeparatingAxis(List<PaperPoint> axesFrom, List<PaperPoint> other) {
        for (int i=0;i<axesFrom.size();i++) {
            PaperPoint p=axesFrom.get(i), q=axesFrom.get((i+1)%axesFrom.size());
            double ax=-(q.y()-p.y()), ay=q.x()-p.x();
            double amin=Double.POSITIVE_INFINITY, amax=Double.NEGATIVE_INFINITY;
            double bmin=Double.POSITIVE_INFINITY, bmax=Double.NEGATIVE_INFINITY;
            for(var v:axesFrom){double d=v.x()*ax+v.y()*ay;amin=Math.min(amin,d);amax=Math.max(amax,d);}
            for(var v:other){double d=v.x()*ax+v.y()*ay;bmin=Math.min(bmin,d);bmax=Math.max(bmax,d);}
            if (Math.min(amax,bmax)-Math.max(amin,bmin)<=EPSILON*Math.hypot(ax,ay)) return true;
        }
        return false;
    }
    static boolean foldEdgesCoincide(List<PaperFace> faces, List<PaperFold> folds) {
        Map<String,PaperFace> byId=new HashMap<>(); faces.forEach(f->byId.put(f.id(),f));
        for(var fold:folds){
            var a=byId.get(fold.faceA()); var b=byId.get(fold.faceB());
            if(a==null||b==null)return false;
            var ea=edge(a,fold.edgeA()); var eb=edge(b,fold.edgeB());
            if(ea==null||eb==null||Math.abs(distance(ea[0],ea[1])-distance(eb[0],eb[1]))>EPSILON)return false;
            if(!((samePoint(ea[0],eb[0])&&samePoint(ea[1],eb[1]))||(samePoint(ea[0],eb[1])&&samePoint(ea[1],eb[0]))))return false;
        }
        return true;
    }
    private static String foldMismatch(List<PaperFace> faces,List<PaperFold> folds){Map<String,PaperFace> m=new HashMap<>();faces.forEach(f->m.put(f.id(),f));for(var f:folds){var a=edge(m.get(f.faceA()),f.edgeA());var b=edge(m.get(f.faceB()),f.edgeB());if(a==null||b==null)return f.toString();if(!((samePoint(a[0],b[0])&&samePoint(a[1],b[1]))||(samePoint(a[0],b[1])&&samePoint(a[1],b[0]))))return f+" "+Arrays.toString(a)+" vs "+Arrays.toString(b);}return "unknown";}
    static PaperPoint[] edge(PaperFace f,String name){int i; if(f.points().size()==4){i=List.of("S","E","N","W").indexOf(name);}else{i=List.of("A","B","C").indexOf(name);}return i<0?null:new PaperPoint[]{f.points().get(i),f.points().get((i+1)%f.points().size())};}
    private static double distance(PaperPoint a,PaperPoint b){return Math.hypot(a.x()-b.x(),a.y()-b.y());}
    private static boolean samePoint(PaperPoint a,PaperPoint b){return distance(a,b)<=EPSILON;}
    static double[] bounds(PaperFace face) { double minX=Double.POSITIVE_INFINITY,minY=minX,maxX=Double.NEGATIVE_INFINITY,maxY=maxX; for(var p:face.points()){minX=Math.min(minX,p.x()); minY=Math.min(minY,p.y()); maxX=Math.max(maxX,p.x()); maxY=Math.max(maxY,p.y());} return new double[]{minX,minY,maxX,maxY}; }
    private static void requirePositiveFinite(double v,String name){if(!Double.isFinite(v)||v<=0)throw new IllegalArgumentException(name+" must be finite and positive");}
    private static List<PaperPoint> rect(double x,double y,double w,double h){return polygon(new PaperPoint(x,y),new PaperPoint(x+w,y),new PaperPoint(x+w,y+h),new PaperPoint(x,y+h));}
    private static List<PaperPoint> polygon(PaperPoint... p){return List.of(p);}
    private static void add(List<PaperFace> f,String id,List<PaperPoint> p){f.add(new PaperFace(id,p));}
    private static String renderSvg(PaperInput input,List<PaperFace> faces,List<PaperFold> folds,List<PaperTab> tabs){
        double minX=Double.POSITIVE_INFINITY,minY=minX,maxX=Double.NEGATIVE_INFINITY,maxY=maxX;
        for(var face:faces){var b=bounds(face);minX=Math.min(minX,b[0]);minY=Math.min(minY,b[1]);maxX=Math.max(maxX,b[2]);maxY=Math.max(maxY,b[3]);}
        for(var tab:tabs)for(var p:tab.polygon()){minX=Math.min(minX,p.x());minY=Math.min(minY,p.y());maxX=Math.max(maxX,p.x());maxY=Math.max(maxY,p.y());}
        double pad=12,w=maxX-minX+2*pad,h=maxY-minY+2*pad; var s=new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(fmt(w)).append("mm\" height=\"").append(fmt(h)).append("mm\" viewBox=\"0 0 ").append(fmt(w)).append(' ').append(fmt(h)).append("\">\n<title>").append(input.id()).append(" experimental net</title>\n");
        s.append("<g fill=\"none\" stroke=\"#111\" stroke-width=\"0.35\">\n");
        for(var face:faces){s.append("<polygon points=\""); for(var p:face.points())s.append(fmt(p.x()-minX+pad)).append(',').append(fmt(maxY-p.y()+pad)).append(' '); s.append("\"/>\n");}
        s.append("</g><g class=\"candidate-folds\" fill=\"none\" stroke=\"#167\" stroke-dasharray=\"2 1\" stroke-width=\"0.3\">\n");
        Map<String,PaperFace> byId=new HashMap<>();faces.forEach(f->byId.put(f.id(),f));
        for(var fold:folds){var f=byId.get(fold.faceA());var e=edge(f,fold.edgeA());s.append("<line data-fold=\"").append(fold.faceA()).append(':').append(fold.edgeA()).append(':').append(fold.faceB()).append(':').append(fold.edgeB()).append("\" x1=\"").append(fmt(e[0].x()-minX+pad)).append("\" y1=\"").append(fmt(maxY-e[0].y()+pad)).append("\" x2=\"").append(fmt(e[1].x()-minX+pad)).append("\" y2=\"").append(fmt(maxY-e[1].y()+pad)).append("\"/>\n");}
        s.append("</g><g class=\"candidate-tabs\" fill=\"#d9e8ff\" stroke=\"#245\" stroke-dasharray=\"1 0.6\" stroke-width=\"0.25\">\n");
        for(var tab:tabs){s.append("<polygon data-face=\"").append(tab.faceId()).append("\" data-edge=\"").append(tab.edgeId()).append("\" points=\""); for(var p:tab.polygon())s.append(fmt(p.x()-minX+pad)).append(',').append(fmt(maxY-p.y()+pad)).append(' '); s.append("\"/>\n");}
        s.append("</g><g font-family=\"sans-serif\" font-size=\"3\" fill=\"#111\">\n"); for(var face:faces){var b=bounds(face);s.append("<text x=\"").append(fmt((b[0]+b[2])/2-minX+pad)).append("\" y=\"").append(fmt(maxY-(b[1]+b[3])/2+pad)).append("\">").append(face.id()).append("</text>\n");} s.append("</g>\n<!-- folds=").append(folds.size()).append(" tabs=").append(tabs.size()).append(" tabDepthMm=candidate-8 -->\n</svg>\n"); return s.toString();
    }
    private static String fmt(double n){return String.format(Locale.ROOT,"%.3f",Math.abs(n)<0.0005?0:n);}
    private record Net(List<PaperFace> faces,List<PaperFold> folds) { }
}
