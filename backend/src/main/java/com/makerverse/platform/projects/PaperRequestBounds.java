package com.makerverse.platform.projects;

import java.io.IOException;
import java.io.InputStream;

/** Byte limits for the existing disposable Paper HTTP adapter. */
final class PaperRequestBounds {
    static final int MAX_BODY_BYTES = 2 * 1024 * 1024;
    static final int MAX_CONFIGURATION_BYTES = 1024 * 1024;

    private PaperRequestBounds() { }

    static byte[] read(InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(MAX_BODY_BYTES + 1);
        return bytes.length > MAX_BODY_BYTES ? null : bytes;
    }
}
