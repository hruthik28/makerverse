package com.makerverse.paper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Deterministic digital mapping from the approved net fold tree to panel-linked steps. */
public final class PaperAssemblyInstructions {
    private PaperAssemblyInstructions() { }

    public record Instruction(int index, String text, List<String> targetIds) {
        public Instruction {
            if (index < 1 || text == null || text.isBlank() || targetIds == null || targetIds.isEmpty()) {
                throw new IllegalArgumentException("Assembly instruction fields are invalid");
            }
            targetIds = List.copyOf(targetIds);
        }
    }

    public static List<Instruction> generate(PaperNetGenerator.Net net) {
        Objects.requireNonNull(net, "net");
        Set<String> faceIds = new HashSet<>();
        for (PaperNetGenerator.Face face : net.faces()) {
            if (!faceIds.add(face.id())) throw new IllegalArgumentException("Net face IDs must be unique");
        }

        List<Instruction> instructions = new ArrayList<>(net.folds().size());
        for (int i = 0; i < net.folds().size(); i++) {
            PaperNetGenerator.Fold fold = net.folds().get(i);
            if (!faceIds.contains(fold.faceA()) || !faceIds.contains(fold.faceB())) {
                throw new IllegalArgumentException("Fold instruction references an unknown net face");
            }
            instructions.add(new Instruction(i + 1,
                    "Join face " + fold.faceA() + " edge " + fold.edgeA() + " to face "
                            + fold.faceB() + " edge " + fold.edgeB() + ".",
                    List.of(fold.faceA(), fold.faceB())));
        }
        return List.copyOf(instructions);
    }
}
