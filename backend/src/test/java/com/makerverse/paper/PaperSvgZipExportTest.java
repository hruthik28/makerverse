package com.makerverse.paper;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;

class PaperSvgZipExportTest {
    private static final UUID PROJECT_ID = UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458");
    private static final PaperSheetLayout.Sheet A3 = new PaperSheetLayout.Sheet(mm("297"), mm("420"),
            mm("10"), mm("10"), mm("10"), mm("10"), List.of(PaperSheetLayout.Orientation.PORTRAIT));

    @Test
    void createsDeterministicContractNamedZipForEachApprovedFamily() throws Exception {
        List<PaperSolidGenerator.Model> models = List.of(
                new PaperSolidGenerator.Cube(mm("20.0")),
                new PaperSolidGenerator.Cuboid(mm("30.0"), mm("20.0"), mm("10.0")),
                new PaperSolidGenerator.TriangularPrism(mm("30.0"), mm("40.0"), mm("50.0"), mm("20.0")),
                new PaperSolidGenerator.SquarePyramid(mm("20.0"), mm("30.0")));

        for (var model : models) {
            var assessment = PaperDesignDerivation.assess(model, A3);
            var first = PaperSvgZipExport.generate(PROJECT_ID, 3, assessment, A3);
            var repeated = PaperSvgZipExport.generate(PROJECT_ID, 3, assessment, A3);

            assertEquals("makerverse-paper-" + PROJECT_ID + "-r3.zip", first.filename());
            assertArrayEquals(first.bytes(), repeated.bytes());
            Map<String, String> entries = unzip(first.bytes());
            String labeledSvg = entries.get("makerverse-paper-" + PROJECT_ID + "-r3-sheet-001.svg");
            var labels = PaperDesignDerivation.panelLabels(assessment.design().net());
            for (var label : labels) assertTrue(labeledSvg.contains("data-panel=\"" + label.faceId() + "\""));
            assertEquals(labels.stream().mapToInt(label -> label.pixels().size()).sum(), occurrences(labeledSvg, "<rect "));
            assertEquals(List.of(
                    "makerverse-paper-" + PROJECT_ID + "-r3-sheet-001.svg", "manifest.json"),
                    List.copyOf(entries.keySet()));
            assertTrue(entries.get("manifest.json").contains("\"formatVersion\":1"));
            assertTrue(entries.get("manifest.json").contains("\"studio\":\"PAPER\""));
            assertTrue(entries.get("manifest.json").contains("\"revisionVersion\":3"));
            assertTrue(entries.get("manifest.json").contains("\"width\":\"297\""));
            assertTrue(entries.get("manifest.json").contains("\"height\":\"420\""));
            assertFalse(entries.get("manifest.json").contains("project name"));
            String svg = entries.get("makerverse-paper-" + PROJECT_ID + "-r3-sheet-001.svg");
            assertTrue(svg.startsWith("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"297mm\" height=\"420mm\""));
            assertTrue(svg.contains("id=\"cut-lines\""));
            assertTrue(svg.contains("id=\"fold-lines\""));
            assertTrue(svg.contains("data-mark=\"cut-001\""));
            assertTrue(svg.contains("data-mark=\"fold-001\""));
            assertTrue(svg.endsWith("</svg>\n"));
            assertEquals(1, occurrences(svg, "id=\"cut-lines\""));
            assertEquals(assessment.design().markings().cutLines().size(), occurrences(svg, "data-mark=\"cut-"));
            assertEquals(assessment.design().markings().foldLines().size(), occurrences(svg, "data-mark=\"fold-"));
            assertValidXml(svg);
            byte[] copy = first.bytes();
            copy[0] ^= 0x7f;
            assertFalse(java.util.Arrays.equals(copy, first.bytes()), "export bytes are defensively copied");
        }
    }

