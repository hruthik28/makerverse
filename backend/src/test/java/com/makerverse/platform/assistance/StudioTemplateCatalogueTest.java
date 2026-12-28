package com.makerverse.platform.assistance;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.makerverse.platform.assistance.StudioTemplateCatalogue.Studio.*;

class StudioTemplateCatalogueTest {
    @Test
    void suggestionsRequireConfirmationAndRemainStudioScoped() {
        assertEquals(4, StudioTemplateCatalogue.browse(PAPER).size());
        assertEquals("CLARIFICATION_REQUIRED", StudioTemplateCatalogue.suggest(PAPER, "").outcome());
        var match = StudioTemplateCatalogue.suggest(PAPER, "  square pyramid ");
        assertEquals("CONFIRM_REQUIRED", match.outcome());
        assertEquals("paper-square-pyramid", match.candidates().getFirst().id());
        assertEquals("UNSUPPORTED", StudioTemplateCatalogue.suggest(BOOK, "square pyramid").outcome());
        assertEquals("UNSUPPORTED", StudioTemplateCatalogue.suggest(BRICK, "unknown").outcome());
        assertThrows(IllegalArgumentException.class, () -> StudioTemplateCatalogue.suggest(PAPER, "a".repeat(121)));
    }

    @Test
    void cataloguesCannotBeMutated() {
        var templates = StudioTemplateCatalogue.browse(BOOK);
        assertThrows(UnsupportedOperationException.class, () -> templates.clear());
        assertThrows(UnsupportedOperationException.class, () -> templates.getFirst().requiredInputs().clear());
    }
}
