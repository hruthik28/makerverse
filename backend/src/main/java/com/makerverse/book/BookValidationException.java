package com.makerverse.book;

/** Stable, field-addressed validation failure for private Book domain calculations. */
public final class BookValidationException extends IllegalArgumentException {
    private final String code;
    private final String field;

    public BookValidationException(String code, String field) {
        super(code + " at " + field);
        this.code = code;
        this.field = field;
    }

    public String code() { return code; }
    public String field() { return field; }
}
