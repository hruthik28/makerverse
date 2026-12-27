package com.makerverse.platform.health;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DATABASE_URL", matches = ".+")
class RuntimeDatabaseIdentityPostgresTest {
    @Test
    void readsActualConnectionMetadataFromIsolatedPostgres() {
        String url = System.getenv("MAKERVERSE_TEST_DATABASE_URL");
        String role = System.getenv("MAKERVERSE_TEST_DATABASE_USER");
        var datasource = new DriverManagerDataSource(url, role,
                System.getenv("MAKERVERSE_TEST_DATABASE_PASSWORD"));
        var identity = new RuntimeDatabaseIdentity(new JdbcTemplate(datasource)).inspect();
        assertNotNull(identity.connectionHost());
        assertNotNull(identity.database());
        assertEquals(role, identity.role());
        assertEquals(Boolean.FALSE, identity.serverTls());
        assertFalse(identity.superuser());
        assertFalse(identity.createDatabase());
        assertFalse(identity.createRole());
        assertTrue(identity.selectableTables() > 0);
        assertEquals(0, identity.truncatableTables());
    }
}
