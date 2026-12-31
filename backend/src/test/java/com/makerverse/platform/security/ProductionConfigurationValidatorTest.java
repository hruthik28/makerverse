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

    @Test
    void permitsHttpsMailOnlyWithTheAcceptanceProfileAndPreservesTheSmtpRequirement() {
        assertTrue(ProductionConfigurationValidator.validMailTransport("resend", true, false, ""));
        assertFalse(ProductionConfigurationValidator.validMailTransport("resend", false, false, ""));
        assertFalse(ProductionConfigurationValidator.validMailTransport("resend", false, true, "smtp.example.org"));
        assertTrue(ProductionConfigurationValidator.validMailTransport("brevo", true, false, ""));
        assertFalse(ProductionConfigurationValidator.validMailTransport("brevo", false, true, "smtp.example.org"));
        assertTrue(ProductionConfigurationValidator.validMailTransport("mailjet", true, false, ""));
        assertFalse(ProductionConfigurationValidator.validMailTransport("mailjet", false, true, "smtp.example.org"));
        assertTrue(ProductionConfigurationValidator.validMailTransport("smtp", false, true, "smtp.example.org"));
        assertFalse(ProductionConfigurationValidator.validMailTransport("smtp", false, false, "smtp.example.org"));
        assertFalse(ProductionConfigurationValidator.validMailTransport("smtp", false, true, ""));
        assertFalse(ProductionConfigurationValidator.validMailTransport("unknown", true, true, "smtp.example.org"));
    }
}
