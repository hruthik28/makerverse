package com.makerverse.platform.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Reject incomplete production configuration before accepting requests. */
@Component
@Profile("production")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class ProductionConfigurationValidator {
    public ProductionConfigurationValidator(
            @Value("${makerverse.security.allowed-origin:}") String origin,
            @Value("${makerverse.email.public-origin:}") String publicOrigin,
            @Value("${spring.datasource.url:}") String databaseUrl,
            @Value("${spring.datasource.username:}") String databaseUser,
            @Value("${MAKERVERSE_EMAIL_DISPATCH_ENABLED:false}") boolean emailEnabled,
            @Value("${MAKERVERSE_SMTP_STARTTLS:false}") boolean startTls,
            @Value("${MAKERVERSE_SMTP_HOST:}") String smtpHost,
            @Value("${MAKERVERSE_SMTP_USERNAME:}") String smtpUsername,
            @Value("${MAKERVERSE_SMTP_PASSWORD:}") String smtpPassword,
            @Value("${MAKERVERSE_EMAIL_FROM:}") String emailFrom,
            @Value("${makerverse.migrations.run:false}") boolean migrationsRequested,
            @Value("${spring.flyway.enabled:false}") boolean automaticFlyway,
            @Value("${spring.datasource.password:}") String databasePassword,
            @Value("${spring.datasource.hikari.maximum-pool-size:10}") int maximumPoolSize,
            @Value("${spring.datasource.hikari.minimum-idle:2}") int minimumIdle,
            Environment environment) {
        if (!validOrigin(origin) || !origin.equals(publicOrigin)
                || !validDatabaseUrl(databaseUrl) || !validDatabaseUser(databaseUrl, databaseUser)
                || databasePassword.isBlank() || migrationsRequested || automaticFlyway
                || !validPool(maximumPoolSize, minimumIdle)
                || Arrays.asList(environment.getActiveProfiles()).contains("makerverse-disposable-e2e")
                || !emailEnabled || !startTls || smtpHost.isBlank() || smtpUsername.isBlank()
                || smtpPassword.isBlank() || emailFrom.isBlank()) {
            throw new IllegalStateException("Production configuration is incomplete or insecure.");
        }
    }

    static boolean validPool(int maximum, int minimumIdle) {
        return maximum >= 1 && maximum <= 20 && minimumIdle >= 0 && minimumIdle <= maximum;
    }

    static boolean validOrigin(String value) {
        try {
            URI uri = URI.create(value);
            return "https".equals(uri.getScheme()) && uri.getHost() != null
                    && uri.getRawUserInfo() == null && uri.getRawQuery() == null
                    && uri.getRawFragment() == null && "".equals(uri.getRawPath())
                    && (uri.getPort() == -1 || uri.getPort() == 443);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    static boolean validDatabaseUser(String databaseUrl, String user) {
        if ("makerverse_app".equals(user)) return true;
        if (user == null || !user.matches("makerverse_app\\.[a-z0-9]{20}")) return false;
        try {
            if (!databaseUrl.startsWith("jdbc:postgresql://")) return false;
            String host = URI.create(databaseUrl.substring(5)).getHost();
            return host != null && host.matches("aws-[0-9]+-[a-z0-9-]+\\.pooler\\.supabase\\.com");
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    static boolean validDatabaseUrl(String value) {
        try {
            if (!value.startsWith("jdbc:postgresql://")) return false;
            URI uri = URI.create(value.substring(5));
            if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawFragment() != null
                    || uri.getRawPath() == null || uri.getRawPath().length() < 2 || uri.getRawQuery() == null) return false;
            Set<String> seen = new HashSet<>();
            boolean verified = false;
            for (String item : uri.getRawQuery().split("&", -1)) {
                String[] pair = item.split("=", 2);
                if (pair.length != 2 || !Set.of("sslmode", "sslrootcert", "connectTimeout", "socketTimeout", "ApplicationName")
                        .contains(pair[0]) || !seen.add(pair[0])) return false;
                if ("sslmode".equals(pair[0])) verified = "verify-full".equals(pair[1]);
            }
            return verified;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }
}
