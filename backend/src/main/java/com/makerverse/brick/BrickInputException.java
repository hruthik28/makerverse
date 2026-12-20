package com.makerverse.brick;

public final class BrickInputException extends IllegalArgumentException {
    private final String code;
    private final String pointer;

    public BrickInputException(String code, String pointer) {
        super("Invalid Brick configuration.");
        this.code = code;
        this.pointer = pointer;
    }

    public String code() { return code; }
    public String pointer() { return pointer; }
}
