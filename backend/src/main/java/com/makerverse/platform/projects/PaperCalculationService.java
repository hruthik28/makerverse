package com.makerverse.platform.projects;

import com.makerverse.paper.PaperDesignDerivation;
import com.makerverse.paper.PaperSheetLayout;
import com.makerverse.paper.PaperSolidGenerator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Converts the same validated Paper wire configuration used by persistence into a print assessment. */
final class PaperCalculationService {
    private final PaperProjectPersistence persistence;
    private final ObjectMapper mapper;

    PaperCalculationService(PaperProjectPersistence persistence, ObjectMapper mapper) {
        this.persistence = persistence;
        this.mapper = mapper;
    }

    record Calculation(PaperDesignDerivation.Assessment assessment, PaperSheetLayout.Sheet sheet,
                       PaperDesignDerivation.MaterialEstimate estimate, int copies) { }

    Calculation calculate(JsonNode configuration, JsonNode snapshots) {
        var envelope = mapper.createObjectNode();
        envelope.put("requestId", UUID.randomUUID().toString());
        envelope.put("expectedVersion", 1);
        envelope.put("studioSchemaVersion", 1);
        envelope.put("derivationVersion", PaperProjectPersistence.DERIVATION_VERSION);
        envelope.set("configuration", configuration);
        envelope.putNull("template");
        persistence.validateSave(envelope);
        var p = configuration.path("dimensions").path("parameters");
        PaperSolidGenerator.Model model = switch (configuration.path("modelFamily").asText()) {
            case "CUBE" -> new PaperSolidGenerator.Cube(number(p, "edge"));
            case "CUBOID" -> new PaperSolidGenerator.Cuboid(number(p, "width"), number(p, "depth"), number(p, "height"));
            case "TRIANGULAR_PRISM" -> new PaperSolidGenerator.TriangularPrism(number(p, "a"), number(p, "b"),
                    number(p, "c"), number(p, "length"));
            case "SQUARE_PYRAMID" -> new PaperSolidGenerator.SquarePyramid(number(p, "baseEdge"), number(p, "height"));
            default -> throw new IllegalArgumentException("A supported Paper family is required");
        };
        JsonNode sheet = configuration.path("sheet");
        JsonNode dimensions = sheet;
        if ("PROFILE".equals(sheet.path("source").asText())) {
            dimensions = null;
            if (snapshots != null && snapshots.isArray()) for (JsonNode snapshot : snapshots) {
                if ("SHEET".equals(snapshot.path("kind").asText())
                        && sheet.path("profile").path("code").asText().equals(snapshot.path("code").asText())
                        && sheet.path("profile").path("version").asInt() == snapshot.path("version").asInt()) {
                    dimensions = snapshot.path("values");
                    break;
                }
            }
            if (dimensions == null) throw new IllegalArgumentException("Resolved sheet profile required");
        } else if (!"CUSTOM".equals(sheet.path("source").asText())) {
            throw new IllegalArgumentException("Sheet required");
        }
        var margins = sheet.path("margins");
        var orientation = sheet.has("orientation") ? sheet.path("orientation").asText() : "AS_SUPPLIED";
        PaperSheetLayout.Orientation direction;
        try { direction = PaperSheetLayout.Orientation.valueOf(orientation); }
        catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Invalid sheet orientation"); }
        var selected = new PaperSheetLayout.Sheet(number(dimensions, "width"), number(dimensions, "height"),
                number(margins, "top"), number(margins, "right"), number(margins, "bottom"), number(margins, "left"),
                List.of(direction));
        var assessment = PaperDesignDerivation.assess(model, selected);
        int copies = configuration.has("copies") ? configuration.path("copies").asInt() : 1;
        BigDecimal gsm = null;
        var stock = configuration.path("stock");
        if ("CUSTOM".equals(stock.path("source").asText()) && stock.path("gsm").isTextual())
            gsm = number(stock, "gsm");
        var estimate = assessment.layout().status() == PaperSheetLayout.Status.FITS
                ? PaperDesignDerivation.estimate(model, selected, copies, gsm) : null;
        return new Calculation(assessment, selected, estimate, copies);
    }

    private static BigDecimal number(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isTextual() || value.asText().length() > 16 || !value.asText().matches("[0-9]+(\\.[0-9]+)?"))
            throw new IllegalArgumentException("Required decimal field: " + field);
        return new BigDecimal(value.asText());
    }
}
