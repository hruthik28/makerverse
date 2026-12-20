package com.makerverse.platform.brick;

public final class BrickRevisionConflictException extends RuntimeException {
    private final long expected;
    private final long current;
    public BrickRevisionConflictException(long expected, long current) {
        this.expected = expected; this.current = current;
    }
    public long expected() { return expected; }
    public long current() { return current; }
}
