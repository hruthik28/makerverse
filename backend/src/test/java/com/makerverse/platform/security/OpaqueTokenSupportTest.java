package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OpaqueTokenSupportTest {
    @Test
    void cookieLookupDigestMatchesDigestPersistedAtIssuance() {
        String token = OpaqueTokenSupport.generate();

        assertArrayEquals(OpaqueTokenSupport.hashToken(token), OpaqueTokenSupport.hashCookie(token));
    }

    @Test
    void cookieDigestRejectsNonCanonicalOrMalformedTokens() {
        assertNull(OpaqueTokenSupport.hashCookie(null));
        assertNull(OpaqueTokenSupport.hashCookie("not-a-token"));
        assertNull(OpaqueTokenSupport.hashCookie("B".repeat(43)));
    }
}
