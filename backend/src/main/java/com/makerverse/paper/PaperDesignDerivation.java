package com.makerverse.paper;

import java.util.List;
import java.util.Objects;
import java.util.ArrayList;
import java.math.BigDecimal;

/** Pure deterministic bundle of Paper projections derived from one validated family model. */
public final class PaperDesignDerivation {
    private PaperDesignDerivation() { }

    /** Vector pixels in model millimetres, shared by both print exporters. */
    public record Pixel(double x, double y, double size) { }
    public record PanelLabel(String faceId, List<Pixel> pixels) {
        public PanelLabel { pixels = List.copyOf(pixels); }
    }

    /** Places vector labels inside convex panels with clearance up to 0.3 mm. */
    public static List<PanelLabel> panelLabels(PaperNetGenerator.Net net) {
        PaperNetGenerator.validate(net);
        List<PanelLabel> labels = new ArrayList<>();
        for (var face : net.faces()) {
            String text = face.id().toUpperCase(java.util.Locale.ROOT);
            double cx = face.points().stream().mapToDouble(PaperNetGenerator.Point::x).average().orElseThrow();
            double cy = face.points().stream().mapToDouble(PaperNetGenerator.Point::y).average().orElseThrow();
            List<Pixel> selected = null;
            double clearance = Math.min(0.3, centerClearance(face.points(), cx, cy) / 4);
            for (double cell = 0.45; cell >= 1e-9; cell /= 2) {
                double width = (4 * text.length() - 1) * cell, height = 5 * cell;
                double x = cx - width / 2, y = cy - height / 2;
                if (!inside(face.points(), x, y, width, height, clearance)) continue;
                List<Pixel> pixels = new ArrayList<>();
                for (int i = 0; i < text.length(); i++) {
                    String[] rows = glyph(text.charAt(i)).split("/");
                    for (int row = 0; row < 5; row++) for (int col = 0; col < 3; col++) {
                        if (rows[row].charAt(col) == '1') {
                            pixels.add(new Pixel(x + (4 * i + col) * cell, y + row * cell, cell * 0.85));
                        }
                    }
                }
                selected = pixels;
                break;
            }
            if (selected == null) throw new IllegalArgumentException("Panel is too small for a printed label: " + face.id());
            labels.add(new PanelLabel(face.id(), selected));
        }
        return List.copyOf(labels);
    }

    private static double centerClearance(List<PaperNetGenerator.Point> points, double x, double y) {
        double minimum = Double.POSITIVE_INFINITY;
        for (int i = 0; i < points.size(); i++) {
            var a = points.get(i); var b = points.get((i + 1) % points.size());
            double dx = b.x() - a.x(), dy = b.y() - a.y();
            minimum = Math.min(minimum, Math.abs(dx * (y - a.y()) - dy * (x - a.x())) / Math.hypot(dx, dy));
        }
        return minimum;
    }

    private static boolean inside(List<PaperNetGenerator.Point> polygon, double x, double y,
                                  double width, double height, double clearance) {
        double signed = 0;
        for (int i = 0; i < polygon.size(); i++) {
            var a = polygon.get(i); var b = polygon.get((i + 1) % polygon.size());
            signed += a.x() * b.y() - b.x() * a.y();
        }
        double direction = Math.signum(signed);
        if (direction == 0) return false;
        for (int i = 0; i < polygon.size(); i++) {
            var a = polygon.get(i); var b = polygon.get((i + 1) % polygon.size());
            double dx = b.x() - a.x(), dy = b.y() - a.y();
            double length = Math.hypot(dx, dy);
            if (!(length > 0)) return false;
            for (double px : new double[]{x, x + width}) for (double py : new double[]{y, y + height}) {
                if (direction * (dx * (py - a.y()) - dy * (px - a.x())) / length < clearance) return false;
            }
        }
        return true;
    }

    private static String glyph(char c) {
        return switch (c) {
            case 'A' -> "010/101/111/101/101";
            case 'B' -> "110/101/110/101/110";
            case 'C' -> "111/100/100/100/111";
            case 'D' -> "110/101/101/101/110";
            case 'E' -> "111/100/110/100/111";
            case 'H' -> "101/101/111/101/101";
            case 'I' -> "111/010/010/010/111";
            case 'N' -> "101/111/111/111/101";
            case 'O' -> "111/101/101/101/111";
            case 'P' -> "110/101/110/100/100";
            case 'R' -> "110/101/110/101/101";
            case 'S' -> "111/100/111/001/111";
            case 'T' -> "111/010/010/010/010";
            case 'U' -> "101/101/101/101/111";
            case 'W' -> "101/101/111/111/101";
            case '-' -> "000/000/111/000/000";
            default -> throw new IllegalArgumentException("Unsupported panel label character");
        };
    }

