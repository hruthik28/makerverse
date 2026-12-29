package com.makerverse.platform.health;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/not-used",
        "spring.datasource.username=test",
        "spring.datasource.password=test",
        "spring.flyway.enabled=false",
        "makerverse.security.csrf.active-key-id=test-v1",
        "makerverse.security.csrf.active-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "makerverse.email.outbox-key-id=test-v1",
        "makerverse.email.outbox-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "MAKERVERSE_DIAGNOSTIC_TOKEN=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class RuntimeDatabaseDiagnosticTest {
    @Autowired MockMvc mvc;
    @MockitoBean JdbcTemplate jdbc;
    @MockitoBean RuntimeDatabaseIdentity identity;

    @BeforeEach
    void resetStartupInteractions() {
        clearInvocations(jdbc, identity);
    }

    @Test
    void anonymousRequestsCannotInspectDatabase() throws Exception {
        mvc.perform(get("/api/v1/ops/database-identity")
                .header("X-Makerverse-Diagnostic-Token", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(identity);
    }

    @Test
    void authenticatedUserWithoutOperatorTokenCannotInspectDatabase() throws Exception {
        mvc.perform(get("/api/v1/ops/database-identity").with(user("test")))
                .andExpect(status().isNotFound());
        verifyNoInteractions(identity);
    }

    @Test
    void wrongOperatorTokenCannotInspectDatabase() throws Exception {
        mvc.perform(get("/api/v1/ops/database-identity").with(user("test"))
                .header("X-Makerverse-Diagnostic-Token", "BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB="))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"));
        verifyNoInteractions(identity);
    }

    @Test
    void guestCannotInspectDatabaseEvenWithOperatorToken() throws Exception {
        var guest = new com.makerverse.identity.OwnerPrincipal(java.util.UUID.randomUUID(), "guest@guest.invalid", true);
        mvc.perform(get("/api/v1/ops/database-identity").with(user(guest))
                .header("X-Makerverse-Diagnostic-Token", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"));
        verifyNoInteractions(identity);
    }

    @Test
    void authenticatedOperatorCanInspectDatabaseWithoutCaching() throws Exception {
        when(identity.inspect()).thenReturn(new RuntimeDatabaseIdentity.Identity("db.example.test", "postgres", "app", true, false, false, false, false, false, false, false, 20, 16, 10, 5, 0));
        mvc.perform(get("/api/v1/ops/database-identity").with(user("test"))
                .header("X-Makerverse-Diagnostic-Token", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.role").value("app"))
                .andExpect(jsonPath("$.serverTls").value(true));
    }
}
