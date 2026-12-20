package com.makerverse.paper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Pure OD-PAPER-08 single-net placement and inclusive sheet-fit assessment. */
public final class PaperSheetLayout {
    private static final BigDecimal MIN_SHEET_MM = new BigDecimal("1.0");
    private static final BigDecimal MAX_SHEET_MM = new BigDecimal("1200.0");
    private static final BigDecimal MAX_MARGIN_MM = new BigDecimal("100.0");

    private PaperSheetLayout() { }

    public enum Orientation { AS_SUPPLIED, PORTRAIT, LANDSCAPE }
    public enum Status { FITS, DOES_NOT_FIT, INVALID }

    public record Sheet(BigDecimal widthMm, BigDecimal heightMm, BigDecimal topMm, BigDecimal rightMm,
                        BigDecimal bottomMm, BigDecimal leftMm, List<Orientation> orientations) {
        public Sheet {
            dimension(widthMm, "width");
            dimension(heightMm, "height");
            margin(topMm, "top");
            margin(rightMm, "right");
            margin(bottomMm, "bottom");
            margin(leftMm, "left");
            if (orientations == null || orientations.isEmpty() || orientations.stream().anyMatch(Objects::isNull)
                    || new HashSet<>(orientations).size() != orientations.size()
                    || (orientations.contains(Orientation.AS_SUPPLIED) && orientations.size() != 1)) {
                throw new IllegalArgumentException("Sheet requires unique permitted orientations");
            }
            orientations = orientations.stream().sorted(Comparator.comparingInt(Enum::ordinal)).toList();
        }
    }

    public record Bounds(double minX, double minY, double maxX, double maxY) {
        public Bounds {
            if (!Double.isFinite(minX) || !Double.isFinite(minY) || !Double.isFinite(maxX)
                    || !Double.isFinite(maxY) || maxX < minX || maxY < minY) {
                throw new IllegalArgumentException("Layout bounds must be finite and ordered");
            }
        }
    }

    public record Placement(Orientation sheetOrientation, int netRotationDegrees, double offsetXmm,
                            double offsetYmm, Bounds printableBounds, Bounds placedBounds) {
        public Placement {
            Objects.requireNonNull(sheetOrientation, "sheetOrientation");
            Objects.requireNonNull(printableBounds, "printableBounds");
            Objects.requireNonNull(placedBounds, "placedBounds");
            if ((netRotationDegrees != 0 && netRotationDegrees != 90)
                    || !Double.isFinite(offsetXmm) || !Double.isFinite(offsetYmm)) {
                throw new IllegalArgumentException("Placement transform is invalid");
            }
        }
    }

    public record Finding(String code, String message) {
        public Finding {
            if (code == null || code.isBlank() || message == null || message.isBlank()) {
                throw new IllegalArgumentException("Layout finding requires a code and message");
            }
        }
    }

    public record Assessment(Status status, Placement placement, List<Finding> findings) {
        public Assessment {
            Objects.requireNonNull(status, "status");
            findings = List.copyOf(findings);
            if ((status == Status.FITS) != (placement != null)) {
                throw new IllegalArgumentException("Only a fitting layout has a placement");
            }
        }
    }

