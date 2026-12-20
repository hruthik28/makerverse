package com.makerverse.book;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** Deterministic two-sided signature imposition in millimetres; null page numbers are explicit blanks. */
public record BookImposition(BookBinding bindingType, String unit, List<Signature> signatures) {
    public BookImposition {
        Objects.requireNonNull(bindingType, "bindingType");
        if (!"mm".equals(unit)) throw new IllegalArgumentException("unit must be mm");
        signatures = List.copyOf(signatures);
    }

    public record Signature(int index, List<Sheet> sheets) {
        public Signature {
            if (index < 1) throw new IllegalArgumentException("signature index must be one-based");
            sheets = List.copyOf(sheets);
        }
    }

    public record Sheet(int index, BigDecimal widthMm, BigDecimal heightMm, List<Side> sides) {
        public Sheet {
            if (index < 1) throw new IllegalArgumentException("sheet index must be one-based");
            Objects.requireNonNull(widthMm, "widthMm");
            Objects.requireNonNull(heightMm, "heightMm");
            sides = List.copyOf(sides);
        }

        public Side side(SideName name) {
            return sides.stream().filter(side -> side.name() == name).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("missing side " + name));
        }
    }

    public record Side(SideName name, List<PageSlot> slots) {
        public Side {
            Objects.requireNonNull(name, "name");
            slots = List.copyOf(slots);
            if (slots.size() != 2) throw new IllegalArgumentException("each side must have two page slots");
        }
    }

    public record PageSlot(String slotId, Integer pageNumber, BigDecimal xMm, BigDecimal yMm,
                           BigDecimal widthMm, BigDecimal heightMm, BigDecimal rotationDegrees) {
        public PageSlot {
            Objects.requireNonNull(slotId, "slotId");
            Objects.requireNonNull(xMm, "xMm");
            Objects.requireNonNull(yMm, "yMm");
            Objects.requireNonNull(widthMm, "widthMm");
            Objects.requireNonNull(heightMm, "heightMm");
            Objects.requireNonNull(rotationDegrees, "rotationDegrees");
            if (slotId.isBlank() || (pageNumber != null && pageNumber < 1)) {
                throw new IllegalArgumentException("invalid page slot identity");
            }
        }
    }

    public enum SideName { FRONT, BACK }
}
