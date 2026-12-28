package com.makerverse.paper;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PaperMultiCopyExportTest {
    private final UUID id = UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458");
    private final PaperSheetLayout.Sheet sheet = new PaperSheetLayout.Sheet(
            new BigDecimal("297"), new BigDecimal("420"), BigDecimal.TEN, BigDecimal.TEN,
            BigDecimal.TEN, BigDecimal.TEN, List.of(PaperSheetLayout.Orientation.PORTRAIT));

    @Test
    void exportsOneValidatedSheetPerCopy() throws Exception {
        var design = PaperDesignDerivation.assess(new PaperSolidGenerator.Cube(new BigDecimal("20.0")), sheet);
        var pdf = PaperPdfExport.generate(id, 2, design, sheet, 3);
        String text = new String(pdf.bytes(), StandardCharsets.US_ASCII);
        assertTrue(text.contains("/Count 3"));
        assertEquals(3, text.split("/Type /Page /Parent", -1).length - 1);
        assertArrayEquals(pdf.bytes(), PaperPdfExport.generate(id, 2, design, sheet, 3).bytes());
        var zip = PaperSvgZipExport.generate(id, 2, design, sheet, 3);
        List<String> names = new ArrayList<>();
        try (var stream = new ZipInputStream(new ByteArrayInputStream(zip.bytes()))) {
            for (var entry = stream.getNextEntry(); entry != null; entry = stream.getNextEntry()) {
                names.add(entry.getName());
                String contents = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                if (entry.getName().equals("manifest.json")) {
                    assertTrue(contents.contains("\"index\":3"));
                } else {
                    assertTrue(contents.contains("width=\"297mm\""));
                    assertTrue(contents.contains("id=\"fold-lines\""));
                }
            }
        }
        assertEquals(4, names.size());
        assertTrue(names.get(2).endsWith("-sheet-003.svg"));
        assertEquals("manifest.json", names.get(3));
        assertArrayEquals(zip.bytes(), PaperSvgZipExport.generate(id, 2, design, sheet, 3).bytes());
        assertThrows(IllegalArgumentException.class, () -> PaperPdfExport.generate(id, 2, design, sheet, 0));
        assertThrows(IllegalArgumentException.class, () -> PaperSvgZipExport.generate(id, 2, design, sheet, 101));
    }
}
