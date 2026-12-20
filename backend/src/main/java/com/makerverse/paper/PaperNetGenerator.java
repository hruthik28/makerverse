package com.makerverse.paper;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Pure OD-PAPER-08 net projection. It does not persist or expose studio runtime operations. */
public final class PaperNetGenerator {
    private static final double TAB_DEPTH_MM = 8.0;
    private static final double TAB_END_INSET_RATIO = 0.10;

    private PaperNetGenerator() { }

    public record Point(double x, double y) {
        public Point {
            if (!Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("Point must be finite");
        }
    }

    public record Face(String id, List<Point> points) {
        public Face {
            if (id == null || id.isBlank() || points == null || points.size() < 3) {
                throw new IllegalArgumentException("Face needs an id and at least three points");
            }
            points = List.copyOf(points);
        }
    }

    public record Fold(String faceA, String edgeA, String faceB, String edgeB) {
        public Fold {
            if (faceA == null || edgeA == null || faceB == null || edgeB == null) {
                throw new IllegalArgumentException("Fold endpoints are required");
            }
        }
    }

    public record Tab(String faceId, String edgeId, double seamLengthMm, double depthMm,
                      double endInsetMm, List<Point> points) {
        public Tab {
            if (faceId == null || edgeId == null || !Double.isFinite(seamLengthMm) || seamLengthMm <= 0
                    || !Double.isFinite(depthMm) || depthMm <= 0 || !Double.isFinite(endInsetMm)
                    || endInsetMm < 0 || points == null || points.size() != 4) {
                throw new IllegalArgumentException("Tab geometry is invalid");
            }
            points = List.copyOf(points);
        }
    }

    /** Bounds of face polygons; tab-inclusive bounds are available from {@link Net#cutBounds()}. */
    public record Bounds(double minX, double minY, double maxX, double maxY) { }

    public record Net(List<Face> faces, List<Fold> folds, List<Tab> tabs, Bounds bounds, Bounds cutBounds) {
        public Net {
            faces = List.copyOf(faces);
            folds = List.copyOf(folds);
            tabs = List.copyOf(tabs);
            if (faces.isEmpty() || folds.size() != faces.size() - 1) {
                throw new IllegalArgumentException("A net must be a connected face tree");
            }
            Objects.requireNonNull(bounds, "bounds");
            Objects.requireNonNull(cutBounds, "cutBounds");
        }
    }

    public static Net generate(PaperSolidGenerator.Model model) {
        Objects.requireNonNull(model, "model");
        // Reuse the contract validator before deriving coordinates.
        PaperSolidGenerator.generate(model);
        List<Face> faces;
        List<Fold> folds;
        List<Seam> seams;
        if (model instanceof PaperSolidGenerator.Cube cube) {
            double edge = value(cube.edge());
            var box = box(edge, edge, edge);
            faces = box.faces(); folds = box.folds(); seams = boxSeams();
        } else if (model instanceof PaperSolidGenerator.Cuboid cuboid) {
            var box = box(value(cuboid.width()), value(cuboid.depth()), value(cuboid.height()));
            faces = box.faces(); folds = box.folds(); seams = boxSeams();
        } else if (model instanceof PaperSolidGenerator.TriangularPrism prism) {
            var prismNet = triangularPrism(value(prism.a()), value(prism.b()), value(prism.c()), value(prism.length()));
            faces = prismNet.faces(); folds = prismNet.folds(); seams = prismSeams();
        } else if (model instanceof PaperSolidGenerator.SquarePyramid pyramid) {
            var pyramidNet = squarePyramid(value(pyramid.baseEdge()), value(pyramid.height()));
            faces = pyramidNet.faces(); folds = pyramidNet.folds(); seams = pyramidSeams();
        } else {
            throw new IllegalArgumentException("Unsupported Paper model family");
        }

        requireTree(faces, folds);
        requireNoFaceOverlap(faces);
        List<Tab> tabs = seams.stream().map(seam -> tab(face(faces, seam.faceId()), seam.edgeId())).toList();
        requireNoCutOverlap(faces, tabs);
        return new Net(faces, folds, tabs, bounds(faces.stream().flatMap(face -> face.points().stream()).toList()),
                cutBounds(faces, tabs));
    }

