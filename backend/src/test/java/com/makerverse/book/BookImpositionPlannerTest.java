package com.makerverse.book;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookImpositionPlannerTest {
    private final BookImpositionPlanner planner = new BookImpositionPlanner();
    private final BookDesignDeriver deriver = new BookDesignDeriver(planner);

    @Test
    void everyApprovedPageCountAndCapacityPreservesEachPrintedPageExactlyOnce() {
        for (BookBinding binding : BookBinding.values()) {
            for (int pages = 8; pages <= 64; pages += 4) {
                for (int capacity = 8; capacity <= 64; capacity += 4) {
                    BookImposition result = planner.derive(configuration(binding, pages, capacity,
                            "100", "140", "230", "150"));
                    List<Integer> imposed = result.signatures().stream()
                            .flatMap(signature -> signature.sheets().stream())
                            .flatMap(sheet -> sheet.sides().stream())
                            .flatMap(side -> side.slots().stream())
                            .map(BookImposition.PageSlot::pageNumber)
                            .filter(java.util.Objects::nonNull)
                            .sorted().toList();
                    assertEquals(pages, imposed.size(), binding + " pages=" + pages + " capacity=" + capacity);
                    for (int page = 1; page <= pages; page++) {
                        assertEquals(page, imposed.get(page - 1), "every printed page occurs once");
                    }
                    long blanks = result.signatures().stream().flatMap(signature -> signature.sheets().stream())
                            .flatMap(sheet -> sheet.sides().stream()).flatMap(side -> side.slots().stream())
                            .filter(slot -> slot.pageNumber() == null).count();
                    assertEquals((long) result.signatures().size() * capacity - pages, blanks);
                }
            }
        }
    }

    @Test
    void asymmetricPageOrderAndExplicitBlankSlotsMatchTheApprovedCandidateRule() {
        BookImposition result = planner.derive(configuration(BookBinding.SADDLE_STITCH, 12, 8,
                "100", "140", "230", "150"));

        assertEquals(2, result.signatures().size());
        BookImposition.Sheet first = result.signatures().getFirst().sheets().getFirst();
        assertEquals(List.of(8, 1), pageNumbers(first.side(BookImposition.SideName.FRONT)));
        assertEquals(List.of(2, 7), pageNumbers(first.side(BookImposition.SideName.BACK)));
        BookImposition.Sheet secondSignatureFirstSheet = result.signatures().get(1).sheets().getFirst();
        assertEquals(java.util.Arrays.asList(null, 9), pageNumbersAllowingBlanks(
                secondSignatureFirstSheet.side(BookImposition.SideName.FRONT)));
        assertEquals(java.util.Arrays.asList(10, null), pageNumbersAllowingBlanks(
                secondSignatureFirstSheet.side(BookImposition.SideName.BACK)));
    }

    @Test
    void exactTwoPageSheetBoundaryFitsAndCoordinatesRemainExactDecimalMillimetres() {
        BookImposition result = planner.derive(configuration(BookBinding.PAMPHLET_STITCH, 8, 8,
                "100.25", "140.5", "200.50", "140.5"));
        BookImposition.Sheet sheet = result.signatures().getFirst().sheets().getFirst();

        assertDecimal("0", sheet.side(BookImposition.SideName.FRONT).slots().getFirst().xMm());
        assertDecimal("0", sheet.side(BookImposition.SideName.FRONT).slots().getFirst().yMm());
        assertDecimal("100.25", sheet.side(BookImposition.SideName.FRONT).slots().getFirst().widthMm());
        assertDecimal("140.5", sheet.side(BookImposition.SideName.FRONT).slots().getFirst().heightMm());
        assertDecimal("100.25", sheet.side(BookImposition.SideName.FRONT).slots().get(1).xMm());
    }

    @Test
    void rejectsSheetThatIsJustNarrowerThanTwoTrimmedPages() {
        BookValidationException failure = assertThrows(BookValidationException.class,
                () -> planner.derive(configuration(BookBinding.SADDLE_STITCH, 8, 8,
                        "100.25", "140.5", "200.49", "140.5")));
        assertEquals("SHEET_TOO_SMALL", failure.code());
        assertEquals("/sheet/width", failure.field());
    }

    @Test
    void rejectsInvalidPageCountsCapacitiesAndDegenerateDimensionsWithFieldErrors() {
        assertFieldError(configuration(BookBinding.SADDLE_STITCH, 7, 8, "100", "140", "200", "140"),
                "PAGE_COUNT_INVALID", "/printedPageCount");
        assertFieldError(configuration(BookBinding.SADDLE_STITCH, 12, 10, "100", "140", "200", "140"),
                "SIGNATURE_CAPACITY_INVALID", "/signatureCapacity");
        BookValidationException zeroTrim = assertThrows(BookValidationException.class,
                () -> configuration(BookBinding.SADDLE_STITCH, 8, 8, "0", "140", "200", "140"));
        assertEquals("TRIM_DIMENSION_INVALID", zeroTrim.code());
        assertEquals("/trim/width", zeroTrim.field());
        BookValidationException zeroSheet = assertThrows(BookValidationException.class,
                () -> configuration(BookBinding.PAMPHLET_STITCH, 8, 8, "100", "140", "200", "0"));
        assertEquals("SHEET_DIMENSION_INVALID", zeroSheet.code());
        assertEquals("/sheet/height", zeroSheet.field());
    }

    @Test
    void trimWidthAndHeightAreRequiredDirectDecimalMillimetreInputs() {
        BookValidationException missingWidth = assertThrows(BookValidationException.class,
                () -> BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                        null, "140", "230", "150"));
        assertEquals("TRIM_DIMENSION_INVALID", missingWidth.code());
        assertEquals("/trim/width", missingWidth.field());

        BookValidationException missingHeight = assertThrows(BookValidationException.class,
                () -> BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                        "100", null, "230", "150"));
        assertEquals("TRIM_DIMENSION_INVALID", missingHeight.code());
        assertEquals("/trim/height", missingHeight.field());

        BookImposition result = planner.derive(configuration(BookBinding.SADDLE_STITCH, 8, 8,
                "100.25", "140.5", "230", "150"));
        BookImposition.PageSlot first = result.signatures().getFirst().sheets().getFirst()
                .side(BookImposition.SideName.FRONT).slots().getFirst();
        assertDecimal("100.25", first.widthMm());
        assertDecimal("140.5", first.heightMm());
    }

    @Test
    void outputIsDeterministicImmutableAndBindingDiscriminatorIsPreserved() {
        BookConfiguration saddle = configuration(BookBinding.SADDLE_STITCH, 20, 12,
                "100", "140", "220", "150");
        BookImposition first = planner.derive(saddle);
        BookImposition repeated = planner.derive(saddle);
        BookImposition pamphlet = planner.derive(configuration(BookBinding.PAMPHLET_STITCH, 20, 12,
                "100", "140", "220", "150"));

        assertEquals(first, repeated);
        assertEquals(BookBinding.SADDLE_STITCH, first.bindingType());
        assertEquals(BookBinding.PAMPHLET_STITCH, pamphlet.bindingType());
        assertNotEquals(first.bindingType(), pamphlet.bindingType());
        assertThrows(UnsupportedOperationException.class, () -> first.signatures().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> first.signatures().getFirst().sheets().clear());
    }

    @Test
    void saddleCandidateUsesExactStapleFractionsAndDocumentedMaterialEquations() {
        BookConfiguration input = configuration(BookBinding.SADDLE_STITCH, 12, 8,
                "100", "200", "220", "210");
        BookDerivedDesign design = deriver.derive(input);

        assertEquals(16, design.marks().size()); // two signatures x two sheets x two sides x two positions
        assertTrue(design.marks().stream().allMatch(mark -> mark.kind() == BookMark.MarkKind.STAPLE));
        assertEquals(1, design.marks().getFirst().yOffsetNumerator());
        assertEquals(3, design.marks().getFirst().yOffsetDenominator());
        assertDecimal("110", design.marks().getFirst().xMm());
        assertEquals(0, design.materials().bodyPaperMassGrams().compareTo(new BigDecimal("14.784")));
        assertDecimal("0.60", design.materials().spineWidthMm());
        assertDecimal("200.60", design.materials().coverWidthMm());
        assertEquals(4, design.materials().stapleCount());
        assertDecimal("0", design.materials().threadLengthMm());
        assertEquals(10, design.instructions().size());
        assertEquals(java.util.stream.IntStream.rangeClosed(1, design.instructions().size()).boxed().toList(),
                design.instructions().stream().map(BookInstruction::index).toList());
        java.util.Set<String> slotIds = design.imposition().signatures().stream()
                .flatMap(signature -> signature.sheets().stream()).flatMap(sheet -> sheet.sides().stream())
                .flatMap(side -> side.slots().stream()).map(BookImposition.PageSlot::slotId)
                .collect(java.util.stream.Collectors.toSet());
        java.util.Set<String> markIds = design.marks().stream().map(BookMark::id)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(slotIds, new java.util.HashSet<>(design.instructions().getFirst().targetIds()));
        assertTrue(design.instructions().stream().filter(step -> step.text().startsWith("Fold sheet"))
                .allMatch(step -> step.targetIds().size() == 4 && slotIds.containsAll(step.targetIds())));
        assertTrue(design.instructions().stream().filter(step -> step.text().startsWith("Candidate saddle"))
                .allMatch(step -> !step.targetIds().isEmpty() && markIds.containsAll(step.targetIds())));
        assertTrue(design.instructions().stream().allMatch(step -> slotIds.containsAll(step.targetIds())
                || markIds.containsAll(step.targetIds())));
        assertTrue(design.validationFindings().isEmpty());
    }

    @Test
    void pamphletCandidateUsesThreeExactHoleFractionsAndThreadEstimateOnly() {
        BookDerivedDesign design = deriver.derive(configuration(BookBinding.PAMPHLET_STITCH, 16, 8,
                "100", "200", "220", "210"));

        assertEquals(24, design.marks().size());
        assertTrue(design.marks().stream().allMatch(mark -> mark.kind() == BookMark.MarkKind.SEWING_HOLE));
        assertEquals(List.of("1/4", "1/2", "3/4"), design.marks().stream()
                .filter(mark -> mark.signatureIndex() == 1 && mark.sheetIndex() == 1
                        && mark.side() == BookImposition.SideName.FRONT)
                .map(mark -> mark.yOffsetNumerator() + "/" + mark.yOffsetDenominator()).toList());
        assertEquals(0, design.materials().stapleCount());
        assertDecimal("1203.2", design.materials().threadLengthMm());
        assertEquals(4, design.materials().bodySheets());
        assertTrue(design.instructions().stream().anyMatch(step -> step.text().contains("pierce the three listed spine positions")
                && !step.targetIds().isEmpty()));
        assertTrue(design.instructions().stream().noneMatch(step -> step.text().contains("staple marks")));
    }

    @Test
    void thirdAndRepeatedDerivationsAreEqualAndCandidateAssumptionsAreExplicit() {
        BookConfiguration input = configuration(BookBinding.PAMPHLET_STITCH, 64, 16,
                "148", "210", "297", "210");
        BookDerivedDesign first = deriver.derive(input);
        assertEquals(first, deriver.derive(input));
        assertTrue(first.materials().basis().contains("OD-10 provisional"));
        assertThrows(UnsupportedOperationException.class, () -> first.marks().clear());
        assertThrows(UnsupportedOperationException.class, () -> first.instructions().clear());
    }

    @Test
    void everyApprovedPageCapacityAndBindingTupleHasConsistentMarksAndMaterialTotals() {
        for (BookBinding binding : BookBinding.values()) {
            for (int pages = 8; pages <= 64; pages += 4) {
                for (int capacity = 8; capacity <= 64; capacity += 4) {
                    BookDerivedDesign design = deriver.derive(configuration(binding, pages, capacity,
                            "100.25", "140.5", "240.5", "160.5"));
                    long sheetCount = design.imposition().signatures().stream()
                            .mapToLong(signature -> signature.sheets().size()).sum();
                    int expectedSignatures = (pages + capacity - 1) / capacity;
                    assertEquals(pages, design.summary().printedPageCount());
                    assertEquals(expectedSignatures * capacity - pages, design.summary().blankPageCount());
                    assertEquals(expectedSignatures, design.summary().signatureCount());
                    assertEquals(sheetCount, design.summary().physicalSheetCount());
                    assertEquals(sheetCount * 2, design.summary().physicalLeafCount());
                    assertEquals(expectedSignatures, design.summary().signatures().size());
                    int marksPerSide = binding == BookBinding.SADDLE_STITCH ? 2 : 3;
                    assertEquals(sheetCount * 2 * marksPerSide, design.marks().size());
                    assertEquals(sheetCount, design.materials().bodySheets());
                    BigDecimal expectedBodyMass = BigDecimal.valueOf(sheetCount)
                            .multiply(bd("240.5")).multiply(bd("160.5"))
                            .multiply(bd("80")).divide(bd("1000000"));
                    assertEquals(0, expectedBodyMass.compareTo(design.materials().bodyPaperMassGrams()));
                    assertDecimal(Integer.toString(pages / 2),
                            design.materials().spineWidthMm().divide(new BigDecimal("0.10")));
                    BigDecimal expectedCoverMass = design.materials().coverWidthMm().multiply(bd("140.5"))
                            .multiply(bd("80")).divide(bd("1000000"));
                    assertEquals(0, expectedCoverMass.compareTo(design.materials().coverMassGrams()));
                    assertEquals(design.marks().size(), design.marks().stream().map(BookMark::id).distinct().count());
                    for (BookMark mark : design.marks()) {
                        assertTrue(mark.xMm().signum() >= 0);
                        assertTrue(mark.xMm().compareTo(bd("240.5")) <= 0);
                        assertTrue(mark.yBaseMm().signum() >= 0);
                        BigDecimal offset = mark.trimHeightMm().multiply(BigDecimal.valueOf(mark.yOffsetNumerator()));
                        BigDecimal fullDenominator = mark.trimHeightMm().multiply(BigDecimal.valueOf(mark.yOffsetDenominator()));
                        assertTrue(offset.compareTo(fullDenominator) < 0);
                        assertTrue(mark.yBaseMm().add(mark.trimHeightMm()).compareTo(bd("160.5")) <= 0);
                    }
                    if (binding == BookBinding.SADDLE_STITCH) {
                        assertEquals(2 * design.imposition().signatures().size(), design.materials().stapleCount());
                        assertDecimal("0", design.materials().threadLengthMm());
                    } else {
                        assertEquals(0, design.materials().stapleCount());
                        BigDecimal perSignature = new BigDecimal("2").multiply(bd("140.5"))
                                .add(new BigDecimal("2").multiply(bd("100.25")))
                                .add(new BigDecimal("2").multiply(design.materials().spineWidthMm()));
                        assertEquals(0, perSignature.multiply(BigDecimal.valueOf(design.imposition().signatures().size()))
                                .compareTo(design.materials().threadLengthMm()));
                    }
                    assertTrue(design.marks().stream().allMatch(mark -> mark.kind() ==
                            (binding == BookBinding.SADDLE_STITCH ? BookMark.MarkKind.STAPLE : BookMark.MarkKind.SEWING_HOLE)));
                }
            }
        }
    }

    @Test
    void everyApprovedTupleUsesCenteredNonOverlappingExactDecimalSheetPlacement() {
        BigDecimal sheetWidth = bd("241.7");
        BigDecimal sheetHeight = bd("161.1");
        BigDecimal trimWidth = bd("100.25");
        BigDecimal trimHeight = bd("140.5");
        BigDecimal expectedLeft = sheetWidth.subtract(trimWidth.multiply(bd("2"))).divide(bd("2"));
        BigDecimal expectedRight = expectedLeft.add(trimWidth);
        BigDecimal expectedTop = sheetHeight.subtract(trimHeight).divide(bd("2"));

        for (BookBinding binding : BookBinding.values()) {
            for (int pages = 8; pages <= 64; pages += 4) {
                for (int capacity = 8; capacity <= 64; capacity += 4) {
                    BookImposition result = planner.derive(configuration(binding, pages, capacity,
                            trimWidth.toPlainString(), trimHeight.toPlainString(),
                            sheetWidth.toPlainString(), sheetHeight.toPlainString()));
                    List<String> slotIds = new ArrayList<>();
                    for (BookImposition.Signature signature : result.signatures()) {
                        for (BookImposition.Sheet sheet : signature.sheets()) {
                            assertEquals(0, sheet.widthMm().compareTo(sheetWidth));
                            assertEquals(0, sheet.heightMm().compareTo(sheetHeight));
                            for (BookImposition.Side side : sheet.sides()) {
                                BookImposition.PageSlot left = side.slots().getFirst();
                                BookImposition.PageSlot right = side.slots().get(1);
                                slotIds.add(left.slotId());
                                slotIds.add(right.slotId());
                                assertEquals(0, left.xMm().compareTo(expectedLeft));
                                assertEquals(0, right.xMm().compareTo(expectedRight));
                                assertEquals(0, left.yMm().compareTo(expectedTop));
                                assertEquals(0, right.yMm().compareTo(expectedTop));
                                assertEquals(0, left.widthMm().compareTo(trimWidth));
                                assertEquals(0, right.widthMm().compareTo(trimWidth));
                                assertEquals(0, left.heightMm().compareTo(trimHeight));
                                assertEquals(0, right.heightMm().compareTo(trimHeight));
                                assertTrue(left.xMm().signum() >= 0 && right.xMm().signum() >= 0);
                                assertTrue(left.xMm().add(left.widthMm()).compareTo(sheetWidth) <= 0);
                                assertTrue(right.xMm().add(right.widthMm()).compareTo(sheetWidth) <= 0);
                                assertTrue(left.yMm().add(left.heightMm()).compareTo(sheetHeight) <= 0);
                                assertTrue(right.yMm().add(right.heightMm()).compareTo(sheetHeight) <= 0);
                                assertTrue(left.xMm().add(left.widthMm()).compareTo(right.xMm()) <= 0);
                                assertEquals(0, left.rotationDegrees().compareTo(BigDecimal.ZERO));
                                assertEquals(0, right.rotationDegrees().compareTo(BigDecimal.ZERO));
                            }
                        }
                    }
                    assertEquals(slotIds.size(), slotIds.stream().distinct().count());
                }
            }
        }
    }

    @Test
    void summarySeparatesPrintedPagesFromBlankPaddedPhysicalLeavesAndSheets() {
        BookDerivedDesign design = deriver.derive(configuration(BookBinding.SADDLE_STITCH, 12, 8,
                "100", "140", "230", "150"));

        assertEquals(12, design.summary().printedPageCount());
        assertEquals(4, design.summary().blankPageCount());
        assertEquals(4, design.summary().physicalSheetCount());
        assertEquals(8, design.summary().physicalLeafCount());
        assertEquals(2, design.summary().signatureCount());
        assertEquals(List.of(8, 4), design.summary().signatures().stream()
                .map(BookSummary.SignatureSummary::printedPageCount).toList());
        assertEquals(List.of(0, 4), design.summary().signatures().stream()
                .map(BookSummary.SignatureSummary::blankPageCount).toList());
        assertEquals(List.of(2, 2), design.summary().signatures().stream()
                .map(BookSummary.SignatureSummary::physicalSheetCount).toList());
        assertEquals(List.of(4, 4), design.summary().signatures().stream()
                .map(BookSummary.SignatureSummary::physicalLeafCount).toList());
    }

    @Test
    void summaryRejectsInconsistentAggregateAndSignatureTotals() {
        assertThrows(IllegalArgumentException.class, () -> new BookSummary(12, 3, 4,
                8, 2, List.of(new BookSummary.SignatureSummary(1, 8, 0, 2, 4),
                        new BookSummary.SignatureSummary(2, 4, 4, 2, 4))));
        assertThrows(IllegalArgumentException.class, () -> new BookSummary.SignatureSummary(1, 7, 0, 2, 4));
    }

    @Test
    void instructionsRequireOrderedIndicesAndTargetsFromTheDerivedDesign() {
        BookDerivedDesign design = deriver.derive(configuration(BookBinding.SADDLE_STITCH, 8, 8,
                "100", "140", "230", "150"));
        BookInstruction step = design.instructions().getFirst();
        assertThrows(IllegalArgumentException.class, () -> new BookInstruction(0, "Print", List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new BookInstruction(1, "Print", List.of("same", "same")));
        assertThrows(IllegalArgumentException.class, () -> new BookDerivedDesign(design.imposition(),
                design.summary(), design.marks(), design.materials(),
                List.of(new BookInstruction(1, step.text(), List.of("not-a-derived-entity"))),
                design.validationFindings()));
    }

    private void assertFieldError(BookConfiguration configuration, String code, String field) {
        BookValidationException failure = assertThrows(BookValidationException.class,
                () -> planner.derive(configuration));
        assertEquals(code, failure.code());
        assertEquals(field, failure.field());
    }

    private static void assertDecimal(String expected, BigDecimal actual) {
        assertEquals(0, bd(expected).compareTo(actual));
    }

    private static List<Integer> pageNumbers(BookImposition.Side side) {
        return side.slots().stream().map(BookImposition.PageSlot::pageNumber).toList();
    }

    private static List<Integer> pageNumbersAllowingBlanks(BookImposition.Side side) {
        List<Integer> pages = new ArrayList<>();
        side.slots().forEach(slot -> pages.add(slot.pageNumber()));
        return pages;
    }

    private static BookConfiguration configuration(BookBinding binding, int pages, int capacity,
                                                   String trimWidth, String trimHeight,
                                                   String sheetWidth, String sheetHeight) {
        return BookConfiguration.parse(binding, pages, capacity, trimWidth, trimHeight, sheetWidth, sheetHeight);
    }

    private static BigDecimal bd(String value) { return new BigDecimal(value); }
}
