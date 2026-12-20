package com.makerverse.brick;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Digital-only checks for the owner-approved synthetic T10 catalogue and OD-23/OD-24 outputs. */
class BrickDesignAnalyzerTest {
    private final BrickCatalogueRelease catalogue = BrickCatalogueRelease.t10Candidate();
    private final BrickDesignAnalyzer analyzer = new BrickDesignAnalyzer();
    private final BrickInstructionGenerator instructions = new BrickInstructionGenerator();
    private final BrickPartsCsvExporter csvExporter = new BrickPartsCsvExporter();

    @Test
    void touchingPartsWithDifferentConnectionClassesRemainDisconnected() {
        var a = new BrickPart("a", 1, 1, 1, Set.of("red"), Set.of(0), "classA");
        var b = new BrickPart("b", 1, 1, 1, Set.of("red"), Set.of(0), "classB");
        var testCatalogue = new BrickCatalogueRelease("test-only", Map.of("a", a, "b", b));
        var design = new BrickDesign("test", List.of(
                new BrickPlacement("a", "a", "red", 0, 0, 0, 0),
                new BrickPlacement("b", "b", "red", 0, 0, 1, 0)), Map.of());
        var result = analyzer.assess(design, testCatalogue);
        assertFalse(result.connected());
        assertEquals(BrickValidationStatus.BLOCKED, result.status());
        assertTrue(result.findings().stream().anyMatch(f -> f.code().equals("DISCONNECTED")));
        assertFalse(result.findings().stream().anyMatch(f -> f.code().equals("COLLISION")));
    }

    @Test
    void t10CatalogueReleaseHasStableIntegrityDigest() {
        assertEquals(1, catalogue.version());
        assertEquals("a92be8d6d1f3d958249cd5aaeb1083d14e11e201e5478b2a5180af7b8f069b11",
                java.util.HexFormat.of().formatHex(catalogue.contentSha256()));
    }

    @Test
    void approvedExamplesUseDerivedConsecutiveZStagesAndCompleteInstructions() {
        assertEquals("T10-GENERIC-CANDIDATE-1", catalogue.releaseId());
        assertEquals(Map.of("unit", part("unit", 1, 1, 1, Set.of("red", "blue"), Set.of(0, 90, 180, 270)),
                "plate2", part("plate2", 2, 1, 1, Set.of("red"), Set.of(0, 90))), catalogue.parts());

        for (BrickDesign example : List.of(house(), bridge(), tower())) {
            BrickAssessment result = analyzer.assess(example, catalogue);
            assertEquals(BrickValidationStatus.READY, result.status(), example.id());
            assertTrue(result.connected(), example.id());
            assertFalse(result.findings().stream().anyMatch(f -> f.code().equals("COLLISION")), example.id());
            assertEquals(example.placements().size(), result.stages().stream().mapToInt(s -> s.placementIds().size()).sum());
            assertEquals(List.of(1, 2, 3).subList(0, result.stages().size()),
                    result.stages().stream().map(BrickStage::number).toList());

            BrickInstructionSequence sequence = instructions.generate(example, catalogue);
            assertEquals(example.placements().size(), sequence.steps().size());
            for (BrickInstructionStep step : sequence.steps()) {
                BrickPlacement input = example.placements().stream()
                        .filter(p -> p.placementId().equals(step.placementId())).findFirst().orElseThrow();
                List<Integer> levels = example.placements().stream().map(BrickPlacement::z).distinct().sorted().toList();
                assertEquals(levels.indexOf(input.z()) + 1, step.stage());
                assertEquals(input.partCode(), step.partCode());
                assertEquals(input.color(), step.color());
                assertEquals(List.of(input.x(), input.y(), input.z(), input.rotationDegrees()),
                        List.of(step.x(), step.y(), step.z(), step.rotationDegrees()));
            }
        }
    }

