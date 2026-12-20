package com.makerverse.book;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/** Strict parser for the OD-21 Book dimension token contract. */
final class BookDimensionToken {
    private static final int MAX_TOKEN_LENGTH = 7;
    private static final BigDecimal MIN_MM = BigDecimal.ONE;
    private static final BigDecimal MAX_MM = BigDecimal.valueOf(1200);
    private static final Pattern DECIMAL = Pattern.compile("[0-9]+(?:\\.[0-9]{1,2})?");

    private BookDimensionToken() { }

    static BigDecimal parse(String token, String field, String code) {
        if (token == null || token.length() > MAX_TOKEN_LENGTH || !DECIMAL.matcher(token).matches()) {
            throw new BookValidationException(code, field);
        }
        BigDecimal value = new BigDecimal(token);
        if (value.compareTo(MIN_MM) < 0 || value.compareTo(MAX_MM) > 0) {
            throw new BookValidationException(code, field);
        }
        return value;
    }
}
