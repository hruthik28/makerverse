package com.makerverse.book;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookBindingReferenceTest {
    @Test
    void configuredThicknessChangesSpineAndCoverWithoutChangingPages() {
        var config = BookConfiguration.parse(BookBinding.PAMPHLET_STITCH, 16, 8,
                "100", "210", "220", "210", "0.25");
        var design = new BookDesignDeriver().derive(config);
        decimal("2.00", design.materials().spineWidthMm());
        decimal("202.00", design.materials().coverWidthMm());
        decimal("1248.00", design.materials().threadLengthMm());
        assertEquals(16, design.summary().printedPageCount());
        assertTrue(design.tools().stream().anyMatch(tool -> tool.name().equals("Awl") && tool.quantity() == 1));
    }

    @Test
    void thicknessRejectsOutOfBoundsAndMalformedTokens() {
        for (String value : List.of("0", "0.00", "2.01", "0.001", "1e-1", " 0.10", "-1", "999999999")) {
            var failure = assertThrows(BookValidationException.class, () -> BookConfiguration.parse(
                    BookBinding.SADDLE_STITCH, 8, 8, "100", "210", "220", "210", value));
            assertEquals("/stockThicknessMm", failure.field());
        }
    }
    @Test
    void eightPageSaddleHasNestedSheetOrderAndTwoStaples() {
        BookDerivedDesign design = derive(BookBinding.SADDLE_STITCH, 8, 8);
        var sheets = design.imposition().signatures().getFirst().sheets();
        assertEquals(List.of(8, 1, 2, 7), slots(sheets.getFirst()));
        assertEquals(List.of(6, 3, 4, 5), slots(sheets.get(1)));
        assertEquals(2, design.materials().stapleCount());
        decimal("0", design.materials().threadLengthMm());
        assertEquals(List.of("1/3", "2/3"), design.marks().stream()
                .filter(mark -> mark.sheetIndex() == 1 && mark.side() == BookImposition.SideName.FRONT)
                .map(mark -> mark.yOffsetNumerator() + "/" + mark.yOffsetDenominator()).toList());
        assertTrue(design.marks().stream().allMatch(mark -> mark.kind() == BookMark.MarkKind.STAPLE));
    }

    @Test
    void eightPagePamphletUsesSewingHolesAndThreadInsteadOfStaples() {
        BookDerivedDesign design = derive(BookBinding.PAMPHLET_STITCH, 8, 8);
        assertEquals(List.of("1/4", "1/2", "3/4"), design.marks().stream()
                .filter(mark -> mark.sheetIndex() == 1 && mark.side() == BookImposition.SideName.FRONT)
                .map(mark -> mark.yOffsetNumerator() + "/" + mark.yOffsetDenominator()).toList());
        assertTrue(design.marks().stream().allMatch(mark -> mark.kind() == BookMark.MarkKind.SEWING_HOLE));
        assertEquals(0, design.materials().stapleCount());
        decimal("0.40", design.materials().spineWidthMm());
        decimal("200.40", design.materials().coverWidthMm());
        decimal("620.8", design.materials().threadLengthMm());
        decimal("7.392", design.materials().bodyPaperMassGrams());
        decimal("3.36672", design.materials().coverMassGrams());
    }

    private static BookDerivedDesign derive(BookBinding binding, int pages, int capacity) {
        return new BookDesignDeriver().derive(BookConfiguration.parse(binding, pages, capacity,
                "100", "210", "220", "210"));
    }

    private static List<Integer> slots(BookImposition.Sheet sheet) {
        return sheet.sides().stream().flatMap(side -> side.slots().stream())
                .map(BookImposition.PageSlot::pageNumber).toList();
    }

    private static void decimal(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }
}
