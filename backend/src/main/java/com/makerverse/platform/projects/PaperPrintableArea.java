package com.makerverse.platform.projects;

import tools.jackson.databind.JsonNode;
import com.makerverse.paper.PaperNetGenerator;
import com.makerverse.paper.PaperSolidGenerator;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Deterministic OD-PAPER-08 net generation and single-sheet assessment. */
final class PaperPrintableArea {
    private static final double TAB_WIDTH_MM = 8d;
    private static final double TAB_END_INSET_RATIO = .10d;
    private PaperPrintableArea() { }

    static Assessment assess(JsonNode configuration, JsonNode profileSnapshots) {
        Net net = net(configuration);
        if (net != null) validateNet(net);
        Sheet sheet = sheet(configuration.path("sheet"), profileSnapshots);
        if (sheet == null) return Assessment.unassessed();
        List<String> orientations = sheet.orientations;
        boolean positive = false;
        List<Printable> printables = new ArrayList<>();
        for (String orientation : orientations) {
            double width = "LANDSCAPE".equals(orientation) ? sheet.height : sheet.width;
            double height = "LANDSCAPE".equals(orientation) ? sheet.width : sheet.height;
            double printableWidth = width - sheet.left - sheet.right;
            double printableHeight = height - sheet.top - sheet.bottom;
            if (printableWidth > 0d && printableHeight > 0d) {
                positive = true;
                printables.add(new Printable(printableWidth, printableHeight));
            }
        }
        if (!positive) return new Assessment(true, false, false, null, List.of(finding(
                "ZERO_PRINTABLE_AREA", "Margins leave no positive printable sheet area.", "/sheet/margins")));

        if (net == null) return new Assessment(true, true, false, null, List.of());
        boolean fits = false;
        for (Printable printable : printables) {
            if (fits(net, printable.width, printable.height)
                    || fits(rotate(net), printable.width, printable.height)) {
                fits = true;
                break;
            }
        }
        if (fits) return new Assessment(true, true, true, true, List.of());
        return new Assessment(true, true, true, false, List.of(finding(
                "LAYOUT_DOES_NOT_FIT", "The generated connected net and its tabs do not fit the selected printable sheet area.", "/sheet")));
    }

    private static PaperProjectPersistence.PaperFinding finding(String code, String message, String field) {
        return new PaperProjectPersistence.PaperFinding(code, "ERROR", message, field);
    }

    static Sheet sheet(JsonNode node, JsonNode snapshots) {
        if (!node.isObject()) return null;
        double width, height;
        List<String> orientations = new ArrayList<>();
        String source = node.path("source").asText();
        if ("CUSTOM".equals(source)) {
            if (!node.path("width").isTextual() || !node.path("height").isTextual()) return null;
            width = decimal(node.path("width")); height = decimal(node.path("height"));
            orientations.add(node.has("orientation") ? node.path("orientation").asText() : "AS_SUPPLIED");
        } else if ("PROFILE".equals(source)) {
            String code = node.path("profile").path("code").asText();
            int version = node.path("profile").path("version").asInt();
            JsonNode values = null;
            for (JsonNode candidate : snapshots) {
                if ("SHEET".equals(candidate.path("kind").asText()) && code.equals(candidate.path("code").asText())
                        && version == candidate.path("version").asInt()) { values = candidate.path("values"); break; }
            }
            if (values == null) return null;
            width = decimal(values.path("width")); height = decimal(values.path("height"));
            if (node.has("orientation")) orientations.add(node.path("orientation").asText());
            else for (JsonNode value : values.path("orientations")) orientations.add(value.asText());
        } else return null;
        if (orientations.isEmpty()) return null;
        JsonNode margins = node.path("margins");
        if(!margins.isObject() || !margins.path("top").isTextual() || !margins.path("right").isTextual()
                || !margins.path("bottom").isTextual() || !margins.path("left").isTextual()) return null;
        return new Sheet(width, height, List.copyOf(orientations), decimal(margins.path("top")),
                decimal(margins.path("right")), decimal(margins.path("bottom")), decimal(margins.path("left")));
    }