    /** One complete net per sheet. Areas include tabs and exclude no material for kerf or handling. */
    public record MaterialEstimate(int sheets, int copies, BigDecimal sheetAreaMm2, BigDecimal printableAreaMm2,
                                   BigDecimal occupiedAreaMm2, BigDecimal unusedAreaMm2,
                                   BigDecimal utilizationPercent, BigDecimal totalAreaMm2,
                                   BigDecimal estimatedMassGrams, List<String> warnings) {
        public MaterialEstimate { warnings = List.copyOf(warnings); }
    }

    public static MaterialEstimate estimate(PaperSolidGenerator.Model model, PaperSheetLayout.Sheet sheet,
                                            int copies, BigDecimal gsm) {
        if (copies < 1 || copies > 100) throw new IllegalArgumentException("Copies must be 1–100");
        if (gsm != null && (gsm.compareTo(BigDecimal.valueOf(20)) < 0 || gsm.compareTo(BigDecimal.valueOf(500)) > 0))
            throw new IllegalArgumentException("GSM must be 20–500");
        var assessment = assess(model, sheet);
        if (assessment.layout().status() != PaperSheetLayout.Status.FITS)
            throw new IllegalArgumentException("Material estimate requires a fitting sheet layout");
        var placement = assessment.layout().placement();
        boolean landscape = placement.sheetOrientation() == PaperSheetLayout.Orientation.LANDSCAPE;
        BigDecimal width = landscape ? sheet.heightMm() : sheet.widthMm();
        BigDecimal height = landscape ? sheet.widthMm() : sheet.heightMm();
        BigDecimal sheetArea = width.multiply(height);
        BigDecimal printable = width.subtract(sheet.leftMm()).subtract(sheet.rightMm())
                .multiply(height.subtract(sheet.topMm()).subtract(sheet.bottomMm()));
        BigDecimal occupied = BigDecimal.valueOf(assessment.design().measurements().cutAreaMm2());
        BigDecimal total = sheetArea.multiply(BigDecimal.valueOf(copies));
        BigDecimal unused = sheetArea.subtract(occupied).multiply(BigDecimal.valueOf(copies));
        BigDecimal percent = occupied.multiply(BigDecimal.valueOf(100)).divide(printable, java.math.MathContext.DECIMAL128);
        BigDecimal mass = gsm == null ? null : total.multiply(gsm).divide(BigDecimal.valueOf(1_000_000));
        List<String> warnings = new ArrayList<>();
        if (copies > 1) warnings.add("One sheet is used per copy; layouts are not nested.");
        if (percent.compareTo(BigDecimal.valueOf(50)) < 0) warnings.add("More than half the printable area is unused.");
        if (panelLabels(assessment.design().net()).stream().anyMatch(label ->
                label.pixels().getFirst().size() < 0.15)) warnings.add("Some printed panel labels may be difficult to read at this size.");
        return new MaterialEstimate(copies, copies, sheetArea, printable, occupied, unused, percent, total, mass, warnings);
    }

    public record Result(PaperSolidGenerator.Model model, PaperSolidGenerator.Solid solid,
                         PaperNetGenerator.Net net, PaperNetMarkings.Markings markings,
                         List<PaperAssemblyInstructions.Instruction> instructions,
                         PaperNetMeasurements.Measurements measurements) {
        public Result {
            Objects.requireNonNull(model, "model");
            Objects.requireNonNull(solid, "solid");
            Objects.requireNonNull(net, "net");
            Objects.requireNonNull(markings, "markings");
            instructions = List.copyOf(instructions);
            Objects.requireNonNull(measurements, "measurements");
        }
    }

    /** One deterministic domain result with its single-sheet fit status and blocking findings. */
    public record Assessment(Result design, PaperSheetLayout.Assessment layout) {
        public Assessment {
            Objects.requireNonNull(design, "design");
            Objects.requireNonNull(layout, "layout");
        }
    }

    /** Returns no partial result: invalid geometry throws the existing domain validation exception. */
    public static Result derive(PaperSolidGenerator.Model model) {
        Objects.requireNonNull(model, "model");
        PaperSolidGenerator.Solid solid = PaperSolidGenerator.generate(model);
        PaperNetGenerator.Net net = PaperNetGenerator.generate(model);
        PaperNetMarkings.Markings markings = PaperNetMarkings.generate(net);
        List<PaperAssemblyInstructions.Instruction> instructions = PaperAssemblyInstructions.generate(net);
        PaperNetMeasurements.Measurements measurements = PaperNetMeasurements.measure(net);
        return new Result(model, solid, net, markings, instructions, measurements);
    }

    /**
     * Derives the complete design before assessing its generated net against the selected sheet.
     * Valid designs remain available when the assessment reports a non-fit or invalid printable area.
     */
    public static Assessment assess(PaperSolidGenerator.Model model, PaperSheetLayout.Sheet sheet) {
        Objects.requireNonNull(sheet, "sheet");
        Result design = derive(model);
        return new Assessment(design, PaperSheetLayout.assess(design.net(), sheet));
    }
}
