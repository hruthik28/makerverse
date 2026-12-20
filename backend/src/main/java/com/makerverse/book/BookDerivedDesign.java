package com.makerverse.book;

import java.util.List;
import java.util.Objects;
import java.util.HashSet;
import java.util.Set;

/** Complete deterministic private domain derivation for a candidate Book configuration. */
public record BookDerivedDesign(BookImposition imposition, BookSummary summary, List<BookMark> marks,
                                BookMaterialEstimate materials, List<BookInstruction> instructions,
                                List<String> validationFindings, List<BookToolEstimate> tools) {
    public BookDerivedDesign(BookImposition imposition, BookSummary summary, List<BookMark> marks,
                             BookMaterialEstimate materials, List<BookInstruction> instructions,
                             List<String> validationFindings) {
        this(imposition, summary, marks, materials, instructions, validationFindings, List.of());
    }
    public BookDerivedDesign {
        Objects.requireNonNull(imposition, "imposition");
        Objects.requireNonNull(summary, "summary");
        marks = List.copyOf(marks);
        Objects.requireNonNull(materials, "materials");
        instructions = List.copyOf(instructions);
        validationFindings = List.copyOf(validationFindings);
        tools = List.copyOf(tools);
        Set<String> entityIds = new HashSet<>();
        imposition.signatures().stream().flatMap(signature -> signature.sheets().stream())
                .flatMap(sheet -> sheet.sides().stream()).flatMap(side -> side.slots().stream())
                .map(BookImposition.PageSlot::slotId).forEach(entityIds::add);
        marks.stream().map(BookMark::id).forEach(entityIds::add);
        for (int i = 0; i < instructions.size(); i++) {
            BookInstruction instruction = instructions.get(i);
            if (instruction.index() != i + 1 || !entityIds.containsAll(instruction.targetIds())) {
                throw new IllegalArgumentException("instructions must be ordered and target derived entities");
            }
        }
    }
}
