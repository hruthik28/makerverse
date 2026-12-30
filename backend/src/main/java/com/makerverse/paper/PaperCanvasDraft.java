package com.makerverse.paper;

import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Unpublished pure layout experiment. No persistence or HTTP contract is registered. */
public final class PaperCanvasDraft {
    private PaperCanvasDraft() { }

    /** All sheet and placement lengths are integer micrometres. Origin is the sheet's top left. */
    public record Sheet(int width, int height, int top, int right, int bottom, int left) {
        public Sheet {
            if (width <= 0 || height <= 0 || width > 2_000_000 || height > 2_000_000
                    || top < 0 || right < 0 || bottom < 0 || left < 0
                    || (long) left + right >= width || (long) top + bottom >= height)
                throw new IllegalArgumentException("Invalid sheet or margins");
        }
    }
    public enum FoldDirection { MOUNTAIN, VALLEY }
    public record Item(UUID id, PaperSolidGenerator.Model model, int centerX, int centerY, int quarterTurns,
                       int foldStage, FoldDirection foldDirection) {
        public Item {
            Objects.requireNonNull(id); Objects.requireNonNull(model);
            Objects.requireNonNull(foldDirection);
            if (quarterTurns < 0 || quarterTurns > 3) throw new IllegalArgumentException("Invalid rotation");
            if (foldStage < 0) throw new IllegalArgumentException("Invalid fold stage");
        }
        public Item(UUID id, PaperSolidGenerator.Model model, int centerX, int centerY, int quarterTurns) {
            this(id, model, centerX, centerY, quarterTurns, 0, FoldDirection.MOUNTAIN);
        }
    }
    /** List order is the stable drawing order. */
    public record Draft(Sheet sheet, List<Item> items) {
        public Draft {
            Objects.requireNonNull(sheet); items = List.copyOf(items);
            if (items.isEmpty() || items.size() > 100) throw new IllegalArgumentException("Use 1 to 100 objects");
            var ids = new HashSet<UUID>();
            for (var item : items) if (!ids.add(item.id())) throw new IllegalArgumentException("Duplicate object ID");
        }
    }
    public record Projected(Item item, PaperDesignDerivation.Result design, double m00, double m10,
                            double m01, double m11, double tx, double ty) {
        public PaperNetGenerator.Point transform(PaperNetGenerator.Point p) {
            return new PaperNetGenerator.Point(m00*p.x()+m01*p.y()+tx, m10*p.x()+m11*p.y()+ty);
        }
    }
    public record Finding(UUID objectId, String code, UUID otherId) { }
    public record Layout(List<Projected> objects, List<Finding> findings) {
        public Layout { objects = List.copyOf(objects); findings = List.copyOf(findings); }
        public boolean fits() { return findings.isEmpty(); }
    }

    public static Layout assess(Draft draft) {
        var projected = new ArrayList<Projected>();
        var areas = new ArrayList<Area>();
        var findings = new ArrayList<Finding>();
        var sheet = draft.sheet();
        var printable = new Area(new Rectangle2D.Double(sheet.left()/1000d, sheet.top()/1000d,
                (sheet.width()-sheet.left()-sheet.right())/1000d, (sheet.height()-sheet.top()-sheet.bottom())/1000d));
        for (var item : draft.items()) {
            var design = PaperDesignDerivation.derive(item.model());
            if (item.foldStage() > design.instructions().size()) throw new IllegalArgumentException("Unsupported fold stage");
            var bounds = design.net().cutBounds();
            double cx = (bounds.minX()+bounds.maxX())/2, cy = (bounds.minY()+bounds.maxY())/2;
            int[] cos = {1, 0, -1, 0}, sin = {0, 1, 0, -1};
            int c = cos[item.quarterTurns()], s = sin[item.quarterTurns()];
            double tx = item.centerX()/1000d - c*cx + s*cy, ty = item.centerY()/1000d - s*cx - c*cy;
            var object = new Projected(item, design, c, s, -s, c, tx, ty);
            var transform = new AffineTransform(c, s, -s, c, tx, ty);
            var area = new Area();
            for (var face : design.net().faces()) area.add(polygon(face.points()));
            for (var tab : design.net().tabs()) area.add(polygon(tab.points()));
            area.transform(transform);
            var outside = new Area(area); outside.subtract(printable);
            if (!outside.isEmpty()) findings.add(new Finding(item.id(), "OUTSIDE_PRINTABLE_AREA", null));
            for (int i = 0; i < areas.size(); i++) {
                var overlap = new Area(area); overlap.intersect(areas.get(i));
                if (!overlap.isEmpty()) findings.add(new Finding(item.id(), "OBJECT_OVERLAP", projected.get(i).item().id()));
            }
            projected.add(object); areas.add(area);
        }
        return new Layout(projected, findings);
    }

    private static Area polygon(List<PaperNetGenerator.Point> points) {
        var path = new Path2D.Double();
        path.moveTo(points.getFirst().x(), points.getFirst().y());
        for (int i = 1; i < points.size(); i++) path.lineTo(points.get(i).x(), points.get(i).y());
        path.closePath(); return new Area(path);
    }
}
