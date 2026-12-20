package com.makerverse.book;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.UUID;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

class BookPrintExporterTest {
    private final UUID project = UUID.fromString("12345678-1234-1234-1234-123456789abc");

    @Test
    void pdfContainsEverySideCoverAndInstructionsAndIsRepeatable() {
        var config = config(BookBinding.SADDLE_STITCH);
        var design = new BookDesignDeriver().derive(config);
        byte[] pdf = BookPrintExporter.pdf(config, design);
        String text = new String(pdf, StandardCharsets.US_ASCII);
        assertTrue(text.startsWith("%PDF-1.4"));
        assertTrue(text.contains("Signature 1 Sheet 1 FRONT"));
        assertTrue(text.contains("Signature 1 Sheet 1 BACK"));
        assertTrue(text.contains("BLANK"));
        assertTrue(text.contains("Cover template"));
        assertTrue(text.contains("SADDLE_STITCH"));
        assertTrue(text.contains("STAPLE"));
        assertArrayEquals(pdf, BookPrintExporter.pdf(config, design));
    }

    @Test
    void svgArchiveContainsBothSidesAndManifestForEveryPhysicalSheet() throws Exception {
        var config = config(BookBinding.PAMPHLET_STITCH);
        var design = new BookDesignDeriver().derive(config);
        byte[] zip = BookPrintExporter.svgZip(config, design, project, 2);
        assertArrayEquals(zip, BookPrintExporter.svgZip(config, design, project, 2));
        var names = new ArrayList<String>();
        try (var input = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (var entry = input.getNextEntry(); entry != null; entry = input.getNextEntry()) {
                names.add(entry.getName());
                String content = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                if (entry.getName().endsWith(".svg")) {
                    if (content.contains("<title>Cover template</title>")) {
                        assertTrue(content.contains("Cover template"));
                    } else {
                        assertTrue(content.contains("id=\"front\""));
                        assertTrue(content.contains("id=\"back\""));
                        assertTrue(content.contains("SEWING_HOLE"));
                    }
                    var parser = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder();
                    assertEquals("svg", parser.parse(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)))
                            .getDocumentElement().getNodeName());
                } else {
                    assertTrue(content.contains("\"formatVersion\":1"));
                    assertTrue(content.contains(project.toString()));
                }
            }
        }
        assertEquals(5, names.size()); // Three body sheets, a separate cover, and the manifest.
        assertEquals("manifest.json", names.getLast());
        assertTrue(names.getFirst().endsWith("-sheet-001.svg"));
    }

    private BookConfiguration config(BookBinding binding) {
        return BookConfiguration.parse(binding, 8, 12, "100", "140", "220", "160", "0.10");
    }
}
