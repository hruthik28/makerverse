package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SameOriginPolicyTest {
    private final SameOriginPolicy policy = new SameOriginPolicy("https://app.example.test");

    @Test
    void acceptsOnlyTheConfiguredOrigin() {
        assertTrue(policy.allows("https://app.example.test"));
        assertFalse(policy.allows("https://app.example.test:444"));
        assertFalse(policy.allows("http://app.example.test"));
        assertFalse(policy.allows("https://other.example.test"));
    }

    @Test
    void rejectsMalformedOrNonOriginValues() {
        assertFalse(policy.allows(null));
        assertFalse(policy.allows("null"));
        assertFalse(policy.allows("https://app.example.test/path"));
        assertFalse(policy.allows("https://user@app.example.test"));
        assertFalse(new SameOriginPolicy("").allows("https://app.example.test"));
    }
}
