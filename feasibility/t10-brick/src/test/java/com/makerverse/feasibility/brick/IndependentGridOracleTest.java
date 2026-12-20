package com.makerverse.feasibility.brick;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Independent axis-aligned box, adjacency and inventory checks for synthetic fixtures. */
class IndependentGridOracleTest {
    private final BrickAnalyzer candidate = new BrickAnalyzer();

    @Test void touchingRotatedPartsAreConnectedAndInventoryIsAggregated() {
        BrickPart plate = part("plate", 2, 1, 1);
        BrickPart unit = part("unit", 1, 1, 1);
        PartColor plateRed = new PartColor("plate", "red"), unitRed = new PartColor("unit", "red");
        BrickInput in = new BrickInput("oracle-rotation", List.of(plate, unit), List.of(
                new BrickPlacement("a", "plate", "red", 0, 0, 0, 90, 1),
                new BrickPlacement("b", "unit", "red", 1, 0, 0, 0, 2)),
                Map.of(plateRed, InventoryValue.known(1), unitRed, InventoryValue.known(1)));
        BrickResult result = candidate.analyze(in);
        Box a = box(in.placements().get(0), plate), b = box(in.placements().get(1), unit);
        assertEquals(new Box(0,0,0,1,2,1), a);
        assertFalse(overlap(a,b));
        assertTrue(faceTouch(a,b));
        assertTrue(result.connected());
        assertFalse(result.hasCollision());
        assertEquals(1, result.bom().get(plateRed));
        assertEquals(1, result.bom().get(unitRed));
        assertEquals(InventoryState.SUFFICIENT, result.inventory().get(plateRed).state());
    }

    @Test void overlapAndDisconnectedCasesAgreeWithIntervalOracle() {
        BrickPart unit = part("unit", 1, 1, 1);
        BrickInput overlapInput = new BrickInput("oracle-overlap", List.of(unit), List.of(
                new BrickPlacement("a", "unit", "red", 0, 0, 0, 0, 1),
                new BrickPlacement("b", "unit", "red", 0, 0, 0, 0, 2)), Map.of());
        BrickResult overlapping = candidate.analyze(overlapInput);
        assertTrue(overlap(box(overlapInput.placements().get(0), unit), box(overlapInput.placements().get(1), unit)));
        assertTrue(overlapping.hasCollision());
        assertFalse(overlapping.valid());

        BrickInput gapInput = new BrickInput("oracle-gap", List.of(unit), List.of(
                new BrickPlacement("a", "unit", "red", 0, 0, 0, 0, 1),
                new BrickPlacement("b", "unit", "red", 4, 0, 0, 0, 2)), Map.of());
        BrickResult gapped = candidate.analyze(gapInput);
        assertFalse(faceTouch(box(gapInput.placements().get(0), unit), box(gapInput.placements().get(1), unit)));
        assertFalse(gapped.connected());
        assertFalse(gapped.valid());
    }

    @Test void unknownInventoryIsNotCoercedToZero() {
        BrickPart unit = part("unit", 1, 1, 1);
        PartColor key = new PartColor("unit", "blue");
        BrickInput in = new BrickInput("oracle-unknown", List.of(unit), List.of(
                new BrickPlacement("a", "unit", "blue", 0, 0, 0, 0, 1)), Map.of());
        BrickResult result = candidate.analyze(in);
        assertNull(result.inventory().get(key).available());
        assertEquals(InventoryState.UNKNOWN, result.inventory().get(key).state());
    }

    @Test void seededRotationAndTranslationSweepPreservesIndependentBoxRelations() {
        Random random = new Random(0x425249434bL);
        BrickPart plate = part("plate", 2, 1, 1);
        BrickPart unit = part("unit", 1, 1, 1);
        PartColor plateRed = new PartColor("plate", "red");
        PartColor unitRed = new PartColor("unit", "red");
        for (int sample = 0; sample < 200; sample++) {
            int rotation = random.nextInt(4) * 90;
            int x = random.nextInt(500), y = random.nextInt(500), z = random.nextInt(50);
            int rotatedWidth = rotation == 90 || rotation == 270 ? 1 : 2;
            List<BrickPlacement> placements = List.of(
                    new BrickPlacement("base", "plate", "red", x, y, z, rotation, 1),
                    new BrickPlacement("neighbor", "unit", "red", x + rotatedWidth, y, z, 0, 2));
            BrickInput input = new BrickInput("rotation-translation-" + sample, List.of(plate, unit), placements,
                    Map.of(plateRed, InventoryValue.known(1), unitRed, InventoryValue.known(1)));
            BrickResult result = candidate.analyze(input);
            Box expectedPlate = box(placements.get(0), plate);
            Box expectedUnit = box(placements.get(1), unit);
            assertFalse(overlap(expectedPlate, expectedUnit), input.id());
            assertTrue(faceTouch(expectedPlate, expectedUnit), input.id());
            assertTrue(result.connected(), input.id());
            assertFalse(result.hasCollision(), input.id());
            assertEquals(1, result.bom().get(plateRed), input.id());
            assertEquals(1, result.bom().get(unitRed), input.id());

            int dx = 37, dy = 61, dz = 3;
            List<BrickPlacement> translated = placements.stream().map(p -> new BrickPlacement(p.id(), p.partId(),
                    p.color(), p.x() + dx, p.y() + dy, p.z() + dz, p.rotation(), p.stage())).toList();
            BrickResult moved = candidate.analyze(new BrickInput("translated-" + sample, List.of(plate, unit), translated,
                    Map.of(plateRed, InventoryValue.known(1), unitRed, InventoryValue.known(1))));
            assertEquals(result.connected(), moved.connected(), input.id());
            assertEquals(result.hasCollision(), moved.hasCollision(), input.id());
            assertEquals(result.bom(), moved.bom(), input.id());
        }
    }