    public static Assessment assess(PaperNetGenerator.Net net, Sheet sheet) {
        Objects.requireNonNull(net, "net");
        Objects.requireNonNull(sheet, "sheet");
        PaperNetGenerator.validate(net);

        List<Orientation> orientations = sheet.orientations();
        List<Printable> printables = new ArrayList<>();
        for (Orientation orientation : orientations) {
            BigDecimal sheetWidth = orientation == Orientation.LANDSCAPE ? sheet.heightMm() : sheet.widthMm();
            BigDecimal sheetHeight = orientation == Orientation.LANDSCAPE ? sheet.widthMm() : sheet.heightMm();
            BigDecimal usableWidth = sheetWidth.subtract(sheet.leftMm()).subtract(sheet.rightMm());
            BigDecimal usableHeight = sheetHeight.subtract(sheet.topMm()).subtract(sheet.bottomMm());
            if (usableWidth.signum() > 0 && usableHeight.signum() > 0) {
                printables.add(new Printable(orientation, sheetWidth.doubleValue(), sheetHeight.doubleValue(),
                        usableWidth.doubleValue(), usableHeight.doubleValue(), sheet.leftMm().doubleValue(),
                        sheet.bottomMm().doubleValue()));
            }
        }
        if (printables.isEmpty()) {
            return new Assessment(Status.INVALID, null, List.of(new Finding("ZERO_PRINTABLE_AREA",
                    "Margins leave no positive printable sheet area.")));
        }

        List<Point> points = points(net);
        for (Printable printable : printables) {
            for (int rotation : List.of(0, 90)) {
                Bounds raw = bounds(points, rotation, 0d, 0d);
                double usableWidth = printable.usableWidthMm();
                double usableHeight = printable.usableHeightMm();
                // Inclusive exact-fit boundary; no arbitrary epsilon or geometry adjustment.
                if (raw.maxX() - raw.minX() <= usableWidth && raw.maxY() - raw.minY() <= usableHeight) {
                    double dx = printable.leftMm() + (usableWidth - (raw.maxX() - raw.minX())) / 2d - raw.minX();
                    double dy = printable.bottomMm() + (usableHeight - (raw.maxY() - raw.minY())) / 2d - raw.minY();
                    Bounds printableBounds = new Bounds(printable.leftMm(), printable.bottomMm(),
                            printable.leftMm() + usableWidth, printable.bottomMm() + usableHeight);
                    return new Assessment(Status.FITS,
                            new Placement(printable.orientation(), rotation, dx, dy, printableBounds,
                                    bounds(points, rotation, dx, dy)), List.of());
                }
            }
        }
        return new Assessment(Status.DOES_NOT_FIT, null, List.of(new Finding("LAYOUT_DOES_NOT_FIT",
                "The complete generated net and tabs do not fit any permitted printable sheet orientation.")));
    }

    private static List<Point> points(PaperNetGenerator.Net net) {
        List<Point> points = new ArrayList<>();
        for (PaperNetGenerator.Face face : net.faces()) {
            face.points().forEach(point -> points.add(new Point(point.x(), point.y())));
        }
        for (PaperNetGenerator.Tab tab : net.tabs()) {
            tab.points().forEach(point -> points.add(new Point(point.x(), point.y())));
        }
        return List.copyOf(points);
    }

    private static Bounds bounds(List<Point> points, int rotation, double dx, double dy) {
        double minX = Double.POSITIVE_INFINITY, minY = minX;
        double maxX = Double.NEGATIVE_INFINITY, maxY = maxX;
        for (Point point : points) {
            double x = rotation == 90 ? -point.y() : point.x();
            double y = rotation == 90 ? point.x() : point.y();
            minX = Math.min(minX, x + dx);
            minY = Math.min(minY, y + dy);
            maxX = Math.max(maxX, x + dx);
            maxY = Math.max(maxY, y + dy);
        }
        return new Bounds(minX, minY, maxX, maxY);
    }

    private static void dimension(BigDecimal value, String field) {
        if (value == null || value.compareTo(MIN_SHEET_MM) < 0 || value.compareTo(MAX_SHEET_MM) > 0) {
            throw new IllegalArgumentException("Sheet " + field + " must be 1.0–1,200.0 mm");
        }
    }

    private static void margin(BigDecimal value, String field) {
        if (value == null || value.signum() < 0 || value.compareTo(MAX_MARGIN_MM) > 0) {
            throw new IllegalArgumentException("Sheet " + field + " margin must be 0–100 mm");
        }
    }

    private record Point(double x, double y) { }
    private record Printable(Orientation orientation, double sheetWidthMm, double sheetHeightMm,
                             double usableWidthMm, double usableHeightMm, double leftMm, double bottomMm) { }
}
