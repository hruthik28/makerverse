package com.makerverse.platform.brick;

import com.makerverse.book.BookBinding;
import com.makerverse.book.BookConfiguration;
import com.makerverse.paper.PaperSolidGenerator;
import com.makerverse.platform.book.BookCalculationController;
import com.makerverse.platform.projects.PaperCanonicalizer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Local payload-size observations only. Candidate limits are not API policy. */
class RequestPayloadCandidateTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test void measureRepresentativeValidRequests() {
        String paper = """
                {"requestId":"00000000-0000-4000-8000-000000000001","expectedVersion":1,
                 "studioSchemaVersion":1,"derivationVersion":"PAPER-GEOMETRY-NET-1",
                 "configuration":{"studio":"PAPER","modelFamily":"CUBE",
                 "dimensions":{"unit":"mm","parameters":{"edge":"100.0"}}}}
                """;
        var paperJson = PaperCanonicalizer.decodeRawJson(paper.getBytes(StandardCharsets.UTF_8));
        var edge = new BigDecimal(paperJson.path("configuration").path("dimensions").path("parameters").path("edge").asText());
        assertEquals(6, PaperSolidGenerator.generate(new PaperSolidGenerator.Cube(edge)).faces().size());

        var book = new BookCalculationController.CalculationRequest("SADDLE_STITCH", 64, 16,
                "100", "140", "200", "140", new BookCalculationController.Margins("0", "0", "0", "0"));
        assertNotNull(new BookCalculationController().calculate(book).getBody());
        assertNotNull(BookConfiguration.parse(BookBinding.SADDLE_STITCH, 64, 16, "100", "140", "200", "140"));

        var placements = new ArrayList<BrickCalculationController.PlacementInput>();
        for (int i = 0; i < 2000; i++) {
            placements.add(new BrickCalculationController.PlacementInput(new UUID(0x4000L, 0x8000000000000000L + i).toString(),
                    "unit", "red", 0, 0, i, "0"));
        }
        var brick = new BrickCalculationController.CalculationRequest(new BrickCalculationController.Configuration(
                "BRICK", 1, null, placements, List.of(new BrickCalculationController.InventoryInput("unit", "red", 2000))));
        byte[] encoded = mapper.writeValueAsBytes(brick);
        var decoded = mapper.readValue(encoded, BrickCalculationController.CalculationRequest.class);
        assertEquals(2000, BrickCalculationController.parse(decoded).placements().size());
        var derived = new com.makerverse.brick.BrickDesignDeriver().derive(BrickCalculationController.parse(decoded),
                com.makerverse.brick.BrickCatalogueRelease.t10Candidate());
        assertTrue(derived.assessment().connected());

        report("Paper SAVE (formatted)", paper.getBytes(StandardCharsets.UTF_8).length);
        report("Book calculation", mapper.writeValueAsBytes(book).length);
        report("Brick calculation (2000 placements)", encoded.length);
    }

    private static void report(String label, int bytes) {
        assertTrue(bytes < 1024 * 1024, "Representative payload exceeds 1 MiB candidate");
        assertTrue(bytes < 2 * 1024 * 1024, "Representative payload exceeds 2 MiB candidate");
        System.out.printf("Local request-size candidate: %s bytes=%d below1MiB=%s below2MiB=%s%n",
                label, bytes, bytes < 1024 * 1024, bytes < 2 * 1024 * 1024);
    }
}
