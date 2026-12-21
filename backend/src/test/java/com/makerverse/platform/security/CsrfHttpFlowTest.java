package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/not-used",
        "spring.datasource.username=test",
        "spring.datasource.password=test",
        "spring.flyway.enabled=false",
        "makerverse.security.allowed-origin=https://makerverse.example.test",
        "makerverse.security.csrf.active-key-id=unit-test-v1",
        "makerverse.security.csrf.active-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "makerverse.email.outbox-key-id=unit-outbox-v1",
        "makerverse.email.outbox-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "makerverse.security.rate-limit.hmac-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
// The methods share a Spring-managed Mockito bean and its reset lifecycle.
@Execution(ExecutionMode.SAME_THREAD)
class CsrfHttpFlowTest {
    @Autowired MockMvc mvc;
    @MockitoBean JdbcTemplate jdbc;

    @Test
    void anonymousBootstrapCreatesHttpOnlyPreAuthCookieAndReturnsTokenOnce() throws Exception {
        when(jdbc.queryForObject(contains("RETURNING attempt_count"), eq(Integer.class), any(Object[].class)))
                .thenReturn(1);
        when(jdbc.update(contains("INSERT INTO pre_auth_session"), any(Object[].class))).thenReturn(1);
        mvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("__Host-MAKERVERSE-PREAUTH="),
                        org.hamcrest.Matchers.containsString("Secure"),
                        org.hamcrest.Matchers.containsString("HttpOnly"),
                        org.hamcrest.Matchers.containsString("SameSite=Lax"))))
                .andExpect(jsonPath("$.csrfToken").value(org.hamcrest.Matchers.matchesPattern("[A-Za-z0-9_-]{43}")));
        verify(jdbc).update(contains("INSERT INTO pre_auth_session"), any(Object[].class));
    }

    @Test
    void unsafePublicAuthRequestRejectsMissingMalformedAndMismatchedOrigins() throws Exception {
        mvc.perform(post("/api/v1/auth/login"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_REJECTED"));
        mvc.perform(post("/api/v1/auth/login").header("Origin", "not an origin"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_REJECTED"));
        mvc.perform(post("/api/v1/auth/login").header("Origin", "https://attacker.example.test"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_REJECTED"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void matchingOriginStillRequiresPreAuthCookieAndCsrfToken() throws Exception {
        mvc.perform(post("/api/v1/auth/login").header("Origin", "https://makerverse.example.test"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void validOriginAndDatabaseBoundCsrfTokenPassTheSecurityFilter() throws Exception {
        String preAuth = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
        String csrf = "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE";
        when(jdbc.queryForObject(contains("SELECT EXISTS"), eq(Boolean.class), any(Object[].class))).thenReturn(true);
        when(jdbc.queryForObject(contains("RETURNING attempt_count"), eq(Integer.class), any(Object[].class)))
                .thenReturn(1);
        when(jdbc.update(contains("DELETE FROM pre_auth_session"), any(Object[].class))).thenReturn(1);

        mvc.perform(post("/api/v1/auth/login")
                        .header("Origin", "https://makerverse.example.test")
                        .header("X-CSRF-TOKEN", csrf)
                        .cookie(new jakarta.servlet.http.Cookie("__Host-MAKERVERSE-PREAUTH", preAuth))
                        .contentType("application/json")
                        .content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verify(jdbc).queryForObject(contains("SELECT EXISTS"), eq(Boolean.class), any(Object[].class));
    }

    @Test
    void malformedCsrfTokenIsRejectedBeforeDatabaseLookup() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .header("Origin", "https://makerverse.example.test")
                        .header("X-CSRF-TOKEN", "malformed")
                        .cookie(new jakarta.servlet.http.Cookie("__Host-MAKERVERSE-PREAUTH",
                                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
        verifyNoInteractions(jdbc);
    }
}
