package com.makerverse.platform.projects;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RequestFieldPathTest {
    @Test void preservesBoundedIdentifierPaths() {
        assertEquals("/ownerId", RequestFieldPath.unknown("ownerId"));
        assertEquals("/" + "a".repeat(64), RequestFieldPath.unknown("a".repeat(64)));
    }

    @Test void suppressesUntrustedControlCharactersPathsAndLongNames() {
        for (String field : new String[]{null, "", "a\nb", "a/b", "a~b", "é", "a".repeat(65)}) {
            assertEquals("/", RequestFieldPath.unknown(field));
        }
    }
}
