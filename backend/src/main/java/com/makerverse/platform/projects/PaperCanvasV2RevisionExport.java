package com.makerverse.platform.projects;

import com.makerverse.paper.PaperCanvasPreviewExport;

import java.nio.charset.StandardCharsets;

/**
 * Local revision export projection. The caller supplies a stored V2 snapshot
 * and its fingerprint. No controller or runtime export route registers this
 * class.
 */
public final class PaperCanvasV2RevisionExport {
    public static final int MAX_BYTES = 8 * 1024 * 1024;

    public enum Format {
        PDF("application/pdf"),
        SVG("image/svg+xml");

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

    public static Artifact export(byte[] snapshot, byte[] fingerprint, Format format) {
        if (format == null) throw new IllegalArgumentException("Export format is required");
        var draft = PaperCanvasV2Codec.readRevision(snapshot, fingerprint);
        byte[] bytes = switch (format) {
            case PDF -> PaperCanvasPreviewExport.pdf(draft);
            case SVG -> PaperCanvasPreviewExport.svg(draft).getBytes(StandardCharsets.UTF_8);
        };
        return new Artifact(format, bytes);
    }
}
