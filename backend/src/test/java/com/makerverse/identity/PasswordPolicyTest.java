package com.makerverse.identity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PasswordPolicyTest {
    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsFifteenUnicodeCodePointsWithoutNormalizing() {
        assertDoesNotThrow(() -> policy.validate("abcdefghijklmno"));
        assertDoesNotThrow(() -> policy.validate("abcdefghijklmn😀"));
    }

    @Test
    void rejectsPasswordsOutsideCodePointBounds() {
        assertThrows(PasswordPolicy.Violation.class, () -> policy.validate("abcdefghijklmn"));
        assertThrows(PasswordPolicy.Violation.class, () -> policy.validate("a".repeat(129)));
    }

    @Test
    void rejectsPasswordsAboveUtf8ByteLimit() {
        assertThrows(PasswordPolicy.Violation.class, () -> policy.validate("😀".repeat(256)));
    }

    @Test
    void rejectsMalformedUnicodeInsteadOfReplacingIt() {
        assertThrows(PasswordPolicy.Violation.class, () -> policy.validate("abcdefghijklm\uD800"));
    }
}
