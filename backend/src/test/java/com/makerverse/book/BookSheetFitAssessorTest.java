package com.makerverse.book;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookSheetFitAssessorTest {
    private final BookImpositionPlanner planner = new BookImpositionPlanner();
    private final BookSheetFitAssessor assessor = new BookSheetFitAssessor();

    @Test
    void allFourExplicitMarginsAllowInclusiveExactBoundaryFit() {
        BookImposition imposition = planner.derive(configuration(BookBinding.SADDLE_STITCH));

        BookSheetFit fit = assessor.assess(imposition, margins("5", "15", "5", "15"));

        assertEquals(BookSheetFit.Status.FITS, fit.status());
        assertTrue(fit.outOfBoundsSlotIds().isEmpty());
    }

    @Test
    void exactDecimalMarginsClassifyJustInsideAndJustOutsideWithoutTolerance() {
        BookImposition imposition = planner.derive(configuration(BookBinding.PAMPHLET_STITCH));

        BookSheetFit inside = assessor.assess(imposition, margins("4.99", "15", "5", "15"));
        BookSheetFit outside = assessor.assess(imposition, margins("5.01", "15", "5", "15"));

        assertEquals(BookSheetFit.Status.FITS, inside.status());
        assertEquals(BookSheetFit.Status.DOES_NOT_FIT, outside.status());
        assertFalse(outside.outOfBoundsSlotIds().isEmpty());
    }

    @Test
    void eachMarginEdgeIndependentlyConstrainsThePrintableArea() {
        BookImposition imposition = planner.derive(configuration(BookBinding.SADDLE_STITCH));
        List<BookSheetMargins> tooTightByEdge = List.of(
                margins("5.01", "15", "5", "15"),
                margins("5", "15.01", "5", "15"),
                margins("5", "15", "5.01", "15"),
                margins("5", "15", "5", "15.01"));

        for (BookSheetMargins margins : tooTightByEdge) {
            assertEquals(BookSheetFit.Status.DOES_NOT_FIT, assessor.assess(imposition, margins).status());
        }
    }

    @Test
    void allSupportedBindingPageAndCapacityTuplesHaveDeterministicFitResults() {
        for (BookBinding binding : BookBinding.values()) {
            for (int pages = 8; pages <= 64; pages += 4) {
                for (int capacity = 8; capacity <= 64; capacity += 4) {
                    BookConfiguration config = BookConfiguration.parse(binding, pages, capacity,
                            "100.25", "140.5", "241.7", "161.1");
                    BookImposition imposition = planner.derive(config);
                    BookSheetMargins margins = margins("10.3", "20.6", "10.3", "20.6");

                    BookSheetFit first = assessor.assess(imposition, margins);
                    assertEquals(first, assessor.assess(imposition, margins));
                    assertEquals(BookSheetFit.Status.FITS, first.status());
                }
            }
        }
    }

    @Test
    void tooSmallPrintableAreaListsOutsideSlotsInStableImpositionOrder() {
        BookImposition imposition = planner.derive(configuration(BookBinding.SADDLE_STITCH));
        BookSheetFit fit = assessor.assess(imposition, margins("5", "65", "5", "65"));

        List<String> expected = imposition.signatures().stream().flatMap(s -> s.sheets().stream())
                .flatMap(sheet -> sheet.sides().stream()).flatMap(side -> side.slots().stream())
                .map(BookImposition.PageSlot::slotId).toList();
        assertEquals(BookSheetFit.Status.DOES_NOT_FIT, fit.status());
        assertEquals(expected, fit.outOfBoundsSlotIds());
    }

    @Test
    void missingMarginsAndNegativeMarginsAreRejectedRatherThanDefaulted() {
        BookImposition imposition = planner.derive(configuration(BookBinding.SADDLE_STITCH));
        BookValidationException missing = assertThrows(BookValidationException.class,
                () -> assessor.assess(imposition, null));
        assertEquals("SHEET_MARGINS_REQUIRED", missing.code());
        assertEquals("/sheet/margins", missing.field());
        BookValidationException missingEdge = assertThrows(BookValidationException.class,
                () -> new BookSheetMargins(bd("1"), bd("1"), null, bd("1")));
        assertEquals("/sheet/margins/bottom", missingEdge.field());
        BookValidationException negative = assertThrows(BookValidationException.class,
                () -> margins("-0.01", "0", "0", "0"));
        assertEquals("SHEET_MARGIN_INVALID", negative.code());
        assertEquals("/sheet/margins/top", negative.field());
    }

    private BookConfiguration configuration(BookBinding binding) {
        return BookConfiguration.parse(binding, 12, 8, "100", "140", "230", "150");
    }

    private static BookSheetMargins margins(String top, String right, String bottom, String left) {
        return new BookSheetMargins(bd(top), bd(right), bd(bottom), bd(left));
    }

    private static BigDecimal bd(String value) { return new BigDecimal(value); }
}
