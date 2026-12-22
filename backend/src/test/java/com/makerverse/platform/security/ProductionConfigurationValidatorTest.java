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
    void requiresVerifiedDatabaseTlsAndSeparateCredentials() {
        assertTrue(ProductionConfigurationValidator.validDatabaseUrl("jdbc:postgresql://db.example.org/app?sslmode=verify-full"));
        assertFalse(ProductionConfigurationValidator.validDatabaseUrl("jdbc:postgresql://db.example.org/app?sslmode=require"));
        assertFalse(ProductionConfigurationValidator.validDatabaseUrl("jdbc:postgresql://db.example.org/app?sslmode=verify-full&password=redacted"));
        assertFalse(ProductionConfigurationValidator.validDatabaseUrl("jdbc:postgresql://db.example.org/app?sslmode=verify-full&sslmode=disable"));
    }
}
