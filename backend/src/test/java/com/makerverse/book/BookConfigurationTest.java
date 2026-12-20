package com.makerverse.book;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookConfigurationTest {
    @Test
    void acceptsInclusiveDimensionBoundsAndPreservesExactDecimalScale() {
        BookConfiguration configuration = BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                "1.00", "1200.00", "1200.00", "1.00");

        assertEquals(new BigDecimal("1.00"), configuration.trimWidthMm());
        assertEquals(new BigDecimal("1200.00"), configuration.trimHeightMm());
        assertEquals(new BigDecimal("1200.00"), configuration.sheetWidthMm());
        assertEquals(new BigDecimal("1.00"), configuration.sheetHeightMm());
        assertEquals(configuration, BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                "1.00", "1200.00", "1200.00", "1.00"));
    }

    @Test
    void rejectsMissingAndMalformedDimensionTokensWithFieldAddressedErrors() {
        List<String> invalidTokens = java.util.Arrays.asList(null, "", "0", "0.99", "1200.01",
                "1.000", "01200.00", "-1", "+1", "1e2", " 1", "1 ", "1,000", "١");
        String[] fields = {"/trim/width", "/trim/height", "/sheet/width", "/sheet/height"};

        for (String field : fields) {
            for (String token : invalidTokens) {
                String trimWidth = field.equals("/trim/width") ? token : "10";
                String trimHeight = field.equals("/trim/height") ? token : "10";
                String sheetWidth = field.equals("/sheet/width") ? token : "30";
                String sheetHeight = field.equals("/sheet/height") ? token : "30";

                BookValidationException failure = assertThrows(BookValidationException.class,
                        () -> BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                                trimWidth, trimHeight, sheetWidth, sheetHeight),
                        () -> "token=" + token + " field=" + field);
                assertEquals(field.startsWith("/trim/") ? "TRIM_DIMENSION_INVALID" : "SHEET_DIMENSION_INVALID",
                        failure.code());
                assertEquals(field, failure.field());
            }
        }
    }

    @Test
    void enforcesSevenCharacterTokenLimitAndTwoFractionDigitsWithoutRounding() {
        assertEquals(new BigDecimal("1200.00"), BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                "1200.00", "10", "1200.00", "10").trimWidthMm());

        BookValidationException overlong = assertThrows(BookValidationException.class,
                () -> BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                        "01200.00", "10", "1200", "10"));
        assertEquals("/trim/width", overlong.field());

        BookValidationException overprecise = assertThrows(BookValidationException.class,
                () -> BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                        "1.001", "10", "1200", "10"));
        assertEquals("/trim/width", overprecise.field());
    }

    @Test
    void acceptsOneFractionalDigitAndDoesNotNormalizeLeadingZeroTokens() {
        BookConfiguration configuration = BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                "001.2", "10", "30", "30");
        assertEquals(new BigDecimal("001.2"), configuration.trimWidthMm());
    }

    @Test
    void parsedTrimScaleSurvivesImpositionDerivation() {
        BookConfiguration configuration = BookConfiguration.parse(BookBinding.SADDLE_STITCH, 8, 8,
                "1.20", "3.40", "3.40", "4.00");
        BookImposition result = new BookImpositionPlanner().derive(configuration);
        BookImposition.PageSlot first = result.signatures().getFirst().sheets().getFirst()
                .side(BookImposition.SideName.FRONT).slots().getFirst();

        assertEquals(new BigDecimal("1.20"), first.widthMm());
        assertEquals(new BigDecimal("3.40"), first.heightMm());
    }
}
