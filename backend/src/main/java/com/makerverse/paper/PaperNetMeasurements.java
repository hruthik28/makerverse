package com.makerverse.paper;

import java.util.List;
import java.util.Objects;

/** Deterministic geometric measurements of a generated Paper net; not a physical consumption estimate. */
public final class PaperNetMeasurements {
    private PaperNetMeasurements() { }

    public record Measurements(double cutAreaMm2, double cutPerimeterMm, double widthMm,
                               double heightMm, int faceCount, int tabCount) { }

    public static Measurements measure(PaperNetGenerator.Net net) {
        Objects.requireNonNull(net, "net");
        double area = 0d;
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;

        for (PaperNetGenerator.Face face : net.faces()) {
            double[] values = polygon(face.points(), "face");
            area += values[0];
            minX = Math.min(minX, values[1]);
            minY = Math.min(minY, values[2]);
            maxX = Math.max(maxX, values[3]);
            maxY = Math.max(maxY, values[4]);
        }
        for (PaperNetGenerator.Tab tab : net.tabs()) {
            double[] values = polygon(tab.points(), "tab");
            area += values[0];
            minX = Math.min(minX, values[1]);
            minY = Math.min(minY, values[2]);
            maxX = Math.max(maxX, values[3]);
            maxY = Math.max(maxY, values[4]);
        }

        // Cut lines are the external perimeter; summing face edges would count fold seams internally.
        double perimeter = PaperNetMarkings.generate(net).cutLines().stream()
                .mapToDouble(line -> Math.hypot(line.end().x() - line.start().x(), line.end().y() - line.start().y()))
                .sum();
        double width = maxX - minX;
        double height = maxY - minY;
        if (!Double.isFinite(area) || !Double.isFinite(perimeter) || !Double.isFinite(width)
                || !Double.isFinite(height) || area <= 0d || perimeter <= 0d || width <= 0d || height <= 0d) {
            throw new IllegalArgumentException("Net measurements must be finite and positive");
        }
        return new Measurements(area, perimeter, width, height, net.faces().size(), net.tabs().size());
    }

    /** Returns area, minX, minY, maxX, maxY. */
    private static double[] polygon(List<PaperNetGenerator.Point> points, String kind) {
        if (points == null || points.size() < 3) throw new IllegalArgumentException("Net " + kind + " is degenerate");
        double twiceArea = 0d;
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < points.size(); i++) {
            PaperNetGenerator.Point first = Objects.requireNonNull(points.get(i), "net point");
            PaperNetGenerator.Point second = Objects.requireNonNull(points.get((i + 1) % points.size()), "net point");
            double dx = second.x() - first.x();
            double dy = second.y() - first.y();
            if ((dx == 0d && dy == 0d) || !Double.isFinite(dx) || !Double.isFinite(dy)) {
                throw new IllegalArgumentException("Net " + kind + " has an invalid edge");
            }
            twiceArea += first.x() * second.y() - second.x() * first.y();
            minX = Math.min(minX, first.x());
            minY = Math.min(minY, first.y());
            maxX = Math.max(maxX, first.x());
            maxY = Math.max(maxY, first.y());
        }
        double area = Math.abs(twiceArea) / 2d;
        if (!Double.isFinite(area) || area <= 0d) {
            throw new IllegalArgumentException("Net " + kind + " must have finite positive area");
        }
        return new double[]{area, minX, minY, maxX, maxY};
    }
}
