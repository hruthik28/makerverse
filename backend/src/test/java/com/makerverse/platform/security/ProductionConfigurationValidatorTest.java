package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionConfigurationValidatorTest {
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
