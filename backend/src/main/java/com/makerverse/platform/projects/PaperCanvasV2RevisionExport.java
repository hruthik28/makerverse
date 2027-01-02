package com.makerverse.platform.projects;

import com.makerverse.paper.PaperCanvasPreviewExport;

import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Local revision export projection. The caller supplies a stored V2 snapshot
 * and its fingerprint. No controller or runtime export route registers this
 * class.
 */
public final class PaperCanvasV2RevisionExport {
    public static final int MAX_BYTES = 8 * 1024 * 1024;

    public enum Format {
        PDF("application/pdf"),
        SVG("application/zip");

        private final String mediaType;
        Format(String mediaType) { this.mediaType = mediaType; }
        public String mediaType() { return mediaType; }
    }

    public record Artifact(Format format, byte[] bytes) {
        public Artifact {
            if (format == null || bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES)
                throw new IllegalArgumentException("Invalid Paper canvas export");
            bytes = bytes.clone();
        }
        @Override public byte[] bytes() { return bytes.clone(); }
    }

    private PaperCanvasV2RevisionExport() { }

    public static Artifact export(byte[] snapshot, byte[] fingerprint, Format format, UUID projectId, long version) {
        if (format == null || projectId == null || version < 1)
            throw new IllegalArgumentException("Export format and revision identity are required");
        var draft = PaperCanvasV2Codec.readRevision(snapshot, fingerprint);
        byte[] bytes = switch (format) {
            case PDF -> PaperCanvasPreviewExport.pdf(draft);
            case SVG -> archive(draft, projectId, version);
        };
        return new Artifact(format, bytes);
    }

    private static byte[] archive(com.makerverse.paper.PaperCanvasDraft.Draft draft, UUID projectId, long version) {
        String filename = "paper-sheet-1.svg";
        var sheet = draft.sheet();
        String width = java.math.BigDecimal.valueOf(sheet.width(), 3).stripTrailingZeros().toPlainString();
        String height = java.math.BigDecimal.valueOf(sheet.height(), 3).stripTrailingZeros().toPlainString();
        String manifest = "{\"formatVersion\":1,\"studio\":\"PAPER\",\"projectId\":\"" + projectId
                + "\",\"revisionVersion\":" + version + ",\"unit\":\"mm\",\"sheets\":[{\"index\":1,\"filename\":\""
                + filename + "\",\"width\":\"" + width + "\",\"height\":\"" + height + "\",\"unit\":\"mm\"}]}";
        try {
            var bytes = new ByteArrayOutputStream();
            try (var zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
                put(zip, filename, PaperCanvasPreviewExport.svg(draft));
                put(zip, "manifest.json", manifest);
            }
            return bytes.toByteArray();
        } catch (IOException error) {
            throw new IllegalStateException("Paper SVG archive generation failed", error);
        }
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        var entry = new ZipEntry(name);
        entry.setTime(315_532_800_000L);
        zip.putNextEntry(entry);
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