    @Test
    void sameZPlacementsShareStageAndTieOrderIsIndependentOfInputOrder() {
        BrickDesign input = design("stages", List.of(
                placement("z", "unit", "red", 2, 0, -5, 0),
                placement("b", "unit", "red", 1, 0, -5, 0),
                placement("a", "unit", "red", 0, 0, -5, 0),
                placement("top", "unit", "red", 0, 0, -4, 0)));
        BrickAssessment result = analyzer.assess(input, catalogue);
        assertEquals(List.of(new BrickStage(1, List.of("a", "b", "z")), new BrickStage(2, List.of("top"))), result.stages());
        BrickInstructionSequence first = instructions.generate(input, catalogue);
        BrickDesign permuted = design("permuted", List.of(input.placements().get(2), input.placements().get(0),
                input.placements().get(3), input.placements().get(1)));
        BrickInstructionSequence second = instructions.generate(permuted, catalogue);
        assertEquals(first.steps(), second.steps());
        assertEquals(List.of(1, 1, 1, 2), first.steps().stream().map(BrickInstructionStep::stage).toList());
        assertEquals(List.of("a", "b", "z", "top"), first.steps().stream().map(BrickInstructionStep::placementId).toList());
    }

    @Test
    void rotationBoundsAndIntegerTranslationAreDeterministic() {
        BrickDesign design = design("rotation", List.of(
                placement("plate", "plate2", "red", 10, 20, 0, 90),
                placement("neighbor", "unit", "red", 10, 22, 0, 0)));
        BrickAssessment result = analyzer.assess(design, catalogue);
        assertEquals(new BrickBounds(10, 20, 0, 11, 22, 1), result.bounds().get("plate"));
        assertEquals(BrickValidationStatus.READY, result.status());
        assertTrue(result.connected());
        assertEquals(result, analyzer.assess(design, catalogue));

        BrickDesign translated = design("translation", design.placements().stream()
                .map(p -> new BrickPlacement(p.placementId(), p.partCode(), p.color(), p.x() - 500,
                        p.y() + 300, p.z() + 2, p.rotationDegrees())).toList());
        BrickAssessment moved = analyzer.assess(translated, catalogue);
        assertTrue(moved.connected());
        assertEquals(result.billOfMaterials(), moved.billOfMaterials());
        assertEquals(result.findings(), moved.findings());
    }

    @Test
    void collisionAndDisconnectedStructuresAreBlocked() {
        BrickAssessment overlap = analyzer.assess(design("overlap", List.of(
                placement("a", "unit", "red", 0, 0, 0, 0), placement("b", "unit", "red", 0, 0, 0, 0))), catalogue);
        assertEquals(BrickValidationStatus.BLOCKED, overlap.status());
        assertTrue(overlap.findings().stream().anyMatch(f -> f.code().equals("COLLISION")
                && f.targetIds().equals(List.of("a", "b"))));

        BrickAssessment gap = analyzer.assess(design("gap", List.of(
                placement("a", "unit", "red", 0, 0, 0, 0), placement("b", "unit", "red", 4, 0, 0, 0))), catalogue);
        assertEquals(BrickValidationStatus.BLOCKED, gap.status());
        assertFalse(gap.connected());
        assertTrue(gap.findings().stream().anyMatch(f -> f.code().equals("DISCONNECTED")));
    }

