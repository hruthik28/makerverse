package com.makerverse.identity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmailOriginTest {
    @Test void httpsOriginsRemainRequiredOutsideLocalDemo() {
        assertEquals("https://example.org", EmailOutboxDispatcher.validateOrigin("https://example.org", false));
        assertThrows(IllegalStateException.class, () -> EmailOutboxDispatcher.validateOrigin("http://127.0.0.1:5173", false));
    }
    @Test void localDemoAcceptsOnlyExplicitLoopbackHttpOrigins() {
        assertEquals("http://127.0.0.1:5173", EmailOutboxDispatcher.validateOrigin("http://127.0.0.1:5173", true));
        assertEquals("http://localhost:5173", EmailOutboxDispatcher.validateOrigin("http://localhost:5173", true));
        for (String origin : new String[]{"http://example.org:5173", "http://localhost.evil:5173",
                "http://localhost:5173/path", "http://user@localhost:5173", "http://localhost:5173?x=1"}) {
            assertThrows(IllegalStateException.class, () -> EmailOutboxDispatcher.validateOrigin(origin, true));
        }
    }
}
