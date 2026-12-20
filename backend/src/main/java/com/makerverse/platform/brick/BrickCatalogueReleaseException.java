package com.makerverse.platform.brick;

public final class BrickCatalogueReleaseException extends RuntimeException {
    public BrickCatalogueReleaseException() { super("The saved Brick catalogue release is unavailable or failed integrity verification."); }
}
