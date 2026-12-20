package com.makerverse.platform.brick;

import com.makerverse.brick.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class BrickCalculationProjectionTest {
    private final BrickCatalogueRelease catalogue = BrickCatalogueRelease.t10Candidate();
    private final BrickDesignAnalyzer analyzer = new BrickDesignAnalyzer();

    @Test
    void missingQuantityDistinguishesUnknownZeroAndSurplus() {
        var key = new BrickInventoryKey("unit", "red");
        var unknown = BrickCalculationController.InventoryLine.from(key,
                new BrickInventoryRequirement(3, null, BrickInventoryState.UNKNOWN));
        var zero = BrickCalculationController.InventoryLine.from(key,
                new BrickInventoryRequirement(3, 0, BrickInventoryState.SHORTAGE));
        var surplus = BrickCalculationController.InventoryLine.from(key,
                new BrickInventoryRequirement(3, 5, BrickInventoryState.SUFFICIENT));
        assertNull(unknown.availableQuantity());
        assertNull(unknown.missingQuantity());
        assertEquals(3, zero.missingQuantity());
        assertEquals(0, surplus.missingQuantity());
    }

    @Test
    void blockedDesignReturnsFindingsWithoutInstructions() {
        var design = new BrickDesign("test", List.of(
                new BrickPlacement("a", "unit", "red", 0, 0, 0, 0),
                new BrickPlacement("b", "unit", "red", 0, 0, 0, 0)), Map.of());
        var result = BrickCalculationController.response(design, catalogue, analyzer.assess(design, catalogue));
        assertEquals(BrickValidationStatus.BLOCKED, result.status());
        assertTrue(result.findings().stream().anyMatch(f -> f.code().equals("COLLISION")));
        assertTrue(result.instructions().steps().isEmpty());
        assertEquals(2, result.inventory().get(0).requiredQuantity());
        var derived = new BrickDesignDeriver().derive(design, catalogue);
        assertEquals(BrickValidationStatus.BLOCKED, derived.assessment().status());
        assertTrue(derived.instructions().steps().isEmpty());
        assertTrue(derived.partsCsv().isEmpty());
        assertEquals(0, derived.stagedPdf().length);
    }
}
