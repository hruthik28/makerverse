package com.makerverse.brick;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BrickWorkbenchCatalogueTest {
    @Test
    void expandedReleaseKeepsClassicImmutableAndSupportsLargerParts() {
        var classic = BrickCatalogueRelease.t10Candidate();
        var expanded = BrickCatalogueRelease.workbenchV2();
        assertEquals("a92be8d6d1f3d958249cd5aaeb1083d14e11e201e5478b2a5180af7b8f069b11",
                java.util.HexFormat.of().formatHex(classic.contentSha256()));
        assertEquals(2, expanded.version());
        assertEquals(13, expanded.parts().size());
        assertEquals(6, expanded.parts().get("block6x2x1").sizeX());
        assertEquals(2, expanded.parts().get("block2x2x2").sizeZ());
        var design = new BrickDesign("test", List.of(
                new BrickPlacement("a", "block2x2x1", "red", 0, 0, 0, 0),
                new BrickPlacement("b", "block1x1x2", "blue", 0, 0, 1, 90)), Map.of());
        var result = new BrickDesignAnalyzer().assess(design, expanded);
        assertEquals(BrickValidationStatus.READY, result.status());
        assertTrue(result.connected());
        assertTrue(new BrickPartsCsvExporter().export(design, expanded).contains("block2x2x1"));
    }
}
