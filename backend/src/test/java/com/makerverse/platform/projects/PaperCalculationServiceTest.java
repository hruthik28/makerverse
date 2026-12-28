package com.makerverse.platform.projects;

import com.makerverse.paper.PaperSheetLayout;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class PaperCalculationServiceTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final PaperCalculationService service = new PaperCalculationService(
            new PaperProjectPersistence(mock(DataSource.class), mapper, Duration.ofSeconds(10)), mapper);

    private String configuration(String family, String parameters, String width, String height, int copies) {
        return """
            {"studio":"PAPER","modelFamily":"%s","dimensions":{"unit":"mm","parameters":%s},
             "sheet":{"source":"CUSTOM","unit":"mm","width":"%s","height":"%s","orientation":"PORTRAIT",
             "margins":{"unit":"mm","top":"0","right":"0","bottom":"0","left":"0"}},"copies":%d}
            """.formatted(family, parameters, width, height, copies);
    }

    @Test
    void calculatesAllFamiliesAndMultipleCopies() {
        String[][] cases = {{"CUBE", "{\"edge\":\"20\"}"},
                {"CUBOID", "{\"width\":\"20\",\"depth\":\"30\",\"height\":\"40\"}"},
                {"TRIANGULAR_PRISM", "{\"a\":\"30\",\"b\":\"40\",\"c\":\"50\",\"length\":\"20\"}"},
                {"SQUARE_PYRAMID", "{\"baseEdge\":\"20\",\"height\":\"30\"}"}};
        for (var item : cases) {
            var result = service.calculate(mapper.readTree(configuration(item[0], item[1], "210", "297", 3)), null);
            assertEquals(PaperSheetLayout.Status.FITS, result.assessment().layout().status());
            assertEquals(3, result.estimate().sheets());
            assertFalse(result.assessment().design().instructions().isEmpty());
        }
    }

    @Test
    void blocksInvalidGeometryAndReportsNonfittingSheets() {
        var invalid = mapper.readTree(configuration("TRIANGULAR_PRISM",
                "{\"a\":\"10\",\"b\":\"20\",\"c\":\"30\",\"length\":\"10\"}", "210", "297", 1));
        assertThrows(IllegalArgumentException.class, () -> service.calculate(invalid, null));
        var small = mapper.readTree(configuration("CUBE", "{\"edge\":\"50\"}", "10", "10", 1));
        var result = service.calculate(small, null);
        assertEquals(PaperSheetLayout.Status.DOES_NOT_FIT, result.assessment().layout().status());
        assertNull(result.estimate());
        var copies = mapper.readTree(configuration("CUBE", "{\"edge\":\"20\"}", "210", "297", 101));
        assertThrows(IllegalArgumentException.class, () -> service.calculate(copies, null));
    }
}