    static PaperSolidGenerator.Model model(JsonNode cfg) {
        String family = cfg.path("modelFamily").asText();
        JsonNode p = cfg.path("dimensions").path("parameters");
        if (!p.isObject()) return null;
        PaperSolidGenerator.Model model = switch (family) {
            case "CUBE" -> complete(p, "edge") ? new PaperSolidGenerator.Cube(decimalValue(p, "edge")) : null;
            case "CUBOID" -> complete(p, "width", "depth", "height") ? new PaperSolidGenerator.Cuboid(
                    decimalValue(p, "width"), decimalValue(p, "depth"), decimalValue(p, "height")) : null;
            case "TRIANGULAR_PRISM" -> complete(p, "a", "b", "c", "length") ? new PaperSolidGenerator.TriangularPrism(
                    decimalValue(p, "a"), decimalValue(p, "b"), decimalValue(p, "c"), decimalValue(p, "length")) : null;
            case "SQUARE_PYRAMID" -> complete(p, "baseEdge", "height") ? new PaperSolidGenerator.SquarePyramid(
                    decimalValue(p, "baseEdge"), decimalValue(p, "height")) : null;
            default -> null;
        };
        return model;
    }

    static Net net(JsonNode cfg) {
        var model = model(cfg);
        if (model == null) return null;
        // Adapt the authoritative projection for the existing project validation contract.
        var generated = PaperNetGenerator.generate(model);
        var indices = new java.util.HashMap<String, Integer>();
        List<Face> faces = new ArrayList<>();
        for (var face : generated.faces()) {
            indices.put(face.id(), faces.size());
            faces.add(new Face(face.id(), face.points().stream().map(point -> new Point(point.x(), point.y())).toList()));
        }
        List<Fold> folds = generated.folds().stream().map(fold -> new Fold(
                indices.get(fold.faceA()), edgeIndex(faces.get(indices.get(fold.faceA())), fold.edgeA()),
                indices.get(fold.faceB()), edgeIndex(faces.get(indices.get(fold.faceB())), fold.edgeB()))).toList();
        List<TabRef> tabs = generated.tabs().stream().map(tab -> new TabRef(indices.get(tab.faceId()),
                edgeIndex(faces.get(indices.get(tab.faceId())), tab.edgeId()))).toList();
        return new Net(List.copyOf(faces), folds, tabs);
    }

    private static int edgeIndex(Face face, String name) {
        List<String> names = face.points.size() == 4 ? List.of("S", "E", "N", "W") : List.of("A", "B", "C");
        int index = names.indexOf(name);
        if (index < 0) throw new IllegalArgumentException("Invalid Paper edge");
        return index;
    }

    private static BigDecimal decimalValue(JsonNode parameters, String name) {
        return new BigDecimal(parameters.path(name).asText());
    }

    static NetMetrics inspectNet(JsonNode configuration) {
        Net generated=net(configuration);
        if(generated==null)return null;
        validateNet(generated);
        double faceArea=generated.faces.stream().mapToDouble(f->polygonArea(f.points)).sum();
        double tabArea=generated.tabs.stream().mapToDouble(t->polygonArea(tab(generated.faces.get(t.face).points,t.edge))).sum();
        return new NetMetrics(generated.faces.size(),generated.folds.size(),generated.tabs.size(),TAB_WIDTH_MM,faceArea,tabArea);
    }

    private static boolean complete(JsonNode p, String... names) {
        for (String name : names) if (!p.path(name).isTextual()) return false;
        return true;
    }