    @Test
    void multiCopyArchivePreservesManifestIdentityAndEverySheet() throws Exception {
        var assessment = PaperDesignDerivation.assess(new PaperSolidGenerator.Cube(mm("20.0")), A3);
        var first = PaperSvgZipExport.generate(PROJECT_ID, 3, assessment, A3, 3);
        var repeated = PaperSvgZipExport.generate(PROJECT_ID, 3, assessment, A3, 3);
        assertArrayEquals(first.bytes(), repeated.bytes());
        var entries = unzip(first.bytes());
        String prefix = "makerverse-paper-" + PROJECT_ID + "-r3-sheet-";
        assertEquals(List.of(prefix + "001.svg", prefix + "002.svg", prefix + "003.svg", "manifest.json"),
                List.copyOf(entries.keySet()));
        assertEquals(entries.get(prefix + "001.svg"), entries.get(prefix + "002.svg"));
        String manifest = entries.get("manifest.json");
        assertTrue(manifest.contains("\"formatVersion\":1"));
        assertTrue(manifest.contains("\"studio\":\"PAPER\""));
        for (int i = 1; i <= 3; i++) {
            assertTrue(manifest.contains("\"index\":" + i + ",\"filename\":\"" + prefix + "00" + i + ".svg\""));
        }
    }

    @Test
    void usesTheAssessedLandscapeSheetDimensionsForSvgAndManifest() throws Exception {
        var landscape = new PaperSheetLayout.Sheet(mm("210"), mm("297"), mm("5"), mm("5"), mm("5"), mm("5"),
                List.of(PaperSheetLayout.Orientation.LANDSCAPE));
        var assessment = PaperDesignDerivation.assess(new PaperSolidGenerator.Cube(mm("20.0")), landscape);

        var export = PaperSvgZipExport.generate(PROJECT_ID, 1, assessment, landscape);
        var entries = unzip(export.bytes());

        assertTrue(entries.get("manifest.json").contains("\"width\":\"297\""));
        assertTrue(entries.get("manifest.json").contains("\"height\":\"210\""));
        assertTrue(entries.get("makerverse-paper-" + PROJECT_ID + "-r1-sheet-001.svg")
                .contains("width=\"297mm\" height=\"210mm\""));
    }

    @Test
    void rejectsBlockedLayoutsAndMismatchedAssessmentInsteadOfProducingAnArtifact() {
        var model = new PaperSolidGenerator.Cube(mm("20.0"));
        var nonfitSheet = new PaperSheetLayout.Sheet(mm("40"), mm("40"), mm("0"), mm("0"), mm("0"), mm("0"),
                List.of(PaperSheetLayout.Orientation.AS_SUPPLIED));
        var nonfit = PaperDesignDerivation.assess(model, nonfitSheet);

        var blocked = assertThrows(PaperSvgZipExport.ExportBlockedException.class,
                () -> PaperSvgZipExport.generate(PROJECT_ID, 1, nonfit, nonfitSheet));
        assertEquals("LAYOUT_DOES_NOT_FIT", blocked.findings().getFirst().code());
        assertThrows(IllegalArgumentException.class,
                () -> PaperSvgZipExport.generate(PROJECT_ID, 1, nonfit, A3));
        assertThrows(IllegalArgumentException.class,
                () -> PaperSvgZipExport.generate(PROJECT_ID, 0,
                        PaperDesignDerivation.assess(model, A3), A3));
        assertThrows(NullPointerException.class,
                () -> PaperSvgZipExport.generate(null, 1, PaperDesignDerivation.assess(model, A3), A3));
    }

    private static Map<String, String> unzip(byte[] archive) throws IOException {
        var entries = new java.util.LinkedHashMap<String, String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(archive), StandardCharsets.UTF_8)) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                entries.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return entries;
    }

    private static int occurrences(String text, String token) {
        int count = 0, offset = 0;
        while ((offset = text.indexOf(token, offset)) >= 0) { count++; offset += token.length(); }
        return count;
    }

    private static void assertValidXml(String svg) throws Exception {
        var factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var document = factory.newDocumentBuilder().parse(new org.xml.sax.InputSource(new java.io.StringReader(svg)));
        assertEquals("svg", document.getDocumentElement().getLocalName());
        assertEquals("http://www.w3.org/2000/svg", document.getDocumentElement().getNamespaceURI());
    }

    private static BigDecimal mm(String value) { return new BigDecimal(value); }
}
