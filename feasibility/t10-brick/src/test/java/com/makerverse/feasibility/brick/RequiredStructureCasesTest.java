package com.makerverse.feasibility.brick;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Synthetic, version-pinned-by-test examples for the digital T10 workflow only. */
class RequiredStructureCasesTest {
    private final BrickAnalyzer analyzer = new BrickAnalyzer();
    private final BrickPart unit = new BrickPart("unit", 1, 1, 1, Set.of("red", "blue"), Set.of(0, 90, 180, 270), "generic");
    private final List<BrickPart> catalogue = List.of(unit);

    @Test
    void houseBridgeAndTowerMatchIndependentBomAndStageReferences() {
        List<Example> examples = List.of(house(), bridge(), tower());
        for (Example example : examples) {
            BrickResult result = analyzer.analyze(new BrickInput(example.id(), catalogue, example.placements(),
                    Map.of(new PartColor("unit", "red"), InventoryValue.known(100))));
            assertTrue(result.valid(), example.id());
            assertTrue(result.connected(), example.id());
            assertFalse(result.hasCollision(), example.id());
            assertEquals(Map.of(new PartColor("unit", "red"), example.expectedUnitCount()), result.bom(), example.id());
            assertEquals(example.placements().size(), result.stages().stream().mapToInt(s -> s.placements().size()).sum(), example.id());
            assertEquals(example.placements().stream().map(BrickPlacement::id).sorted().toList(),
                    result.stages().stream().flatMap(s -> s.placements().stream()).map(BrickPlacement::id).sorted().toList(), example.id());
            assertTrue(result.stages().stream().allMatch(s -> !s.placements().isEmpty()), example.id());
            String pdf = new String(result.pdf(), java.nio.charset.StandardCharsets.US_ASCII);
            assertTrue(pdf.contains("/Count " + result.stages().size()), example.id());
            assertEquals(result.stages().size(), pdf.split("/Type /Page ", -1).length - 1, example.id());
            assertEquals(example.placements().size(), result.csv().lines().filter(line -> line.startsWith("placement,")).count(), example.id());
            assertTrue(result.csv().lines().anyMatch(line -> line.startsWith("bom,,unit,red,")
                    && line.endsWith("," + example.expectedUnitCount() + ",100,SUFFICIENT")), example.id());
            assertEquals(result.csv(), analyzer.analyze(new BrickInput(example.id(), catalogue, example.placements(),
                    Map.of(new PartColor("unit", "red"), InventoryValue.known(100)))).csv(), example.id());
        }
    }

    @Test
    void blockedCollisionStillReturnsIndependentRequirementsAndEveryPlacementStage() {
        var input = new BrickInput("blocked-house", catalogue, List.of(
                p("a", 0, 0, 0, 1), p("b", 0, 0, 0, 2), p("c", 1, 0, 0, 2)),
                Map.of(new PartColor("unit", "red"), InventoryValue.known(1)));
        var result = analyzer.analyze(input);
        assertFalse(result.valid());
        assertTrue(result.hasCollision());
        assertEquals(Map.of(new PartColor("unit", "red"), 3), result.bom());
        assertEquals(3, result.stages().stream().mapToInt(s -> s.placements().size()).sum());
        assertEquals(InventoryState.SHORTAGE, result.inventory().get(new PartColor("unit", "red")).state());
    }

    private static Example house() {
        // 3x2 foundation, two stacked wall courses, then a flat candidate roof.
        var placements = new java.util.ArrayList<BrickPlacement>();
        int id = 0;
        for (int y = 0; y < 2; y++) for (int x = 0; x < 3; x++) placements.add(p("foundation-" + id++, x, y, 0, 1));
        id = 0;
        for (int y = 0; y < 2; y++) for (int x = 0; x < 3; x++) placements.add(p("wall-" + id++, x, y, 1, 2));
        id = 0;
        for (int x = 0; x < 3; x++) placements.add(p("roof-" + id++, x, 0, 2, 3));
        return new Example("house", List.copyOf(placements), 15);
    }

    private static Example bridge() {
        var placements = new java.util.ArrayList<BrickPlacement>();
        for (int x = 0; x < 3; x++) {
            placements.add(p("pier-a-" + x, x, 0, 0, 1));
            placements.add(p("pier-center-" + x, x, 1, 0, 1));
            placements.add(p("pier-b-" + x, x, 2, 0, 1));
            placements.add(p("deck-" + x, x, 1, 1, 2));
        }
        return new Example("bridge", List.copyOf(placements), 12);
    }

    private static Example tower() {
        var placements = new java.util.ArrayList<BrickPlacement>();
        int id = 0;
        for (int z = 0; z < 2; z++) for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) {
            placements.add(p("tower-" + id++, x, y, z, z + 1));
        }
        return new Example("tower", List.copyOf(placements), 8);
    }

    private static BrickPlacement p(String id, int x, int y, int z, int stage) {
        return new BrickPlacement(id, "unit", "red", x, y, z, 0, stage);
    }

    private record Example(String id, List<BrickPlacement> placements, int expectedUnitCount) { }
}
