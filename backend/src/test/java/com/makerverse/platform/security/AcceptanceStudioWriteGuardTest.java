package com.makerverse.platform.security;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AcceptanceStudioWriteGuardTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final String lineage = UUID.randomUUID().toString(), epoch = UUID.randomUUID().toString();

    @Test void rejectsWrongProfilesAndMissingDecisionBeforeDatabaseAccess() {
        var env = new MockEnvironment();
        env.setActiveProfiles("production", "acceptance", "makerverse-disposable-e2e");
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc,
                "approval-123", lineage, epoch).verify());
        env.setActiveProfiles("production", "acceptance", "makerverse-authorized-studio-writes");
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc,
                "", lineage, epoch).verify());
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc,
                "approval-123", "invalid", epoch).verify());
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc,
                "approval-123", lineage, lineage).verify());
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc,
                "approval-123", "00000000-0000-0000-0000-000000000000", epoch).verify());
        assertThrows(IllegalStateException.class, () -> new AcceptanceStudioWriteGuard(env, jdbc,
                "approval-123", "1-1-1-1-1", epoch).verify());
        verifyNoInteractions(jdbc);
    }

    @Test void requiresMatchingActivePrimaryClock() {
        var env = new MockEnvironment();
        env.setActiveProfiles("production", "acceptance", "makerverse-authorized-studio-writes");
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(UUID.fromString(lineage)),
                eq(UUID.fromString(epoch)))).thenReturn(false, true);
        var guard = new AcceptanceStudioWriteGuard(env, jdbc, "approval-123", lineage, epoch);
        assertThrows(IllegalStateException.class, guard::verify);
        guard.verify();
    }
}