    static void validateNet(Net net) {
        if (net.faces.size()<2 || net.folds.size()!=net.faces.size()-1) throw new IllegalArgumentException("generated Paper net is not a tree");
        boolean[] reached=new boolean[net.faces.size()];
        ArrayDeque<Integer> queue=new ArrayDeque<>(); queue.add(0); reached[0]=true;
        while(!queue.isEmpty()) { int i=queue.removeFirst(); for(Fold fold:net.folds) { int j=fold.left==i?fold.right:fold.right==i?fold.left:-1; if(j>=0&&!reached[j]){reached[j]=true;queue.add(j);} } }
        for(boolean value:reached) if(!value) throw new IllegalArgumentException("generated Paper net is disconnected");
        for(Fold fold:net.folds){
            double left=edgeLength(net.faces.get(fold.left).points,fold.leftEdge);
            double right=edgeLength(net.faces.get(fold.right).points,fold.rightEdge);
            if(Double.compare(left,right)!=0)throw new IllegalArgumentException("generated fold edges have inconsistent dimensions");
        }
        List<Area> faceAreas=new ArrayList<>();
        for(Face face:net.faces){validatePolygon(face.points);faceAreas.add(area(face.points));}
        for(int i=0;i<faceAreas.size();i++)for(int j=i+1;j<faceAreas.size();j++){
            Area overlap=(Area)faceAreas.get(i).clone();overlap.intersect(faceAreas.get(j));
            if(!overlap.isEmpty())throw new IllegalArgumentException("generated Paper faces overlap");
        }
        List<Area> tabAreas=new ArrayList<>();
        for(TabRef ref:net.tabs){Face face=net.faces.get(ref.face);List<Point> polygon=tab(face.points,ref.edge);validatePolygon(polygon);Area tabArea=area(polygon);
            for(int i=0;i<faceAreas.size();i++){if(i==ref.face)continue;Area overlap=(Area)tabArea.clone();overlap.intersect(faceAreas.get(i));if(!overlap.isEmpty())throw new IllegalArgumentException("generated Paper tab on "+face.name+" overlaps face "+net.faces.get(i).name);}
            for(Area prior:tabAreas){Area overlap=(Area)tabArea.clone();overlap.intersect(prior);if(!overlap.isEmpty())throw new IllegalArgumentException("generated Paper tabs overlap");}
            tabAreas.add(tabArea);
        }
    }

    private static double edgeLength(List<Point> points,int edge){Point a=points.get(edge),b=points.get((edge+1)%points.size());return Math.hypot(b.x-a.x,b.y-a.y);}

    private static List<Point> tab(List<Point> face,int edgeIndex){
        Point a=face.get(edgeIndex),b=face.get((edgeIndex+1)%face.size());
        double dx=b.x-a.x,dy=b.y-a.y,len=Math.hypot(dx,dy);if(!(len>0d))throw new IllegalArgumentException("generated tab has zero seam length");
        double ux=dx/len,uy=dy/len,inset=len*TAB_END_INSET_RATIO;
        Point p=new Point(a.x,a.y);
        Point q=new Point(b.x,b.y);
        double twiceArea=0d;for(int i=0;i<face.size();i++){Point u=face.get(i),v=face.get((i+1)%face.size());twiceArea+=u.x*v.y-v.x*u.y;}
        double direction=twiceArea>0d?1d:-1d;
        double ox=direction*dy/len*TAB_WIDTH_MM,oy=direction*-dx/len*TAB_WIDTH_MM;
        return List.of(p,q,new Point(q.x+ox-ux*inset,q.y+oy-uy*inset),
                new Point(p.x+ox+ux*inset,p.y+oy+uy*inset));
    }

    private static void validatePolygon(List<Point> points){
        if(points.size()<3)throw new IllegalArgumentException("generated polygon has fewer than three vertices");
        double twiceArea=0d;for(int i=0;i<points.size();i++){Point a=points.get(i),b=points.get((i+1)%points.size());if(!Double.isFinite(a.x)||!Double.isFinite(a.y))throw new IllegalArgumentException("generated polygon has non-finite coordinates");twiceArea+=a.x*b.y-b.x*a.y;}
        if(!(Math.abs(twiceArea)>0d))throw new IllegalArgumentException("generated polygon has zero area");
        double turn=0d;
        for(int i=0;i<points.size();i++){
            Point a=points.get(i),b=points.get((i+1)%points.size()),c=points.get((i+2)%points.size());
            double cross=(b.x-a.x)*(c.y-b.y)-(b.y-a.y)*(c.x-b.x);
            if(cross==0d || (turn!=0d && Math.signum(cross)!=Math.signum(turn)))
                throw new IllegalArgumentException("generated polygon is degenerate or self-intersecting");
            turn=cross;
        }
    }

