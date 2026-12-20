package com.makerverse.brick;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Generates numbered digital placement steps from validated T10 stages. */
public final class BrickInstructionGenerator {
    private final BrickDesignAnalyzer analyzer;

    public BrickInstructionGenerator() {
        this(new BrickDesignAnalyzer());
    }

    BrickInstructionGenerator(BrickDesignAnalyzer analyzer) {
        this.analyzer = analyzer;
    }

    public BrickInstructionSequence generate(BrickDesign design, BrickCatalogueRelease catalogue) {
        BrickAssessment assessment = analyzer.assess(design, catalogue);
        return generate(design, catalogue, assessment);
    }

    BrickInstructionSequence generate(BrickDesign design, BrickCatalogueRelease catalogue, BrickAssessment assessment) {
        if (assessment.status() != BrickValidationStatus.READY) {
            throw new BrickInputException("BLOCKED_DESIGN", "/placements");
        }

        Map<String, BrickPlacement> byId = new TreeMap<>();
        design.placements().forEach(placement -> byId.put(placement.placementId(), placement));
        List<BrickInstructionStep> steps = new ArrayList<>();
        for (BrickStage stage : assessment.stages()) {
            checkInterrupted();
            for (String placementId : stage.placementIds().stream().sorted().toList()) {
                checkInterrupted();
                BrickPlacement placement = byId.get(placementId);
                steps.add(new BrickInstructionStep(steps.size() + 1, stage.number(), placementId,
                        placement.partCode(), placement.color(), placement.x(), placement.y(), placement.z(),
                        placement.rotationDegrees()));
            }
        }
        return new BrickInstructionSequence(catalogue.releaseId(), steps);
    }

    private static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) throw new BrickExportInterruptedException();
    }
}
