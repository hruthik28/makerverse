package com.makerverse.platform.security;

import java.util.UUID;
import java.sql.SQLException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AcceptanceStudioWriteGuardTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final DataSource source = mock(DataSource.class);
    private final String lineage = UUID.randomUUID().toString(), epoch = UUID.randomUUID().toString();

    @Test void rejectsWrongProfilesAndMissingDecisionBeforeDatabaseAccess() {
        var env = new MockEnvironment();
        env.setActiveProfiles("production", "acceptance", "makerverse-disposable-e2e");
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc, source,
                "approval-123", lineage, epoch).verify());
        env.setActiveProfiles("production", "acceptance", "makerverse-authorized-studio-writes");
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc, source,
                "", lineage, epoch).verify());
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc, source,
                "approval-123", "invalid", epoch).verify());
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc, source,
                "approval-123", lineage, lineage).verify());
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc, source,
                "approval-123", "00000000-0000-0000-0000-000000000000", epoch).verify());
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc, source,
                "approval-123", "1-1-1-1-1", epoch).verify());
        verifyNoInteractions(jdbc);
    }

    @Test void requiresMatchingActivePrimaryClockAndAvailableTlsEvidence() throws Exception {
        var env = new MockEnvironment();
        env.setActiveProfiles("production", "acceptance", "makerverse-authorized-studio-writes");
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(UUID.fromString(lineage)),
                eq(UUID.fromString(epoch)))).thenReturn(false, true);
        when(source.getConnection()).thenThrow(new SQLException("unavailable"));
        var guard = new AcceptanceStudioWriteGuard(env, jdbc, source, "approval-123", lineage, epoch);
        assertThrows(IllegalStateException.class, guard::verify);
        assertThrows(IllegalStateException.class, guard::verify);
        verify(source).getConnection();
    }

    @Test void requiresBothTlsLegsAndVerifiedIdentity() {
        var peer = AcceptanceConnectionEvidence.ClientTls.PEER_CERT_PRESENT;
        var valid = new AcceptanceConnectionEvidence.Observation(true, true, true, true, true, peer);
        assertTrue(AcceptanceStudioWriteGuard.secureForWrites(valid));
        assertFalse(AcceptanceStudioWriteGuard.secureForWrites(
                new AcceptanceConnectionEvidence.Observation(true, true, true, false, true, peer)));
        assertFalse(AcceptanceStudioWriteGuard.secureForWrites(
                new AcceptanceConnectionEvidence.Observation(true, true, true, null, true, peer)));
        assertFalse(AcceptanceStudioWriteGuard.secureForWrites(
                new AcceptanceConnectionEvidence.Observation(true, false, true, true, true, peer)));
        assertFalse(AcceptanceStudioWriteGuard.secureForWrites(
                new AcceptanceConnectionEvidence.Observation(true, true, false, true, true, peer)));
        assertFalse(AcceptanceStudioWriteGuard.secureForWrites(
                new AcceptanceConnectionEvidence.Observation(true, true, true, true, false, peer)));
        assertFalse(AcceptanceStudioWriteGuard.secureForWrites(
                new AcceptanceConnectionEvidence.Observation(true, true, true, true, true,
                        AcceptanceConnectionEvidence.ClientTls.PLAINTEXT)));
        assertFalse(AcceptanceStudioWriteGuard.secureForWrites(
                new AcceptanceConnectionEvidence.Observation(true, true, true, true, true,
                        AcceptanceConnectionEvidence.ClientTls.UNAVAILABLE)));
    }

    @Test void checksActualConnectionBeforeAllowingWrites() throws Exception {
        var env = new MockEnvironment();
        env.setActiveProfiles("production", "acceptance", "makerverse-authorized-studio-writes");
        env.setProperty("MAKERVERSE_DATABASE_USER", "runtime");
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(UUID.fromString(lineage)),
                eq(UUID.fromString(epoch)))).thenReturn(true);
        var connection = mock(Connection.class);
        var metadata = mock(DatabaseMetaData.class);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getURL()).thenReturn("jdbc:postgresql://region.pooler.supabase.com:5432/app");
        when(source.getConnection()).thenReturn(connection);
        var guard = new AcceptanceStudioWriteGuard(env, jdbc, source, "approval-123", lineage, epoch);
        var peer = AcceptanceConnectionEvidence.ClientTls.PEER_CERT_PRESENT;
        try (var inspection = mockStatic(AcceptanceConnectionEvidence.class, CALLS_REAL_METHODS)) {
            inspection.when(() -> AcceptanceConnectionEvidence.inspect(connection, "runtime"))
                    .thenReturn(new AcceptanceConnectionEvidence.Observation(true, true, true, false, true, peer),
                            new AcceptanceConnectionEvidence.Observation(true, true, true, true, true, peer));
            assertThrows(IllegalStateException.class, guard::verify);
            guard.verify();
        }
        verify(connection, times(2)).close();
    }

    @Test void rejectsTransactionPoolersAndUnknownEndpoints() {
        for (var endpoint : AcceptanceConnectionEvidence.Endpoint.values()) {
            boolean expected = endpoint == AcceptanceConnectionEvidence.Endpoint.SUPABASE_SHARED_SESSION
                    || endpoint == AcceptanceConnectionEvidence.Endpoint.SUPABASE_DIRECT;
            if (expected) assertTrue(AcceptanceStudioWriteGuard.allowsSessionFence(endpoint));
            else assertFalse(AcceptanceStudioWriteGuard.allowsSessionFence(endpoint));
        }
    }
}