    @Test
    void bomDistinguishesUnknownZeroAndShortageAndStagesRemainStable() {
        BrickDesign value = new BrickDesign("inventory", List.of(
                placement("z", "unit", "blue", 0, 0, 0, 0), placement("a", "unit", "blue", 1, 0, 0, 0),
                placement("red", "unit", "red", 2, 0, 0, 0)),
                Map.of(new BrickInventoryKey("unit", "red"), BrickInventoryValue.known(0),
                        new BrickInventoryKey("unit", "blue"), BrickInventoryValue.known(2)));
        BrickAssessment result = analyzer.assess(value, catalogue);
        assertEquals(2, result.billOfMaterials().get(new BrickInventoryKey("unit", "blue")));
        assertEquals(BrickInventoryState.SUFFICIENT, result.inventory().get(new BrickInventoryKey("unit", "blue")).state());
        assertEquals(BrickInventoryState.SHORTAGE, result.inventory().get(new BrickInventoryKey("unit", "red")).state());
        assertEquals(0, result.inventory().get(new BrickInventoryKey("unit", "red")).availableQuantity());
        assertEquals(List.of("a", "red", "z"), result.stages().get(0).placementIds());

        BrickAssessment unknown = analyzer.assess(design("unknown-stock", List.of(
                placement("a", "unit", "blue", 0, 0, 0, 0))), catalogue);
        assertEquals(BrickInventoryState.UNKNOWN, unknown.inventory().get(new BrickInventoryKey("unit", "blue")).state());
        assertNull(unknown.inventory().get(new BrickInventoryKey("unit", "blue")).availableQuantity());
    }

