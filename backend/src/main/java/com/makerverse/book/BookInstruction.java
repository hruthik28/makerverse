package com.makerverse.book;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Ordered assembly step linked to page-slot or binding-mark entities in the same derived design. */
public record BookInstruction(int index, String text, List<String> targetIds) {
    public BookInstruction {
        if (index < 1) throw new IllegalArgumentException("instruction index must be one-based");
        Objects.requireNonNull(text, "text");
        targetIds = List.copyOf(targetIds);
        if (text.isBlank() || targetIds.stream().anyMatch(id -> id == null || id.isBlank())
                || new HashSet<>(targetIds).size() != targetIds.size()) {
            throw new IllegalArgumentException("instruction text and targets must be nonblank and unique");
        }
    }
}