    static NetBounds bounds(Net net){
        double minX=Double.POSITIVE_INFINITY,minY=Double.POSITIVE_INFINITY,maxX=Double.NEGATIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;
        for(Face f:net.faces)for(Point p:f.points){minX=Math.min(minX,p.x);maxX=Math.max(maxX,p.x);minY=Math.min(minY,p.y);maxY=Math.max(maxY,p.y);}
        for(TabRef ref:net.tabs)for(Point p:tab(net.faces.get(ref.face).points,ref.edge)){minX=Math.min(minX,p.x);maxX=Math.max(maxX,p.x);minY=Math.min(minY,p.y);maxY=Math.max(maxY,p.y);}
        return new NetBounds(minX,minY,maxX,maxY,maxX-minX,maxY-minY);
    }

    static boolean fits(Net net,double width,double height){
        NetBounds bounds=bounds(net);
        // Because the printable region is convex and axis aligned, vertex containment checks the complete polygon.
        for(Face f:net.faces)for(Point p:f.points)if(!contained(p,bounds.minX,bounds.minY,width,height))return false;
        for(TabRef ref:net.tabs)for(Point p:tab(net.faces.get(ref.face).points,ref.edge))if(!contained(p,bounds.minX,bounds.minY,width,height))return false;
        return true;
    }

    private static boolean contained(Point p,double minX,double minY,double width,double height){double x=p.x-minX,y=p.y-minY;return x>=0d&&y>=0d&&x<=width&&y<=height;}

    private static Net rotate(Net net){
        List<Face> faces=net.faces.stream().map(f->new Face(f.name,f.points.stream().map(p->new Point(-p.y,p.x)).toList())).toList();
        return new Net(faces,net.folds,net.tabs);
    }

    private static Area area(List<Point> points){Path2D.Double path=new Path2D.Double(Path2D.WIND_NON_ZERO);path.moveTo(points.getFirst().x,points.getFirst().y);for(int i=1;i<points.size();i++)path.lineTo(points.get(i).x,points.get(i).y);path.closePath();return new Area(path);}
    private static double polygonArea(List<Point> points){double value=0;for(int i=0;i<points.size();i++){Point a=points.get(i),b=points.get((i+1)%points.size());value+=a.x*b.y-b.x*a.y;}return Math.abs(value)/2d;}
    private static Face face(String name,Point... points){return new Face(name,List.of(points));}
    private static Point pt(double x,double y){return new Point(x,y);}
    private static double decimal(JsonNode n){return new BigDecimal(n.asText()).doubleValue();}
    private static double decimal(JsonNode n,String field){double v=decimal(n);if(!(v>0d)||!Double.isFinite(v))throw new IllegalArgumentException("invalid Paper geometry field "+field);return v;}

    static record Point(double x,double y){}
    static record Face(String name,List<Point> points){}
    static record Fold(int left,int leftEdge,int right,int rightEdge){}
    static record TabRef(int face,int edge){}
    static record Net(List<Face> faces,List<Fold> folds,List<TabRef> tabs){}
    private static record Printable(double width,double height){}
    record Sheet(double width,double height,List<String> orientations,double top,double right,double bottom,double left){}
    record NetBounds(double minX,double minY,double maxX,double maxY,double width,double height){}
    record NetMetrics(int faceCount,int foldCount,int tabCount,double tabWidthMm,double faceAreaMm2,double tabAreaMm2){}
    record Assessment(boolean printableAreaCalculated,boolean positivePrintableArea,boolean layoutFitCalculated,Boolean layoutFits,List<PaperProjectPersistence.PaperFinding> findings){Assessment{findings=List.copyOf(findings);}static Assessment unassessed(){return new Assessment(false,false,false,null,List.of());}}
}