    /** Validates a generated net value using the same topology and overlap rules as {@link #generate}. */
    public static void validate(Net net) {
        Objects.requireNonNull(net, "net");
        try {
            var ids = net.faces().stream().map(Face::id).collect(java.util.stream.Collectors.toSet());
            if (ids.size() != net.faces().size()) throw new IllegalArgumentException("Duplicate face IDs");
            List<Seam> requiredSeams;
            if (ids.equals(java.util.Set.of("base", "north", "south", "east", "west", "top"))) {
                requiredSeams = boxSeams();
            } else if (ids.equals(java.util.Set.of("side-a", "side-b", "side-c", "end-a", "end-b"))) {
                requiredSeams = prismSeams();
            } else if (ids.equals(java.util.Set.of("base", "north", "south", "east", "west"))) {
                requiredSeams = pyramidSeams();
            } else {
                throw new IllegalArgumentException("Net does not contain a supported set of faces");
            }
            var actualSeams = net.tabs().stream().map(tab -> new Seam(tab.faceId(), tab.edgeId()))
                    .collect(java.util.stream.Collectors.toSet());
            if (actualSeams.size() != net.tabs().size() || !actualSeams.equals(new java.util.HashSet<>(requiredSeams))) {
                throw new IllegalArgumentException("Net must contain every approved tab exactly once");
            }
            Bounds expectedBounds = bounds(net.faces().stream().flatMap(face -> face.points().stream()).toList());
            if (!expectedBounds.equals(net.bounds()) || !cutBounds(net.faces(), net.tabs()).equals(net.cutBounds())) {
                throw new IllegalArgumentException("Net bounds do not match its geometry");
            }
            requireTree(net.faces(), net.folds());
            requireNoFaceOverlap(net.faces());
            PaperNetMarkings.generate(net);
            for (Tab candidate : net.tabs()) {
                Face host = face(net.faces(), candidate.faceId());
                Tab expected = tab(host, candidate.edgeId());
                if (!expected.equals(candidate)) throw new IllegalArgumentException("Tab geometry does not match its approved seam");
            }
            requireNoCutOverlap(net.faces(), net.tabs());
        } catch (IllegalStateException ex) {
            throw new IllegalArgumentException("Paper net is invalid", ex);
        }
    }

    private static Net box(double width, double depth, double height) {
        List<Face> faces = List.of(
                rect("base", 0, 0, width, depth), rect("north", 0, depth, width, height),
                rect("top", 0, depth + height, width, depth), rect("south", 0, -height, width, height),
                rect("west", -height, 0, height, depth), rect("east", width, 0, height, depth));
        List<Fold> folds = List.of(new Fold("base", "N", "north", "S"),
                new Fold("base", "S", "south", "N"), new Fold("base", "W", "west", "E"),
                new Fold("base", "E", "east", "W"), new Fold("north", "N", "top", "S"));
        return new Net(faces, folds, List.of(), bounds(faces.stream().flatMap(f -> f.points().stream()).toList()),
                bounds(faces.stream().flatMap(f -> f.points().stream()).toList()));
    }

    private static Net triangularPrism(double a, double b, double c, double length) {
        if (a + b <= c || a + c <= b || b + c <= a) {
            throw new IllegalArgumentException("Triangular Prism sides must satisfy strict triangle inequalities");
        }
        double semiperimeter = (a + b + c) / 2;
        double area = Math.sqrt(semiperimeter * (semiperimeter - a) * (semiperimeter - b) * (semiperimeter - c));
        double altitude = 2 * area / a;
        // Match PaperSolidGenerator's canonical vertex convention: side b meets side a at the origin,
        // and side c closes the triangle at the far end of side a.
        double apexX = (a * a + b * b - c * c) / (2 * a);
        List<Face> faces = List.of(rect("side-a", 0, 0, a, length), rect("side-c", a, 0, c, length),
                rect("side-b", a + c, 0, b, length), polygon("end-a", new Point(0, 0), new Point(a, 0),
                        new Point(apexX, -altitude)), polygon("end-b", new Point(a, length), new Point(0, length),
                        new Point(apexX, length + altitude)));
        List<Fold> folds = List.of(new Fold("side-a", "E", "side-c", "W"),
                new Fold("side-c", "E", "side-b", "W"), new Fold("end-a", "A", "side-a", "S"),
                new Fold("end-b", "A", "side-a", "N"));
        return new Net(faces, folds, List.of(), bounds(faces.stream().flatMap(f -> f.points().stream()).toList()),
                bounds(faces.stream().flatMap(f -> f.points().stream()).toList()));
    }

