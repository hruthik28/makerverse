package com.makerverse.platform.health;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MAKERVERSE_DIAGNOSTIC_TEST_JDBC_URL", matches = "jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/makerverse_diagnostic_test")
class RuntimeDatabaseIdentityPostgresTest {
    @Test
    void readsActualConnectionMetadataFromIsolatedPostgres() {
        String url = System.getenv("MAKERVERSE_DIAGNOSTIC_TEST_JDBC_URL");
        var datasource = new DriverManagerDataSource(url, "postgres",
                System.getenv("MAKERVERSE_DIAGNOSTIC_TEST_DATABASE_PASSWORD"));
        var identity = new RuntimeDatabaseIdentity(new JdbcTemplate(datasource)).inspect();
        assertEquals("127.0.0.1", identity.connectionHost());
        assertEquals("makerverse_diagnostic_test", identity.database());
        assertEquals("postgres", identity.role());
        assertEquals(Boolean.FALSE, identity.serverTls());
        assertTrue(identity.superuser());
        assertTrue(identity.databaseCreate());
        assertTrue(identity.selectableTables() >= 0);
        assertTrue(identity.truncatableTables() >= 0);
    }
}
