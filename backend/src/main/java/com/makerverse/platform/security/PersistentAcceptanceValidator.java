package com.makerverse.platform.security;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.net.URI;
import java.sql.SQLException;
import java.util.Arrays;

/** Checks the explicitly configured acceptance endpoint before the application starts serving. */
@Component
@Profile("persistent-acceptance")
public final class PersistentAcceptanceValidator {
    public PersistentAcceptanceValidator(Environment environment, DataSource dataSource) {
        String database = required(environment, "MAKERVERSE_ACCEPTANCE_DATABASE_NAME");
        String host = required(environment, "MAKERVERSE_ACCEPTANCE_DATABASE_HOST");
        String port = required(environment, "MAKERVERSE_ACCEPTANCE_DATABASE_PORT");
        String role = required(environment, "MAKERVERSE_ACCEPTANCE_DATABASE_ROLE");
        String url = required(environment, "spring.datasource.url");
        String user = required(environment, "spring.datasource.username");
        required(environment, "spring.datasource.password");
        if (!Arrays.equals(environment.getActiveProfiles(), new String[] {"persistent-acceptance"})
                || !validEndpoint(url, host, port, database) || !validRole(role) || !role.equals(user)
                || !validOrigin(required(environment, "makerverse.security.allowed-origin"))
                || !required(environment, "makerverse.security.allowed-origin").equals(
                        required(environment, "makerverse.email.public-origin"))
                || environment.getProperty("makerverse.migrations.run", Boolean.class, false)
                || environment.getProperty("spring.flyway.enabled", Boolean.class, false)
                || environment.getProperty("makerverse.paper.integration.enabled", Boolean.class, false)) {
            throw invalid("runtime configuration");
        }
        for (String feature : new String[] {"makerverse.book.calculation.enabled",
                "makerverse.book.persistence.enabled", "makerverse.book.export.enabled",
                "makerverse.brick.calculation.enabled", "makerverse.brick.persistence.enabled",
                "makerverse.brick.history.enabled", "makerverse.brick.export.enabled",
                "makerverse.projects.shell-creation-enabled", "makerverse.projects.detail-enabled",
                "makerverse.projects.rename-enabled", "makerverse.security.cursor.enabled",
                "makerverse.security.cursor.listing-enabled"}) {
            if (!environment.getProperty(feature, Boolean.class, false)) throw invalid(feature);
        }
        if (!environment.getProperty("makerverse.email.dispatch.enabled", Boolean.class, false)
                || !environment.getProperty("MAKERVERSE_SMTP_STARTTLS", Boolean.class, false)) {
            throw invalid("email TLS configuration");
        }
        for (String setting : new String[] {"spring.mail.host", "spring.mail.username", "spring.mail.password",
                "makerverse.email.from", "makerverse.email.outbox-key-id", "makerverse.email.outbox-key",
                "makerverse.security.csrf.active-key-id", "makerverse.security.csrf.active-key",
                "makerverse.security.rate-limit.hmac-key"}) required(environment, setting);
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement("SELECT current_database(), current_user, "
                     + "rolsuper, rolcreatedb, rolcreaterole, rolreplication, rolbypassrls, "
                     + "pg_has_role(current_user, 'makerverse_app', 'USAGE'), "
                     + "EXISTS (SELECT 1 FROM pg_roles r WHERE r.rolname NOT IN (current_user, 'makerverse_app') "
                     + "AND pg_has_role(current_user, r.oid, 'MEMBER')) "
                     + "FROM pg_roles WHERE rolname = current_user");
             var result = statement.executeQuery()) {
            if (!result.next() || !database.equals(result.getString(1)) || !role.equals(result.getString(2))
                    || result.getBoolean(3) || result.getBoolean(4) || result.getBoolean(5)
                    || result.getBoolean(6) || result.getBoolean(7) || !result.getBoolean(8)
                    || result.getBoolean(9)) {
                throw invalid("database identity or privileges");
            }
        } catch (SQLException unavailable) {
            // Driver exceptions may contain connection details.
            throw invalid("database identity query");
        }
    }

    static boolean validEndpoint(String url, String host, String port, String database) {
        if (!ProductionConfigurationValidator.validDatabaseUrl(url)
                || !"makerverse_acceptance".equals(database) || !port.matches("[1-9][0-9]{0,4}")
                || !host.matches("[a-zA-Z0-9.-]+")) return false;
        try {
            URI endpoint = URI.create(url.substring(5));
            int actualPort = endpoint.getPort() == -1 ? 5432 : endpoint.getPort();
            return actualPort <= 65535 && actualPort == Integer.parseInt(port)
                    && host.equalsIgnoreCase(endpoint.getHost()) && ("/" + database).equals(endpoint.getRawPath());
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    static boolean validRole(String role) {
        return role.matches("makerverse_acceptance_app(?:_[a-z0-9]+)?");
    }

    static boolean validOrigin(String value) {
        try {
            URI origin = URI.create(value);
            return "https".equals(origin.getScheme()) && origin.getHost() != null
                    && origin.getRawUserInfo() == null && origin.getRawQuery() == null
                    && origin.getRawFragment() == null && "".equals(origin.getRawPath())
                    && (origin.getPort() == -1 || (origin.getPort() > 0 && origin.getPort() <= 65535));
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    private static String required(Environment environment, String key) {
        String value = environment.getProperty(key);
        if (value == null || value.isBlank()) throw invalid(key);
        return value;
    }

    private static IllegalStateException invalid(String category) {
        return new IllegalStateException("Persistent acceptance configuration is invalid: " + category);
    }
}
