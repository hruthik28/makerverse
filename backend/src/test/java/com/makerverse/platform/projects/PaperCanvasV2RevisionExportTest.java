package com.makerverse.platform.projects;

import com.makerverse.paper.PaperCanvasDraft;
import com.makerverse.paper.PaperSolidGenerator;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

class PaperCanvasV2RevisionExportTest {
    @Test void svgDownloadIsDeterministicArchiveBoundToRevisionAndFingerprint() throws Exception {
        var id = UUID.fromString("00000000-0000-4000-8000-000000000001");
        var item = new PaperCanvasDraft.Item(id, new PaperSolidGenerator.Cube(new BigDecimal("25.0")),
                105000, 148500, 0);
        var draft = new PaperCanvasDraft.Draft(new PaperCanvasDraft.Sheet(210000, 297000, 5000, 5000, 5000, 5000),
                List.of(item));
        var canonical = PaperCanvasV2Codec.encode(draft);
        byte[] snapshot = canonical.canonicalJson().getBytes(StandardCharsets.UTF_8);
        var format = PaperCanvasV2RevisionExport.Format.SVG;
        var archive = PaperCanvasV2RevisionExport.export(snapshot, canonical.sha256(), format, id, 2);
        assertEquals("application/zip", archive.format().mediaType());
        assertArrayEquals(archive.bytes(), PaperCanvasV2RevisionExport.export(snapshot, canonical.sha256(), format, id, 2).bytes());
        try (var zip = new ZipInputStream(new ByteArrayInputStream(archive.bytes()), StandardCharsets.UTF_8)) {
            assertEquals("paper-sheet-1.svg", zip.getNextEntry().getName());
            assertTrue(new String(zip.readAllBytes(), StandardCharsets.UTF_8).startsWith("<svg"));
            assertEquals("manifest.json", zip.getNextEntry().getName());
            var manifest = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(manifest.contains(id.toString()));
            assertTrue(manifest.contains("\"revisionVersion\":2"));
            assertNull(zip.getNextEntry());
        }
        assertThrows(IllegalArgumentException.class, () ->
                PaperCanvasV2RevisionExport.export(snapshot, new byte[32], format, id, 2));
        assertThrows(IllegalArgumentException.class, () ->
                PaperCanvasV2RevisionExport.export(snapshot, canonical.sha256(), format, id, 0));
    }
}
