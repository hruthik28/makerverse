package com.makerverse.platform.brick;

public final class BrickSnapshotIntegrityException extends RuntimeException {
    public BrickSnapshotIntegrityException() { super("The saved Brick revision failed integrity verification."); }
}
