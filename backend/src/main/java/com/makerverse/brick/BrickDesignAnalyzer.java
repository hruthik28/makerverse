package com.makerverse.brick;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Deterministic integer-grid analysis for the owner-approved synthetic T10 candidate only. */
public final class BrickDesignAnalyzer {
    public BrickAssessment assess(BrickDesign design, BrickCatalogueRelease catalogue) {
        Map<String, BrickPart> parts = catalogue.parts();
        Map<String, BrickBounds> bounds = new TreeMap<>();
        Map<BrickInventoryKey, Integer> bom = new TreeMap<>();
        Map<String, BrickPlacement> placementsById = new TreeMap<>();

        for (int i = 0; i < design.placements().size(); i++) {
            checkInterrupted();
            BrickPlacement placement = design.placements().get(i);
            String pointer = "/placements/" + i;
            if (placementsById.putIfAbsent(placement.placementId(), placement) != null)
                throw new BrickInputException("DUPLICATE_PLACEMENT_ID", pointer + "/placementId");
            BrickPart part = parts.get(placement.partCode());
            if (part == null) throw new BrickInputException("UNKNOWN_PART", pointer + "/partCode");
            if (!part.colors().contains(placement.color())) throw new BrickInputException("UNSUPPORTED_COLOR", pointer + "/color");
            if (!part.rotations().contains(placement.rotationDegrees())) throw new BrickInputException("UNSUPPORTED_ROTATION", pointer + "/rotation");
            long width = placement.rotationDegrees() == 90 || placement.rotationDegrees() == 270 ? part.sizeY() : part.sizeX();
            long depth = placement.rotationDegrees() == 90 || placement.rotationDegrees() == 270 ? part.sizeX() : part.sizeY();
            try {
                bounds.put(placement.placementId(), new BrickBounds(placement.x(), placement.y(), placement.z(),
                        Math.addExact((long) placement.x(), width), Math.addExact((long) placement.y(), depth),
                        Math.addExact((long) placement.z(), part.sizeZ())));
            } catch (ArithmeticException overflow) {
                throw new BrickInputException("BOUNDS_OVERFLOW", pointer);
            }
            bom.merge(new BrickInventoryKey(part.partCode(), placement.color()), 1, Math::addExact);
        }

        design.inventory().keySet().forEach(key -> {
            BrickPart part = parts.get(key.partCode());
            String pointer = "/inventory/" + key.partCode() + "/" + key.color();
            if (part == null) throw new BrickInputException("UNKNOWN_INVENTORY_PART", pointer);
            if (!part.colors().contains(key.color())) throw new BrickInputException("UNSUPPORTED_INVENTORY_COLOR", pointer);
        });

        List<BrickFinding> findings = new ArrayList<>();
        List<String> ids = new ArrayList<>(placementsById.keySet());
        for (int i = 0; i < ids.size(); i++) {
            checkInterrupted();
            for (int j = i + 1; j < ids.size(); j++) {
                if ((j & 255) == 0) checkInterrupted();
                String left = ids.get(i), right = ids.get(j);
                if (overlaps(bounds.get(left), bounds.get(right))) findings.add(new BrickFinding("COLLISION", List.of(left, right)));
            }
        }

        boolean connected = isConnected(ids, placementsById, bounds, parts);
        if (!connected && !ids.isEmpty()) findings.add(new BrickFinding("DISCONNECTED", ids));
        findings.sort(Comparator.comparing(BrickFinding::code).thenComparing(f -> String.join("\u0000", f.targetIds())));

        Map<BrickInventoryKey, BrickInventoryRequirement> inventory = new TreeMap<>();
        bom.forEach((key, required) -> {
            BrickInventoryValue value = design.inventory().getOrDefault(key, BrickInventoryValue.unknown());
            BrickInventoryState state = !value.known() ? BrickInventoryState.UNKNOWN
                    : value.availableQuantity() >= required ? BrickInventoryState.SUFFICIENT : BrickInventoryState.SHORTAGE;
            inventory.put(key, new BrickInventoryRequirement(required, value.availableQuantity(), state));
        });

        Map<Integer, List<String>> placementsByZ = new TreeMap<>();
        design.placements().forEach(placement -> placementsByZ.computeIfAbsent(placement.z(), ignored -> new ArrayList<>())
                .add(placement.placementId()));
        List<BrickStage> stages = new ArrayList<>();
        int stageNumber = 1;
        for (List<String> idsAtHeight : placementsByZ.values()) {
            stages.add(new BrickStage(stageNumber++, idsAtHeight.stream().sorted().toList()));
        }
        boolean blocked = findings.stream().anyMatch(f -> f.code().equals("COLLISION") || f.code().equals("DISCONNECTED"));
        return new BrickAssessment(blocked ? BrickValidationStatus.BLOCKED : BrickValidationStatus.READY,
                connected, bounds, bom, inventory, stages, findings);
    }

    private static boolean isConnected(List<String> ids, Map<String, BrickPlacement> placements,
                                       Map<String, BrickBounds> bounds, Map<String, BrickPart> parts) {
        if (ids.isEmpty()) return true;
        TreeSet<String> visited = new TreeSet<>();
        Deque<String> pending = new ArrayDeque<>();
        pending.add(ids.get(0));
        while (!pending.isEmpty()) {
            checkInterrupted();
            String currentId = pending.removeFirst();
            if (!visited.add(currentId)) continue;
            BrickPlacement current = placements.get(currentId);
            String connection = parts.get(current.partCode()).connectionClass();
            for (String otherId : ids) {
                if ((visited.size() & 255) == 0) checkInterrupted();
                if (visited.contains(otherId)) continue;
                BrickPlacement other = placements.get(otherId);
                if (connection.equals(parts.get(other.partCode()).connectionClass())
                        && faceTouches(bounds.get(currentId), bounds.get(otherId))) pending.addLast(otherId);
            }
        }
        return visited.size() == ids.size();
    }

    private static boolean overlaps(BrickBounds a, BrickBounds b) {
        return positiveIntersection(a.minX(), a.maxX(), b.minX(), b.maxX())
                && positiveIntersection(a.minY(), a.maxY(), b.minY(), b.maxY())
                && positiveIntersection(a.minZ(), a.maxZ(), b.minZ(), b.maxZ());
    }

    private static boolean faceTouches(BrickBounds a, BrickBounds b) {
        boolean x = (a.maxX() == b.minX() || b.maxX() == a.minX())
                && positiveIntersection(a.minY(), a.maxY(), b.minY(), b.maxY())
                && positiveIntersection(a.minZ(), a.maxZ(), b.minZ(), b.maxZ());
        boolean y = (a.maxY() == b.minY() || b.maxY() == a.minY())
                && positiveIntersection(a.minX(), a.maxX(), b.minX(), b.maxX())
                && positiveIntersection(a.minZ(), a.maxZ(), b.minZ(), b.maxZ());
        boolean z = (a.maxZ() == b.minZ() || b.maxZ() == a.minZ())
                && positiveIntersection(a.minX(), a.maxX(), b.minX(), b.maxX())
                && positiveIntersection(a.minY(), a.maxY(), b.minY(), b.maxY());
        return x || y || z;
    }

    private static boolean positiveIntersection(long a0, long a1, long b0, long b1) {
        return Math.max(a0, b0) < Math.min(a1, b1);
    }

    private static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) throw new BrickExportInterruptedException();
    }
}
