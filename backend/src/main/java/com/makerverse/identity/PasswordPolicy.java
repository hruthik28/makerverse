package com.makerverse.identity;

import java.nio.charset.StandardCharsets;

/** Implements the owner-approved password length bounds without transforming user input. */
public final class PasswordPolicy {
    public static final int MIN_CODE_POINTS = 15;
    public static final int MAX_CODE_POINTS = 128;
    public static final int MAX_UTF8_BYTES = 1_024;

    public void validate(String password) {
        if (password == null || !isWellFormedUnicode(password)) {
            throw new Violation();
        }
        int codePoints = password.codePointCount(0, password.length());
        if (codePoints < MIN_CODE_POINTS || codePoints > MAX_CODE_POINTS
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_UTF8_BYTES) {
            throw new Violation();
        }
    }

    private static boolean isWellFormedUnicode(String value) {
        for (int index = 0; index < value.length(); index++) {
            char current = value.charAt(index);
            if (Character.isHighSurrogate(current)) {
                if (index + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(index + 1))) {
                    return false;
                }
                index++;
            } else if (Character.isLowSurrogate(current)) {
                return false;
            }
        }
        return true;
    }

    public static final class Violation extends IllegalArgumentException {
        public Violation() {
            super("Password does not meet the required length and encoding constraints.");
        }
    }
}
