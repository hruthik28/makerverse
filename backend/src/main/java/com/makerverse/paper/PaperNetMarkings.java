package com.makerverse.paper;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/** Pure cut-outline and fold-line projection for a generated Paper net. */
public final class PaperNetMarkings {
    private static final Comparator<PaperNetGenerator.Point> POINT_ORDER = Comparator
            .comparingDouble(PaperNetGenerator.Point::x).thenComparingDouble(PaperNetGenerator.Point::y);
    private static final Comparator<PointPair> SEGMENT_ORDER = Comparator
            .comparing(PointPair::first, POINT_ORDER).thenComparing(PointPair::second, POINT_ORDER);

    private PaperNetMarkings() { }

    public enum Type { CUT, FOLD }

    public record Line(String id, Type type, PaperNetGenerator.Point start, PaperNetGenerator.Point end) {
        public Line {
            if (id == null || id.isBlank() || type == null || start == null || end == null
                    || start.equals(end)) {
                throw new IllegalArgumentException("Marking line must have identity and distinct finite endpoints");
            }
        }
    }

    public record Markings(List<Line> cutLines, List<Line> foldLines) {
        public Markings {
            cutLines = List.copyOf(cutLines);
            foldLines = List.copyOf(foldLines);
        }

        public List<Line> lines() {
            return java.util.stream.Stream.concat(cutLines.stream(), foldLines.stream()).toList();
        }
    }

    public static Markings generate(PaperNetGenerator.Net net) {
        Objects.requireNonNull(net, "net");
        Map<String, PaperNetGenerator.Face> faces = new HashMap<>();
        for (PaperNetGenerator.Face face : net.faces()) {
            if (faces.putIfAbsent(face.id(), face) != null) {
                throw new IllegalArgumentException("Net face IDs must be unique");
            }
        }

        TreeSet<PointPair> foldSegments = new TreeSet<>(SEGMENT_ORDER);
        for (PaperNetGenerator.Fold fold : net.folds()) {
            PaperNetGenerator.Face firstFace = requireFace(faces, fold.faceA());
            PaperNetGenerator.Face secondFace = requireFace(faces, fold.faceB());
            PointPair first = edge(firstFace, fold.edgeA());
            PointPair second = edge(secondFace, fold.edgeB());
            if (!first.equals(second)) {
                throw new IllegalArgumentException("Fold edges must coincide exactly in the generated net");
            }
            foldSegments.add(first);
        }

        Area cutArea = new Area();
        for (PaperNetGenerator.Face face : net.faces()) {
            Area faceArea = polygonArea(face.points());
            if (faceArea.isEmpty()) throw new IllegalArgumentException("Net faces must have positive area");
            cutArea.add(faceArea);
        }
        for (PaperNetGenerator.Tab tab : net.tabs()) {
            PaperNetGenerator.Face face = requireFace(faces, tab.faceId());
            edge(face, tab.edgeId());
            Area tabArea = polygonArea(tab.points());
            if (tabArea.isEmpty()) throw new IllegalArgumentException("Net tabs must have positive area");
            cutArea.add(tabArea);
        }

        TreeSet<PointPair> cutSegments = boundarySegments(cutArea);
        cutSegments.removeAll(foldSegments);
        return new Markings(lines(Type.CUT, "cut", cutSegments), lines(Type.FOLD, "fold", foldSegments));
    }

    private static List<Line> lines(Type type, String prefix, Set<PointPair> segments) {
        List<Line> result = new ArrayList<>(segments.size());
        int index = 1;
        for (PointPair segment : segments) {
            result.add(new Line(prefix + "-" + String.format(java.util.Locale.ROOT, "%03d", index++),
                    type, segment.first(), segment.second()));
        }
        return List.copyOf(result);
    }

    private static TreeSet<PointPair> boundarySegments(Area area) {
        TreeSet<PointPair> segments = new TreeSet<>(SEGMENT_ORDER);
        PathIterator iterator = area.getPathIterator(null);
        double[] coordinates = new double[6];
        PaperNetGenerator.Point first = null;
        PaperNetGenerator.Point previous = null;
        while (!iterator.isDone()) {
            int kind = iterator.currentSegment(coordinates);
            if (kind == PathIterator.SEG_MOVETO) {
                first = new PaperNetGenerator.Point(coordinates[0], coordinates[1]);
                previous = first;
            } else if (kind == PathIterator.SEG_LINETO) {
                PaperNetGenerator.Point next = new PaperNetGenerator.Point(coordinates[0], coordinates[1]);
                addSegment(segments, previous, next);
                previous = next;
            } else if (kind == PathIterator.SEG_CLOSE) {
                addSegment(segments, previous, first);
                previous = first;
            } else {
                throw new IllegalStateException("Polygon union produced a non-linear cut boundary");
            }
            iterator.next();
        }
        return segments;
    }

    private static void addSegment(Set<PointPair> segments, PaperNetGenerator.Point first,
                                   PaperNetGenerator.Point second) {
        if (first == null || second == null) throw new IllegalArgumentException("Cut boundary is incomplete");
        if (!first.equals(second)) segments.add(pair(first, second));
    }

    private static PointPair edge(PaperNetGenerator.Face face, String edgeId) {
        List<String> names = face.points().size() == 4 ? List.of("S", "E", "N", "W")
                : face.points().size() == 3 ? List.of("A", "B", "C") : List.of();
        int index = names.indexOf(edgeId);
        if (index < 0) throw new IllegalArgumentException("Fold references an invalid edge on " + face.id());
        return pair(face.points().get(index), face.points().get((index + 1) % face.points().size()));
    }

    private static PaperNetGenerator.Face requireFace(Map<String, PaperNetGenerator.Face> faces, String id) {
        PaperNetGenerator.Face face = faces.get(id);
        if (face == null) throw new IllegalArgumentException("Fold references an unknown net face");
        return face;
    }

    private static PointPair pair(PaperNetGenerator.Point first, PaperNetGenerator.Point second) {
        if (first.equals(second)) throw new IllegalArgumentException("Marking segment has zero length");
        return POINT_ORDER.compare(first, second) <= 0 ? new PointPair(first, second) : new PointPair(second, first);
    }

    private static Path2D.Double path(List<PaperNetGenerator.Point> points) {
        Path2D.Double path = new Path2D.Double(Path2D.WIND_NON_ZERO, points.size());
        PaperNetGenerator.Point first = points.getFirst();
        path.moveTo(first.x(), first.y());
        for (int i = 1; i < points.size(); i++) path.lineTo(points.get(i).x(), points.get(i).y());
        path.closePath();
        return path;
    }

    private static Area polygonArea(List<PaperNetGenerator.Point> points) {
        return new Area(path(points));
    }

    private record PointPair(PaperNetGenerator.Point first, PaperNetGenerator.Point second) { }
}
