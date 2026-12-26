package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.springframework.mock.env.MockEnvironment;

class ProductionConfigurationValidatorTest {
    @Test
    void rejectsUnsafeRuntimeSettings() {
        var environment = new MockEnvironment().withProperty("unused", "unused");
        String url = "jdbc:postgresql://db.example.org/app?sslmode=verify-full";
        assertThrows(IllegalStateException.class, () -> new ProductionConfigurationValidator(
                "https://example.org", "https://example.org", url, "makerverse_migrator",
                true, true, "mail.example.org", "test-user", "test-password", "sender@example.org", false, false, "test", 10, 2, environment));
        assertThrows(IllegalStateException.class, () -> new ProductionConfigurationValidator(
                "https://example.org", "https://example.org", url, "makerverse_app",
                true, true, "mail.example.org", "test-user", "test-password", "sender@example.org", true, false, "test", 10, 2, environment));
        environment.setActiveProfiles("production", "makerverse-disposable-e2e");
        assertThrows(IllegalStateException.class, () -> new ProductionConfigurationValidator(
                "https://example.org", "https://example.org", url, "makerverse_app",
                true, true, "mail.example.org", "test-user", "test-password", "sender@example.org", false, false, "test", 10, 2, environment));
        assertTrue(ProductionConfigurationValidator.validPool(10, 2));
        assertFalse(ProductionConfigurationValidator.validPool(21, 2));
        assertFalse(ProductionConfigurationValidator.validPool(2, 3));
    }

    @Test
    void requiresProductionMailCredentials() {
        var environment = new MockEnvironment();
        String url = "jdbc:postgresql://db.example.org/app?sslmode=verify-full";
        for (String[] credentials : new String[][] {{"", "test-password"}, {"test-user", " "}}) {
            assertThrows(IllegalStateException.class, () -> new ProductionConfigurationValidator(
                    "https://example.org", "https://example.org", url, "makerverse_app",
                    true, true, "mail.example.org", credentials[0], credentials[1], "sender@example.org",
                    false, false, "test", 10, 2, environment));
        }
        new ProductionConfigurationValidator("https://example.org", "https://example.org", url, "makerverse_app",
                true, true, "mail.example.org", "test-user", "test-password", "sender@example.org",
                false, false, "test", 10, 2, environment);
    }

    @Test
    void acceptsOnlyHttpsOriginsWithoutPathsOrCredentials() {
        assertTrue(ProductionConfigurationValidator.validOrigin("https://example.org"));
        assertFalse(ProductionConfigurationValidator.validOrigin("http://example.org"));
        assertFalse(ProductionConfigurationValidator.validOrigin("https://example.org/"));
        assertFalse(ProductionConfigurationValidator.validOrigin("https://user@example.org"));
    }

    @Test
    void diagnosticsNameInvalidSettingsWithoutDisclosingValues() {
        var failure = assertThrows(IllegalStateException.class, () -> new ProductionConfigurationValidator(
                "https://example.org", "https://example.org",
                "jdbc:postgresql://db.example.org/app?sslmode=verify-full", "makerverse_app",
                false, true, "mail.example.org", "test-user", "private-test-password", "sender@example.org",
                false, false, "private-db-password", 10, 2, new MockEnvironment()));
        assertTrue(failure.getMessage().contains("MAKERVERSE_EMAIL_DISPATCH_ENABLED"));
        assertFalse(failure.getMessage().contains("private-test-password"));
        assertFalse(failure.getMessage().contains("private-db-password"));
    }

    @Test
    void acceptsOnlyTheRestrictedRoleOnSupabaseSessionPoolers() {
        String pooler = "jdbc:postgresql://aws-1-ap-southeast-1.pooler.supabase.com:5432/postgres?sslmode=verify-full";
        String user = "makerverse_app.abcdefghijklmnopqrst";
        assertTrue(ProductionConfigurationValidator.validDatabaseUser(pooler, user));
        assertFalse(ProductionConfigurationValidator.validDatabaseUser(pooler, "makerverse_migrator.abcdefghijklmnopqrst"));
        assertFalse(ProductionConfigurationValidator.validDatabaseUser(pooler, "makerverse_app.short"));
        assertFalse(ProductionConfigurationValidator.validDatabaseUser(
                "jdbc:postgresql://aws-1-ap-southeast-1.pooler.supabase.com.example.org/postgres?sslmode=verify-full", user));
        assertFalse(ProductionConfigurationValidator.validDatabaseUser(
                "jdbc:postgresql://db.example.org/postgres?sslmode=verify-full", user));
        new ProductionConfigurationValidator("https://example.org", "https://example.org", pooler, user,
                true, true, "mail.example.org", "test-user", "test-password", "sender@example.org",
                false, false, "test", 10, 2, new MockEnvironment());
    }

    @Test
    void requiresVerifiedDatabaseTlsAndSeparateCredentials() {
        assertTrue(ProductionConfigurationValidator.validDatabaseUrl("jdbc:postgresql://db.example.org/app?sslmode=verify-full"));
        assertFalse(ProductionConfigurationValidator.validDatabaseUrl("jdbc:postgresql://db.example.org/app?sslmode=require"));
        assertFalse(ProductionConfigurationValidator.validDatabaseUrl("jdbc:postgresql://db.example.org/app?sslmode=verify-full&password=redacted"));
        assertFalse(ProductionConfigurationValidator.validDatabaseUrl("jdbc:postgresql://db.example.org/app?sslmode=verify-full&sslmode=disable"));
    }
}
