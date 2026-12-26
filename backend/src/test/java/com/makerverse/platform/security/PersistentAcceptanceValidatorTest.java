package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PersistentAcceptanceValidatorTest {
    private MockEnvironment configuration() {
        var env = new MockEnvironment();
        env.setActiveProfiles("persistent-acceptance");
        env.setProperty("MAKERVERSE_ACCEPTANCE_DATABASE_NAME", "makerverse_acceptance");
        env.setProperty("MAKERVERSE_ACCEPTANCE_DATABASE_HOST", "db.example.org");
        env.setProperty("MAKERVERSE_ACCEPTANCE_DATABASE_PORT", "5432");
        env.setProperty("MAKERVERSE_ACCEPTANCE_DATABASE_ROLE", "makerverse_acceptance_app");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://db.example.org/makerverse_acceptance?sslmode=verify-full");
        env.setProperty("spring.datasource.username", "makerverse_acceptance_app");
        env.setProperty("spring.datasource.password", "test-only");
        env.setProperty("makerverse.security.allowed-origin", "https://acceptance.example.org");
        env.setProperty("makerverse.email.public-origin", "https://acceptance.example.org");
        env.setProperty("makerverse.email.dispatch.enabled", "true");
        env.setProperty("MAKERVERSE_SMTP_STARTTLS", "true");
        for (String key : new String[] {"makerverse.book.calculation.enabled",
                "makerverse.book.persistence.enabled", "makerverse.book.export.enabled",
                "makerverse.brick.calculation.enabled", "makerverse.brick.persistence.enabled",
                "makerverse.brick.history.enabled", "makerverse.brick.export.enabled",
                "makerverse.projects.shell-creation-enabled", "makerverse.projects.detail-enabled",
                "makerverse.projects.rename-enabled", "makerverse.security.cursor.enabled",
                "makerverse.security.cursor.listing-enabled"}) env.setProperty(key, "true");
        for (String key : new String[] {"spring.mail.host", "spring.mail.username", "spring.mail.password",
                "makerverse.email.from", "makerverse.email.outbox-key-id", "makerverse.email.outbox-key",
                "makerverse.security.csrf.active-key-id", "makerverse.security.csrf.active-key",
                "makerverse.security.rate-limit.hmac-key"}) env.setProperty(key, "test-only");
        return env;
    }

    @Test
    void acceptsOnlyMatchingDatabaseIdentity() throws Exception {
        var source = mock(DataSource.class);
        var connection = mock(Connection.class);
        var statement = mock(PreparedStatement.class);
        var result = mock(ResultSet.class);
        var privileges = mock(PreparedStatement.class);
        var restricted = mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement("SELECT current_database(), current_user, "
                + "rolsuper, rolcreatedb, rolcreaterole, rolreplication, rolbypassrls, "
                + "pg_has_role(current_user, 'makerverse_app', 'USAGE'), "
                + "EXISTS (SELECT 1 FROM pg_roles r WHERE r.rolname NOT IN (current_user, 'makerverse_app') "
                + "AND pg_has_role(current_user, r.oid, 'MEMBER')) "
                + "FROM pg_roles WHERE rolname = current_user")).thenReturn(statement);
        when(connection.prepareStatement(PersistentAcceptanceValidator.RESTRICTED_OBJECTS)).thenReturn(privileges);
        when(privileges.executeQuery()).thenReturn(restricted);
        when(restricted.next()).thenReturn(true);
        when(restricted.getBoolean(1)).thenReturn(true);
        when(statement.executeQuery()).thenReturn(result);
        when(result.next()).thenReturn(true);
        when(result.getString(1)).thenReturn("makerverse_acceptance");
        when(result.getString(2)).thenReturn("makerverse_acceptance_app");
        when(result.getBoolean(8)).thenReturn(true);
        assertDoesNotThrow(() -> new PersistentAcceptanceValidator(configuration(), source));
        when(result.getString(1)).thenReturn("another_database");
        assertThrows(IllegalStateException.class, () -> new PersistentAcceptanceValidator(configuration(), source));
        when(result.getString(1)).thenReturn("makerverse_acceptance");
        when(result.getBoolean(3)).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> new PersistentAcceptanceValidator(configuration(), source));
        when(result.getBoolean(3)).thenReturn(false);
        when(restricted.getBoolean(1)).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> new PersistentAcceptanceValidator(configuration(), source));
        when(restricted.next()).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> new PersistentAcceptanceValidator(configuration(), source));
        verify(connection, times(5)).close();
    }

    @Test
    void rejectsUnsafeSettingsBeforeConnecting() {
        var source = mock(DataSource.class);
        var env = configuration();
        env.setActiveProfiles("persistent-acceptance", "production");
        assertThrows(IllegalStateException.class, () -> new PersistentAcceptanceValidator(env, source));
        env.setActiveProfiles("persistent-acceptance");
        env.setProperty("makerverse.paper.integration.enabled", "true");
        assertThrows(IllegalStateException.class, () -> new PersistentAcceptanceValidator(env, source));
        env.setProperty("makerverse.paper.integration.enabled", "false");
        env.setProperty("makerverse.migrations.run", "true");
        assertThrows(IllegalStateException.class, () -> new PersistentAcceptanceValidator(env, source));
        env.setProperty("makerverse.migrations.run", "false");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://db.example.org/makerverse_acceptance?sslmode=require");
        assertThrows(IllegalStateException.class, () -> new PersistentAcceptanceValidator(env, source));
        verifyNoInteractions(source);
    }

    @Test
    void rejectsAmbiguousEndpointAndRole() {
        assertFalse(PersistentAcceptanceValidator.validEndpoint(
                "jdbc:postgresql://db.example.org/makerverse_acceptance?sslmode=verify-full",
                "other.example.org", "5432", "makerverse_acceptance"));
        assertFalse(PersistentAcceptanceValidator.validRole("makerverse_app"));
        assertFalse(PersistentAcceptanceValidator.validEndpoint(
                "jdbc:postgresql://db.example.org/production?sslmode=verify-full", "db.example.org", "5432", "production"));
    }
}
