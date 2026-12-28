package com.makerverse.platform.assistance;

import java.util.List;
import java.util.Locale;

/** Read-only, versioned choices. Applying a choice requires the normal validated save flow. */
public final class StudioTemplateCatalogue {
    public enum Studio { PAPER, BOOK, BRICK }
    public record Template(String id, int version, Studio studio, String label, List<String> requiredInputs) {
        public Template { requiredInputs = List.copyOf(requiredInputs); }
    }
    public record Suggestion(String outcome, List<Template> candidates) {
        public Suggestion { candidates = List.copyOf(candidates); }
    }
    private static final List<Template> TEMPLATES = List.of(
            new Template("paper-cube", 1, Studio.PAPER, "Cube", List.of("edge")),
            new Template("paper-cuboid", 1, Studio.PAPER, "Cuboid", List.of("width", "depth", "height")),
            new Template("paper-triangular-prism", 1, Studio.PAPER, "Triangular prism", List.of("a", "b", "c", "length")),
            new Template("paper-square-pyramid", 1, Studio.PAPER, "Square pyramid", List.of("baseEdge", "height")),
            new Template("book-saddle-stitch", 1, Studio.BOOK, "Saddle stitch",
                    List.of("printedPageCount", "signatureCapacity", "trim", "sheet", "stockThicknessMm")),
            new Template("book-pamphlet-stitch", 1, Studio.BOOK, "Pamphlet stitch",
                    List.of("printedPageCount", "signatureCapacity", "trim", "sheet", "stockThicknessMm")),
            new Template("brick-t10", 1, Studio.BRICK, "T10 generic catalogue",
                    List.of("placements", "catalogueRelease", "inventory")));

    private StudioTemplateCatalogue() { }

    public static List<Template> browse(Studio studio) {
        if (studio == null) throw new IllegalArgumentException("Studio required");
        return TEMPLATES.stream().filter(t -> t.studio() == studio).toList();
    }

    public static Template require(Studio studio, String id, int version) {
        return browse(studio).stream().filter(t -> t.id().equals(id) && t.version() == version)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown template version"));
    }

    /** Matches named choices only. No project data is read or changed. */
    public static Suggestion suggest(Studio studio, String query) {
        if (query == null || query.length() > 120) throw new IllegalArgumentException("Invalid query");
        String term = query.strip().toLowerCase(Locale.ROOT);
        var choices = browse(studio).stream().filter(t -> term.isEmpty()
                || t.label().toLowerCase(Locale.ROOT).contains(term) || t.id().equals(term)).toList();
        return new Suggestion(choices.isEmpty() ? "UNSUPPORTED" : choices.size() == 1
                ? "CONFIRM_REQUIRED" : "CLARIFICATION_REQUIRED", choices);
    }
}
