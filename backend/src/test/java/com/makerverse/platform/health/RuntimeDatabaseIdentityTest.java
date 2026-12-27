package com.makerverse.platform.health;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RuntimeDatabaseIdentityTest {
    @Test
    void missingOrShortConfigurationDisablesInspection() {
        RuntimeDatabaseIdentity identity = mock(RuntimeDatabaseIdentity.class);
        for (String configured : new String[] {"", "short"}) {
            var response = new RuntimeDatabaseDiagnosticController(identity, configured)
                    .inspect("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
            assertEquals(404, response.getStatusCode().value());
        }
        verifyNoInteractions(identity);
    }

    @Test
    void hostExtractionNeverReturnsCredentialsOrQueryParameters() {
        assertEquals("db.example.test", RuntimeDatabaseIdentity.hostOnly(
                "jdbc:postgresql://user:password@db.example.test:5432/postgres?password=secret"));
        assertNull(RuntimeDatabaseIdentity.hostOnly("jdbc:postgresql:invalid"));
        assertNull(RuntimeDatabaseIdentity.hostOnly("jdbc:postgresql://[invalid"));
    }
}