    private static Net squarePyramid(double edge, double height) {
        double slant = Math.hypot(height, edge / 2);
        List<Face> faces = List.of(rect("base", 0, 0, edge, edge),
                polygon("north", new Point(0, edge), new Point(edge, edge), new Point(edge / 2, edge + slant)),
                polygon("east", new Point(edge, 0), new Point(edge, edge), new Point(edge + slant, edge / 2)),
                polygon("south", new Point(0, 0), new Point(edge, 0), new Point(edge / 2, -slant)),
                polygon("west", new Point(0, 0), new Point(0, edge), new Point(-slant, edge / 2)));
        List<Fold> folds = List.of(new Fold("base", "N", "north", "A"), new Fold("base", "E", "east", "A"),
                new Fold("base", "S", "south", "A"), new Fold("base", "W", "west", "A"));
        return new Net(faces, folds, List.of(), bounds(faces.stream().flatMap(f -> f.points().stream()).toList()),
                bounds(faces.stream().flatMap(f -> f.points().stream()).toList()));
    }

    private static List<Seam> boxSeams() {
        return List.of(new Seam("north", "W"), new Seam("north", "E"), new Seam("south", "W"),
                new Seam("south", "E"), new Seam("top", "N"), new Seam("top", "W"), new Seam("top", "E"));
    }

    private static List<Seam> prismSeams() {
        return List.of(new Seam("side-b", "E"), new Seam("end-a", "B"), new Seam("end-a", "C"),
                new Seam("end-b", "B"), new Seam("end-b", "C"));
    }

    private static List<Seam> pyramidSeams() {
        return List.of(new Seam("north", "B"), new Seam("east", "C"), new Seam("south", "C"),
                new Seam("west", "B"));
    }

    private static Tab tab(Face face, String edgeId) {
        Point[] edge = edge(face, edgeId);
        Point a = edge[0], b = edge[1];
        double dx = b.x() - a.x(), dy = b.y() - a.y(), length = Math.hypot(dx, dy);
        if (!(length > 0) || !Double.isFinite(length)) throw new IllegalArgumentException("Tab seam is degenerate");
        double signedArea = signedDoubleArea(face.points());
        if (signedArea == 0) throw new IllegalArgumentException("Tab host face is degenerate");
        double winding = signedArea > 0 ? 1 : -1;
        double nx = winding * dy / length, ny = -winding * dx / length;
        double ux = dx / length, uy = dy / length, inset = length * TAB_END_INSET_RATIO;
        List<Point> points = List.of(a, b,
                new Point(b.x() + nx * TAB_DEPTH_MM - ux * inset, b.y() + ny * TAB_DEPTH_MM - uy * inset),
                new Point(a.x() + nx * TAB_DEPTH_MM + ux * inset, a.y() + ny * TAB_DEPTH_MM + uy * inset));
        return new Tab(face.id(), edgeId, length, TAB_DEPTH_MM, inset, points);
    }

    private static void requireTree(List<Face> faces, List<Fold> folds) {
        if (faces.size() != folds.size() + 1) throw new IllegalStateException("Net folds must form a face tree");
        Map<String, List<String>> adjacency = new HashMap<>();
        for (Face face : faces) adjacency.put(face.id(), new ArrayList<>());
        for (Fold fold : folds) {
            if (!adjacency.containsKey(fold.faceA()) || !adjacency.containsKey(fold.faceB())) {
                throw new IllegalStateException("Fold references an unknown face");
            }
            adjacency.get(fold.faceA()).add(fold.faceB());
            adjacency.get(fold.faceB()).add(fold.faceA());
        }
        var visited = new java.util.HashSet<String>();
        var pending = new java.util.ArrayDeque<String>();
        pending.add(faces.getFirst().id());
        while (!pending.isEmpty()) {
            String id = pending.remove();
            if (visited.add(id)) pending.addAll(adjacency.get(id));
        }
        if (visited.size() != faces.size()) throw new IllegalStateException("Net faces are disconnected");
        for (Fold fold : folds) {
            Point[] first = edge(face(faces, fold.faceA()), fold.edgeA());
            Point[] second = edge(face(faces, fold.faceB()), fold.edgeB());
            if (!sameSegment(first, second)) throw new IllegalStateException("Fold edges do not coincide");
        }
    }

