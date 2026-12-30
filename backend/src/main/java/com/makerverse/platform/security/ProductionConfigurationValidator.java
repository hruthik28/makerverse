package com.makerverse.platform.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.HashSet;
import java.util.Set;

/** Reject incomplete production configuration before accepting requests. */
@Component
@Profile("production")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class ProductionConfigurationValidator {
    public ProductionConfigurationValidator(
            @Value("${MAKERVERSE_APP_ORIGIN:}") String origin,
            @Value("${MAKERVERSE_PUBLIC_ORIGIN:}") String publicOrigin,
            @Value("${MAKERVERSE_DATABASE_URL:}") String databaseUrl,
            @Value("${MAKERVERSE_DATABASE_USER:}") String databaseUser,
            @Value("${MAKERVERSE_EMAIL_DISPATCH_ENABLED:false}") boolean emailEnabled,
            @Value("${MAKERVERSE_SMTP_STARTTLS:false}") boolean startTls,
            @Value("${MAKERVERSE_SMTP_HOST:}") String smtpHost,
            @Value("${MAKERVERSE_EMAIL_FROM:}") String emailFrom,
            @Value("${makerverse.email.transport:smtp}") String mailTransport,
            Environment environment) {
        if (!validOrigin(origin) || !origin.equals(publicOrigin)
                || !validDatabaseUrl(databaseUrl) || databaseUser.isBlank()
                || !emailEnabled || emailFrom.isBlank()
                || !validMailTransport(mailTransport, environment.matchesProfiles("acceptance"), startTls, smtpHost)) {
            throw new IllegalStateException("Production configuration is incomplete or insecure.");
        }
    }

    static boolean validMailTransport(String transport, boolean acceptance, boolean startTls, String smtpHost) {
        return switch (transport) {
            case "smtp" -> startTls && !smtpHost.isBlank();
            case "resend", "brevo", "mailjet" -> acceptance;
            default -> false;
        };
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
