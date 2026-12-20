package com.makerverse.feasibility.paper;

import java.util.List;

/** Candidate digital fold mapping only; it does not assert physical assembly suitability. */
public record PaperInstruction(int index, String text, List<String> targetIds) {
    public PaperInstruction { targetIds = List.copyOf(targetIds); }
}