    private static void requireNoFaceOverlap(List<Face> faces) {
        for (int i = 0; i < faces.size(); i++) for (int j = i + 1; j < faces.size(); j++) {
            if (positiveAreaOverlap(faces.get(i).points(), faces.get(j).points())) {
                throw new IllegalStateException("Generated net face interiors overlap");
            }
        }
    }

    private static void requireNoCutOverlap(List<Face> faces, List<Tab> tabs) {
        for (int i = 0; i < tabs.size(); i++) {
            Tab tab = tabs.get(i);
            for (Face face : faces) if (!face.id().equals(tab.faceId())
                    && positiveAreaOverlap(tab.points(), face.points())) {
                throw new IllegalArgumentException("Generated tab overlaps another face");
            }
            for (int j = i + 1; j < tabs.size(); j++) if (positiveAreaOverlap(tab.points(), tabs.get(j).points())) {
                throw new IllegalArgumentException("Generated tabs overlap");
            }
        }
    }

    private static boolean positiveAreaOverlap(List<Point> first, List<Point> second) {
        Area overlap = new Area(path(first));
        overlap.intersect(new Area(path(second)));
        return !overlap.isEmpty();
    }

    private static Path2D.Double path(List<Point> points) {
        Path2D.Double path = new Path2D.Double(Path2D.WIND_NON_ZERO, points.size());
        Point first = points.getFirst();
        path.moveTo(first.x(), first.y());
        for (int i = 1; i < points.size(); i++) path.lineTo(points.get(i).x(), points.get(i).y());
        path.closePath();
        return path;
    }

    private static boolean sameSegment(Point[] first, Point[] second) {
        return (first[0].equals(second[0]) && first[1].equals(second[1]))
                || (first[0].equals(second[1]) && first[1].equals(second[0]));
    }

    private static double signedDoubleArea(List<Point> points) {
        double area = 0;
        for (int i = 0; i < points.size(); i++) {
            Point a = points.get(i), b = points.get((i + 1) % points.size());
            area += a.x() * b.y() - b.x() * a.y();
        }
        return area;
    }

    private static Point[] edge(Face face, String edgeId) {
        List<String> names = face.points().size() == 4 ? List.of("S", "E", "N", "W") : List.of("A", "B", "C");
        int index = names.indexOf(edgeId);
        if (index < 0) throw new IllegalArgumentException("Unknown edge " + edgeId + " on " + face.id());
        return new Point[]{face.points().get(index), face.points().get((index + 1) % face.points().size())};
    }

    private static Face face(List<Face> faces, String id) {
        return faces.stream().filter(candidate -> candidate.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown face " + id));
    }

    private static Face rect(String id, double x, double y, double width, double height) {
        return polygon(id, new Point(x, y), new Point(x + width, y), new Point(x + width, y + height),
                new Point(x, y + height));
    }

    private static Face polygon(String id, Point... points) { return new Face(id, List.of(points)); }

    private static Bounds bounds(List<Point> points) {
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        for (Point point : points) {
            minX = Math.min(minX, point.x()); minY = Math.min(minY, point.y());
            maxX = Math.max(maxX, point.x()); maxY = Math.max(maxY, point.y());
        }
        return new Bounds(minX, minY, maxX, maxY);
    }

    private static Bounds cutBounds(List<Face> faces, List<Tab> tabs) {
        return bounds(java.util.stream.Stream.concat(faces.stream().flatMap(face -> face.points().stream()),
                tabs.stream().flatMap(tab -> tab.points().stream())).toList());
    }

    private static double value(BigDecimal value) { return value.doubleValue(); }
    private record Seam(String faceId, String edgeId) { }
}