    @Test
    void csvUsesApprovedDescriptionsFallbackAndInventorySemantics() {
        BrickCatalogueRelease described = new BrickCatalogueRelease("T10-GENERIC-CANDIDATE-1", Map.of(
                "unit", new BrickPart("unit", 1, 1, 1, Set.of("red"), Set.of(0), "stud", "A, \"quoted\"\r\npart"),
                "plate2", part("plate2", 2, 1, 1, Set.of("red"), Set.of(0))));
        BrickDesign input = new BrickDesign("csv", List.of(
                placement("a", "unit", "red", 0, 0, 0, 0), placement("b", "plate2", "red", 1, 0, 0, 0)),
                Map.of(new BrickInventoryKey("unit", "red"), BrickInventoryValue.known(0)));
        String actual = csvExporter.export(input, described);
        assertEquals("partId,description,color,requiredQuantity,availableQuantity,missingQuantity\r\n"
                + "plate2,Synthetic catalogue part plate2,red,1,,\r\n"
                + "unit,\"A, \"\"quoted\"\"\r\npart\",red,1,0,1\r\n", actual);
        assertEquals(actual, csvExporter.export(input, described));

        BrickDerivedDesign derived = new BrickDesignDeriver().derive(input, described);
        assertEquals(actual, derived.partsCsv());
        byte[] pdf = derived.stagedPdf();
        String text = new String(pdf, java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(text.startsWith("%PDF-1.4"));
        assertTrue(text.contains("Stage 1 - digital placement sequence only"));
        assertTrue(text.contains("Top-down XY grid schematic; not a physical assembly drawing"));
        assertTrue(text.contains(" re B"), "PDF stage pages should contain vector placement boxes");
        assertTrue(text.contains("Parts list - synthetic catalogue quantities"));
        assertTrue(text.contains("not physically validated"));
        int xref = Integer.parseInt(text.substring(text.lastIndexOf("startxref\n") + 10).trim().split("\\R")[0]);
        assertTrue(text.substring(xref).startsWith("xref\n"));
        assertArrayEquals(pdf, new BrickDesignDeriver().derive(input, described).stagedPdf());
    }

    @Test
    void emptyDraftIsAllowedButUnresolvableInventoryAndBlockedExportsFailClosed() {
        BrickAssessment empty = analyzer.assess(design("empty", List.of()), catalogue);
        assertEquals(BrickValidationStatus.READY, empty.status());
        assertTrue(empty.connected());
        assertTrue(empty.billOfMaterials().isEmpty());
        assertTrue(empty.stages().isEmpty());
        assertEquals("partId,description,color,requiredQuantity,availableQuantity,missingQuantity\r\n",
                csvExporter.export(design("empty", List.of()), catalogue));

        BrickDesign badInventory = new BrickDesign("bad-inventory", List.of(placement("a", "unit", "red", 0, 0, 0, 0)),
                Map.of(new BrickInventoryKey("ghost", "red"), BrickInventoryValue.known(1)));
        BrickInputException error = assertThrows(BrickInputException.class, () -> analyzer.assess(badInventory, catalogue));
        assertEquals("UNKNOWN_INVENTORY_PART", error.code());
        assertEquals("/inventory/ghost/red", error.pointer());

        BrickDesign blocked = design("blocked", List.of(placement("a", "unit", "red", 0, 0, 0, 0),
                placement("b", "unit", "red", 0, 0, 0, 0)));
        assertEquals("BLOCKED_DESIGN", assertThrows(BrickInputException.class,
                () -> csvExporter.export(blocked, catalogue)).code());
        assertEquals("BLOCKED_DESIGN", assertThrows(BrickInputException.class,
                () -> instructions.generate(blocked, catalogue)).code());
    }

    @Test
    void rejectsMalformedReferencesAndPreservesLongIntegerBounds() {
        assertInputError(design("part", List.of(placement("a", "ghost", "red", 0, 0, 0, 0))), "UNKNOWN_PART", "/placements/0/partCode");
        assertInputError(design("color", List.of(placement("a", "unit", "green", 0, 0, 0, 0))), "UNSUPPORTED_COLOR", "/placements/0/color");
        assertInputError(design("rotation", List.of(placement("a", "unit", "red", 0, 0, 0, 45))), "UNSUPPORTED_ROTATION", "/placements/0/rotation");
        assertInputError(design("duplicate", List.of(placement("a", "unit", "red", 0, 0, 0, 0),
                placement("a", "unit", "red", 1, 0, 0, 0))), "DUPLICATE_PLACEMENT_ID", "/placements/1/placementId");
        BrickAssessment edge = analyzer.assess(design("edge", List.of(
                placement("edge", "unit", "red", Integer.MAX_VALUE, 0, 0, 0))), catalogue);
        assertEquals((long) Integer.MAX_VALUE + 1L, edge.bounds().get("edge").maxX());
        BrickAssessment negativeGrid = analyzer.assess(design("negative-grid", List.of(
                placement("negative", "unit", "red", Integer.MIN_VALUE, -1, 0, 0))), catalogue);
        assertEquals((long) Integer.MIN_VALUE, negativeGrid.bounds().get("negative").minX());
    }

    private void assertInputError(BrickDesign design, String code, String pointer) {
        BrickInputException exception = assertThrows(BrickInputException.class, () -> analyzer.assess(design, catalogue));
        assertEquals(code, exception.code());
        assertEquals(pointer, exception.pointer());
    }

    private static BrickPart part(String code, int x, int y, int z, Set<String> colors, Set<Integer> rotations) {
        return new BrickPart(code, x, y, z, colors, rotations, "stud");
    }

    private static BrickDesign house() {
        List<BrickPlacement> placements = new ArrayList<>();
        for (int y = 0; y < 2; y++) for (int x = 0; x < 3; x++) placements.add(placement("f" + x + y, "unit", "red", x, y, 0, 0));
        for (int y = 0; y < 2; y++) for (int x = 0; x < 3; x++) placements.add(placement("w" + x + y, "unit", "red", x, y, 1, 0));
        for (int x = 0; x < 3; x++) placements.add(placement("r" + x, "unit", "red", x, 0, 2, 0));
        return design("house", placements);
    }

    private static BrickDesign bridge() {
        List<BrickPlacement> placements = new ArrayList<>();
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) placements.add(placement("pier" + x + y, "unit", "red", x, y, 0, 0));
            placements.add(placement("deck" + x, "unit", "red", x, 1, 1, 0));
        }
        return design("bridge", placements);
    }

    private static BrickDesign tower() {
        List<BrickPlacement> placements = new ArrayList<>();
        for (int z = 0; z < 2; z++) for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++)
            placements.add(placement("p" + x + y + z, "unit", "red", x, y, z, 0));
        return design("tower", placements);
    }

    private static BrickDesign design(String id, List<BrickPlacement> placements) {
        return new BrickDesign(id, placements, Map.of());
    }

    private static BrickPlacement placement(String id, String part, String color, int x, int y, int z, int rotation) {
        return new BrickPlacement(id, part, color, x, y, z, rotation);
    }
}
