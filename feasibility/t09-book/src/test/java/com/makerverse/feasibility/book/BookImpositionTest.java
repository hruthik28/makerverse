package com.makerverse.feasibility.book;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BookImpositionTest {
    private final BookImposition generator = new BookImposition();

    @Test
    void eightPageSaddleStitchHasExpectedBookletSequence() {
        var result = generator.generate(new BookInput("8-saddle", BindingStyle.SADDLE_STITCH, 8, 8, 148, 210, 297, 210));
        assertEquals(java.util.List.of(8,1,2,7,6,3,4,5), result.imposedPageSequence());
        assertEquals(1, result.signatureCount());
        assertTrue(result.pageMultiplicityValid());
    }

    @Test
    void sixtyFourPagesAreImposedAcrossCandidateSixteenPageSignatures() {
        var result = generator.generate(new BookInput("64-pamphlet", BindingStyle.PAMPHLET_STITCH, 64, 16, 148, 210, 297, 210));
        assertEquals(4, result.signatureCount());
        assertEquals(16, result.sheets().size());
        assertEquals(64, result.imposedPageSequence().size());
        assertTrue(result.pageMultiplicityValid());
    }

    @Test
    void bothBindingStylesHaveDistinctBindingMarks() {
        var saddle = generator.generate(new BookInput("s", BindingStyle.SADDLE_STITCH, 8, 8, 148, 210, 297, 210));
        var pamphlet = generator.generate(new BookInput("p", BindingStyle.PAMPHLET_STITCH, 8, 8, 148, 210, 297, 210));
        assertNotEquals(saddle.sheets().get(0).marks(), pamphlet.sheets().get(0).marks());
    }

    @Test
    void rejectsUnsupportedPageCountAndInsufficientSheetWidth() {
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new BookInput("bad", BindingStyle.SADDLE_STITCH, 10, 16, 148, 210, 297, 210)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new BookInput("bad", BindingStyle.SADDLE_STITCH, 8, 16, 148, 210, 280, 210)));
    }

    @Test
    void repeatedImpositionHasIdenticalArtifacts() {
        var input = new BookInput("repeat", BindingStyle.SADDLE_STITCH, 8, 8, 148, 210, 297, 210);
        var a = generator.generate(input); var b = generator.generate(input);
        assertEquals(a.svg(), b.svg()); assertArrayEquals(a.pdf(), b.pdf()); assertEquals(a.csv(), b.csv());
    }

    @Test
    void pdfUsesDeclaredMillimetreSheetAndCenteredTrimAtPhysicalPointScale() {
        var result = generator.generate(new BookInput("pdf-scale", BindingStyle.SADDLE_STITCH,
                8, 8, 148, 210, 297, 210));
        String pdf = new String(result.pdf(), java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(pdf.contains("/MediaBox [0 0 841.8898 595.2756]"));
        assertTrue(pdf.contains("1.4173 0.0000 419.5276 595.2756 re S"));
        assertTrue(pdf.contains("420.9449 0.0000 419.5276 595.2756 re S"));
        assertTrue(pdf.contains("420.9449 0.0000 m 420.9449 595.2756 l S"));
    }

    @Test
    void pdfContainsBothPressSidesForEveryPhysicalSheetWithStableSheetAndSignatureIdentity() {
        var result = generator.generate(new BookInput("complete-pdf", BindingStyle.PAMPHLET_STITCH,
                64, 16, 148, 210, 297, 210));
        String pdf = new String(result.pdf(), java.nio.charset.StandardCharsets.US_ASCII);
        int expectedPages = result.sheets().size() * 2;
        assertTrue(pdf.contains("/Count " + expectedPages));
        assertEquals(expectedPages, pdf.split("/Type /Page ", -1).length - 1);
        for (var sheet : result.sheets()) {
            assertTrue(pdf.contains("signature=" + sheet.signature() + " sheet=" + sheet.sheet() + " side=front"));
            assertTrue(pdf.contains("signature=" + sheet.signature() + " sheet=" + sheet.sheet() + " side=back"));
        }
        assertTrue(pdf.contains("SEWING_HOLE_1|SEWING_HOLE_2|SEWING_HOLE_3"));
    }

    @Test
    void svgZipContainsEveryPhysicalSheetBothSidesAndApprovedManifestShape() throws Exception {
        var input = new BookInput("all-sheets", BindingStyle.SADDLE_STITCH, 32, 16, 148, 210, 297, 210);
        var result = generator.generate(input);
        var projectId = java.util.UUID.nameUUIDFromBytes(("t09-feasibility:" + input.id()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals("makerverse-book-" + projectId + "-r1.zip", result.archiveName());
        var entries = new java.util.LinkedHashMap<String, String>();
        try (var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(result.svgZip()), java.nio.charset.StandardCharsets.UTF_8)) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                entries.put(entry.getName(), new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        assertEquals(result.sheets().size() + 1, entries.size());
        assertTrue(entries.containsKey("manifest.json"));
        String manifest = entries.get("manifest.json");
        assertTrue(manifest.startsWith("{\"formatVersion\":1,\"studio\":\"BOOK\",\"projectId\":\"" + projectId + "\",\"revisionVersion\":1,\"unit\":\"mm\",\"sheets\":["));
        for (int i = 0; i < result.sheets().size(); i++) {
            String filename = "makerverse-book-" + projectId + "-r1-sheet-" + String.format(java.util.Locale.ROOT, "%03d", i + 1) + ".svg";
            String svg = entries.get(filename);
            assertNotNull(svg, filename);
            assertTrue(svg.contains("width=\"297mm\" height=\"210mm\""), filename);
            assertTrue(svg.contains("data-side=\"front\""), filename);
            assertTrue(svg.contains("data-side=\"back\""), filename);
            assertTrue(manifest.contains("\"filename\":\"" + filename + "\""), filename);
            var xmlFactory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            xmlFactory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            xmlFactory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            xmlFactory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            xmlFactory.newDocumentBuilder().parse(new org.xml.sax.InputSource(new java.io.StringReader(svg)));
        }
        assertArrayEquals(result.svgZip(), generator.generate(input).svgZip());
        assertEquals(result.sheets().size() * 2 * 2, result.marks().size());
        assertTrue(result.marks().stream().allMatch(mark -> mark.xMm() >= 74 && mark.xMm() <= 223
                && mark.yMm() >= 0 && mark.yMm() <= 210), "candidate staple marks remain on the trim fold");
        assertEquals(4, result.materialEstimate().stapleCount());
        assertEquals(result.sheets().size(), result.materialEstimate().bodySheetCount());
        assertEquals(0.10 * (input.pageCount() / 2.0), result.materialEstimate().spineWidthMm(), 1e-9);
        assertEquals(2 * result.signatureCount(), result.materialEstimate().stapleCount());
        assertEquals(4, result.instructions().size());
        assertTrue(entries.values().stream().filter(value -> value.startsWith("<svg")).allMatch(value -> value.contains("data-mark=")));
        assertTrue(new String(result.pdf(), java.nio.charset.StandardCharsets.US_ASCII).contains("% candidate-mark="));
    }

    @Test
    void pamphletCandidateMarksThreadEstimateAndInstructionsUseDeclaredGeometryFormula() {
        var input = new BookInput("pamphlet-candidate", BindingStyle.PAMPHLET_STITCH, 8, 8, 148, 210, 297, 210);
        var result = generator.generate(input);
        assertEquals(result.sheets().size() * 2 * 3, result.marks().size());
        assertTrue(result.marks().stream().allMatch(mark -> mark.xMm() == 148.5
                && mark.yMm() >= 0 && mark.yMm() <= input.sheetHeightMm()));
        assertEquals(0, result.materialEstimate().stapleCount());
        assertEquals(2 * input.trimHeightMm() + 2 * input.trimWidthMm() + 2 * 0.4,
                result.materialEstimate().candidateThreadLengthMm(), 1e-9);
        assertEquals(2, result.materialEstimate().bodySheetCount());
        assertTrue(result.instructions().stream().anyMatch(step -> step.contains("three marked spine holes")));
    }

    @Test
    void everySignatureContainsEachOfItsPagesExactlyOnce() {
        var result = generator.generate(new BookInput("32-saddle", BindingStyle.SADDLE_STITCH, 32, 16, 148, 210, 297, 210));
        for (int signature = 0; signature < 2; signature++) {
            int lower = signature * 16 + 1, upper = lower + 15;
            var pages = new java.util.ArrayList<Integer>();
            int signatureNumber = signature + 1;
            result.sheets().stream().filter(s -> s.signature() == signatureNumber).forEach(s -> { pages.addAll(s.front()); pages.addAll(s.back()); });
            pages.sort(Integer::compareTo);
            assertEquals(java.util.stream.IntStream.rangeClosed(lower, upper).boxed().toList(), pages);
        }
    }

    @Test
    void allSupportedCountsImposeExactlyOnceAndPadOnlyTheFinalSignature() {
        for (var style : BindingStyle.values()) for (int count=8;count<=64;count+=4) {
            var result=generator.generate(new BookInput("sweep-"+style+"-"+count,style,count,16,148,210,297,210));
            assertTrue(result.pageMultiplicityValid(),style+" "+count);
            assertEquals((count+15)/16,result.signatureCount());
            assertEquals(count,result.imposedPageSequence().size());
            assertEquals(count,result.sheets().stream().flatMap(s->java.util.stream.Stream.concat(s.front().stream(),s.back().stream())).filter(p->p!=0).count());
        }
    }

    @Test
    void partialFinalSignatureUsesExplicitZeroBlankSlots() {
        var result=generator.generate(new BookInput("20-saddle",BindingStyle.SADDLE_STITCH,20,16,148,210,297,210));
        assertEquals(2,result.signatureCount());
        assertTrue(result.pageMultiplicityValid());
        assertEquals(12,result.sheets().stream().filter(s->s.signature()==2).flatMap(s->java.util.stream.Stream.concat(s.front().stream(),s.back().stream())).filter(p->p==0).count());
        assertTrue(result.csv().contains("PAD_FINAL_SIGNATURE_WITH_ZERO_BLANKS"));
        assertTrue(result.svg().contains("0=blank"));
    }
}
