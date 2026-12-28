package com.makerverse.paper;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipInputStream;
import static org.junit.jupiter.api.Assertions.*;

class PaperMultiCopyExportTest {
    @Test
    void exportsOneSheetPerCopyAndRejectsInvalidCounts() throws Exception {
        var sheet = new PaperSheetLayout.Sheet(new BigDecimal("210"), new BigDecimal("297"),
                BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN,
                List.of(PaperSheetLayout.Orientation.PORTRAIT));
        var assessment = PaperDesignDerivation.assess(new PaperSolidGenerator.Cube(new BigDecimal("20")), sheet);
        var id = UUID.randomUUID();
        String pdf = new String(PaperPdfExport.generate(id, 1, assessment, sheet, 3).bytes(), StandardCharsets.US_ASCII);
        assertTrue(pdf.contains("/Count 3"));
        assertEquals(3, pdf.split("/Type /Page /Parent", -1).length - 1);
        var archive = PaperSvgZipExport.generate(id, 1, assessment, sheet, 3);
        try (var zip = new ZipInputStream(new ByteArrayInputStream(archive.bytes()))) {
            for (int i = 1; i <= 3; i++) {
                var entry = zip.getNextEntry();
                assertTrue(entry.getName().endsWith(String.format("sheet-%03d.svg", i)));
                assertTrue(new String(zip.readAllBytes(), StandardCharsets.UTF_8).contains("<svg"));
            }
            assertEquals("manifest.json", zip.getNextEntry().getName());
            assertTrue(new String(zip.readAllBytes(), StandardCharsets.UTF_8).contains("\"index\":3"));
            assertNull(zip.getNextEntry());
        }
        assertThrows(IllegalArgumentException.class, () -> PaperPdfExport.generate(id, 1, assessment, sheet, 0));
        assertThrows(IllegalArgumentException.class, () -> PaperSvgZipExport.generate(id, 1, assessment, sheet, 101));
    }
}
