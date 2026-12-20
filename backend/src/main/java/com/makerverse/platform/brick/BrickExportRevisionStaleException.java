package com.makerverse.platform.brick;

import java.util.UUID;

/** The requested retained revision is owned but no longer the accepted current head. */
public final class BrickExportRevisionStaleException extends RuntimeException {
    private final UUID currentRevisionId;
    private final long currentVersion;

    public BrickExportRevisionStaleException(UUID currentRevisionId, long currentVersion) {
        this.currentRevisionId = currentRevisionId;
        this.currentVersion = currentVersion;
    }

    public UUID currentRevisionId() { return currentRevisionId; }
    public long currentVersion() { return currentVersion; }
}
