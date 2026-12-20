package com.makerverse.paper;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Pure V1 analytical solid projection for the four approved Paper families. */
public final class PaperSolidGenerator {
    private static final BigDecimal MIN_DIMENSION = new BigDecimal("1.0");
    private static final BigDecimal MAX_DIMENSION = new BigDecimal("10000.0");

    private PaperSolidGenerator() { }

    public sealed interface Model permits Cube, Cuboid, TriangularPrism, SquarePyramid { }

    public record Cube(BigDecimal edge) implements Model { }
    public record Cuboid(BigDecimal width, BigDecimal depth, BigDecimal height) implements Model { }
    public record TriangularPrism(BigDecimal a, BigDecimal b, BigDecimal c, BigDecimal length) implements Model { }
    public record SquarePyramid(BigDecimal baseEdge, BigDecimal height) implements Model { }

    public record Vertex(String id, double x, double y, double z) {
        public Vertex {
            if (id == null || id.isBlank() || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
                throw new IllegalArgumentException("Vertex must have an id and finite coordinates");
            }
        }
    }

    public record Face(String id, List<String> vertexIds) {
        public Face {
            if (id == null || id.isBlank() || vertexIds == null || vertexIds.size() < 3) {
                throw new IllegalArgumentException("Face must have an id and at least three vertices");
            }
            vertexIds = List.copyOf(vertexIds);
            if (new HashSet<>(vertexIds).size() != vertexIds.size()) {
                throw new IllegalArgumentException("Face vertices must be unique");
            }
        }
    }

    public record Solid(List<Vertex> vertices, List<Face> faces, double volumeMm3, double surfaceAreaMm2) {
        public Solid {
            vertices = List.copyOf(vertices);
            faces = List.copyOf(faces);
            if (vertices.isEmpty() || faces.isEmpty() || !Double.isFinite(volumeMm3) || volumeMm3 <= 0
                    || !Double.isFinite(surfaceAreaMm2) || surfaceAreaMm2 <= 0) {
                throw new IllegalArgumentException("Solid must have finite positive measurements and topology");
            }
            Set<String> ids = new HashSet<>();
            for (Vertex vertex : vertices) {
                if (!ids.add(vertex.id())) throw new IllegalArgumentException("Duplicate vertex id");
            }
            for (Face face : faces) {
                if (!ids.containsAll(face.vertexIds())) throw new IllegalArgumentException("Face references an unknown vertex");
            }
        }
    }

    public static Solid generate(Model model) {
        Objects.requireNonNull(model, "model");
        if (model instanceof Cube cube) {
            BigDecimal edge = dimension(cube.edge(), "edge");
            return box(edge, edge, edge);
        }
        if (model instanceof Cuboid cuboid) {
            return box(dimension(cuboid.width(), "width"), dimension(cuboid.depth(), "depth"),
                    dimension(cuboid.height(), "height"));
        }
        if (model instanceof TriangularPrism prism) {
            return triangularPrism(dimension(prism.a(), "a"), dimension(prism.b(), "b"),
                    dimension(prism.c(), "c"), dimension(prism.length(), "length"));
        }
        if (model instanceof SquarePyramid pyramid) {
            return squarePyramid(dimension(pyramid.baseEdge(), "baseEdge"), dimension(pyramid.height(), "height"));
        }
        throw new IllegalArgumentException("Unsupported Paper model family");
    }

    private static BigDecimal dimension(BigDecimal value, String field) {
        if (value == null || value.compareTo(MIN_DIMENSION) < 0 || value.compareTo(MAX_DIMENSION) > 0
                || value.movePointRight(1).stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException(field + " must be 1.0–10,000.0 mm at 0.1 mm precision");
        }
        return value;
    }

    private static Solid box(BigDecimal width, BigDecimal depth, BigDecimal height) {
        double w = width.doubleValue(), d = depth.doubleValue(), h = height.doubleValue();
        List<Vertex> vertices = List.of(
                v(0, 0, 0, 0), v(1, w, 0, 0), v(2, w, d, 0), v(3, 0, d, 0),
                v(4, 0, 0, h), v(5, w, 0, h), v(6, w, d, h), v(7, 0, d, h));
        List<Face> faces = List.of(
                f("f0", 0, 1, 2, 3), f("f1", 4, 7, 6, 5), f("f2", 0, 4, 5, 1),
                f("f3", 1, 5, 6, 2), f("f4", 2, 6, 7, 3), f("f5", 3, 7, 4, 0));
        double volume = w * d * h;
        double area = 2d * (w * d + w * h + d * h);
        return new Solid(vertices, faces, volume, area);
    }

    private static Solid triangularPrism(BigDecimal aValue, BigDecimal bValue, BigDecimal cValue, BigDecimal lengthValue) {
        if (aValue.add(bValue).compareTo(cValue) <= 0 || aValue.add(cValue).compareTo(bValue) <= 0
                || bValue.add(cValue).compareTo(aValue) <= 0) {
            throw new IllegalArgumentException("Triangular Prism sides must satisfy strict triangle inequalities");
        }
        double a = aValue.doubleValue(), b = bValue.doubleValue(), c = cValue.doubleValue();
        double length = lengthValue.doubleValue();
        double x = (a * a + b * b - c * c) / (2d * a);
        double ySquared = b * b - x * x;
        if (!(ySquared > 0d)) throw new IllegalArgumentException("Triangle cannot produce a finite non-degenerate face");
        double y = Math.sqrt(ySquared);
        List<Vertex> vertices = List.of(v(0, 0, 0, 0), v(1, a, 0, 0), v(2, x, y, 0),
                v(3, 0, 0, length), v(4, a, 0, length), v(5, x, y, length));
        List<Face> faces = List.of(f("f0", 0, 1, 2), f("f1", 3, 5, 4), f("f2", 0, 3, 4, 1),
                f("f3", 1, 4, 5, 2), f("f4", 2, 5, 3, 0));
        double baseArea = Math.sqrt(heronRadicand(a, b, c));
        double volume = baseArea * length;
        double area = 2d * baseArea + length * (a + b + c);
        return new Solid(vertices, faces, volume, area);
    }

    private static double heronRadicand(double a, double b, double c) {
        double s = (a + b + c) / 2d;
        return s * (s - a) * (s - b) * (s - c);
    }

    private static Solid squarePyramid(BigDecimal edgeValue, BigDecimal heightValue) {
        double edge = edgeValue.doubleValue(), height = heightValue.doubleValue();
        double half = edge / 2d;
        double slant = Math.hypot(height, half);
        List<Vertex> vertices = List.of(v(0, 0, 0, 0), v(1, edge, 0, 0), v(2, edge, edge, 0),
                v(3, 0, edge, 0), v(4, half, half, height));
        List<Face> faces = List.of(f("f0", 0, 1, 2, 3), f("f1", 0, 4, 1), f("f2", 1, 4, 2),
                f("f3", 2, 4, 3), f("f4", 3, 4, 0));
        return new Solid(vertices, faces, edge * edge * height / 3d, edge * edge + 2d * edge * slant);
    }

    private static Vertex v(int index, double x, double y, double z) { return new Vertex("v" + index, x, y, z); }
    private static Face f(String id, int... indices) {
        return new Face(id, java.util.Arrays.stream(indices).mapToObj(index -> "v" + index).toList());
    }
}