    @Test void rejectsNegativeCoordinatesAndNonPositiveStageAtInputBoundary() {
        assertThrows(IllegalArgumentException.class, () -> new BrickPlacement("negative", "unit", "red", -1, 0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new BrickPlacement("stage", "unit", "red", 0, 0, 0, 0, 0));
    }

    @Test void rejectsBoundsThatOverflowThePrototypeCoordinateRange() {
        BrickPart unit = part("unit", 1, 1, 1);
        BrickInput input = new BrickInput("overflow", List.of(unit), List.of(
                new BrickPlacement("edge", "unit", "red", Integer.MAX_VALUE, 0, 0, 0, 1)), Map.of());
        assertThrows(IllegalArgumentException.class, () -> candidate.analyze(input));
    }

    @Test void handlesFiveHundredPlacementConnectedWorkloadWithoutChangingResults() {
        BrickPart unit = part("unit", 1, 1, 1);
        List<BrickPlacement> placements = java.util.stream.IntStream.range(0, 500)
                .mapToObj(i -> new BrickPlacement("p" + i, "unit", "red", i, 0, 0, 0, i / 50 + 1)).toList();
        BrickInput input = new BrickInput("bounded-load", List.of(unit), placements,
                Map.of(new PartColor("unit", "red"), InventoryValue.known(500)));
        BrickResult result = candidate.analyze(input);
        assertTrue(result.valid());
        assertEquals(500, result.bom().get(new PartColor("unit", "red")));
        assertEquals(10, result.stages().size());
    }

    private static BrickPart part(String id, int x, int y, int z) {
        return new BrickPart(id, x, y, z, Set.of("red", "blue"), Set.of(0,90,180,270), "generic");
    }
    private static Box box(BrickPlacement p, BrickPart part) {
        int[][] corners = {{0,0},{part.sizeX(),0},{part.sizeX(),part.sizeY()},{0,part.sizeY()}};
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (int[] point : corners) {
            int x = point[0], y = point[1];
            for (int turn = 0; turn < p.rotation() / 90; turn++) { int oldX = x; x = -y; y = oldX; }
            minX = Math.min(minX, x); minY = Math.min(minY, y); maxX = Math.max(maxX, x); maxY = Math.max(maxY, y);
        }
        return new Box(p.x(),p.y(),p.z(),p.x()+maxX-minX,p.y()+maxY-minY,p.z()+part.sizeZ());
    }
    private static boolean overlap(Box a, Box b) {
        return Math.max(a.minX,b.minX) < Math.min(a.maxX,b.maxX)
                && Math.max(a.minY,b.minY) < Math.min(a.maxY,b.maxY)
                && Math.max(a.minZ,b.minZ) < Math.min(a.maxZ,b.maxZ);
    }
    private static boolean faceTouch(Box a, Box b) {
        boolean x = (a.maxX == b.minX || b.maxX == a.minX) && positiveOverlap(a.minY,a.maxY,b.minY,b.maxY) && positiveOverlap(a.minZ,a.maxZ,b.minZ,b.maxZ);
        boolean y = (a.maxY == b.minY || b.maxY == a.minY) && positiveOverlap(a.minX,a.maxX,b.minX,b.maxX) && positiveOverlap(a.minZ,a.maxZ,b.minZ,b.maxZ);
        boolean z = (a.maxZ == b.minZ || b.maxZ == a.minZ) && positiveOverlap(a.minX,a.maxX,b.minX,b.maxX) && positiveOverlap(a.minY,a.maxY,b.minY,b.maxY);
        return x || y || z;
    }
    private static boolean positiveOverlap(int a0,int a1,int b0,int b1) { return Math.max(a0,b0) < Math.min(a1,b1); }
    private record Box(int minX,int minY,int minZ,int maxX,int maxY,int maxZ) { }
}
