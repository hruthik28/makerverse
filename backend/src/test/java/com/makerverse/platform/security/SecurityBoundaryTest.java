package com.makerverse.platform.security;

import com.makerverse.identity.OwnerPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/not-used",
        "spring.datasource.username=test",
        "spring.datasource.password=test",
        "spring.flyway.enabled=false",
        "makerverse.security.csrf.active-key-id=security-boundary-v1",
        "makerverse.security.csrf.active-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "makerverse.email.outbox-key-id=security-boundary-outbox-v1",
        "makerverse.email.outbox-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
// These tests change the same Spring-managed JDBC mock.
@Execution(ExecutionMode.SAME_THREAD)
class SecurityBoundaryTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationContext applicationContext;

    @MockitoBean
    private JdbcTemplate jdbc;

    @Test
    void responsesRestrictBrowserExecutionAndReferrerDisclosure() throws Exception {
        mvc.perform(get("/api/v1/health/live"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy",
                        "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
                        + "img-src 'self' data: blob:; connect-src 'self'; object-src 'none'; "
                        + "base-uri 'self'; frame-ancestors 'none'; form-action 'self'"))
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"));
        mvc.perform(get("/api/v1/private"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().string("Referrer-Policy", "same-origin"));
    }

    @Test
    void transportSecurityIsPresentBehindTlsTerminatingIngress() throws Exception {
        mvc.perform(get("/api/v1/health/live").secure(false))
                .andExpect(status().isOk())
                .andExpect(header().string("Strict-Transport-Security", "max-age=31536000"));
        mvc.perform(get("/api/v1/health/live").secure(true))
                .andExpect(status().isOk())
                .andExpect(header().string("Strict-Transport-Security", "max-age=31536000"));
        mvc.perform(get("/api/v1/private").secure(false))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Strict-Transport-Security", "max-age=31536000"));
    }

    @Test
    void healthRemainsPublicButUnknownApiRoutesRequireAuthenticationWithoutServletSessions() throws Exception {
        when(jdbc.queryForObject("select 1", Integer.class)).thenReturn(1);

        mvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie"));

        mvc.perform(get("/api/v1/health/live"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("alive"))
                .andExpect(header().doesNotExist("Set-Cookie"));

        mvc.perform(get("/api/v1/health/ready"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ready"))
                .andExpect(header().doesNotExist("Set-Cookie"));

        mvc.perform(get("/api/v1/private"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(header().doesNotExist("Set-Cookie"));

        mvc.perform(get("/api/v1/private").with(user("reader@example.test")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(header().doesNotExist("Set-Cookie"));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head("/api/v1/health"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void databaseBackedIdentityServiceReplacesGeneratedDevelopmentCredentials() {
        UserDetailsService service = applicationContext.getBean(UserDetailsService.class);
        org.junit.jupiter.api.Assertions.assertEquals(
                "com.makerverse.identity.JdbcAppUserDetailsService", service.getClass().getName());
    }

    @Test
    void validOpaqueSessionCookieRestoresAuthenticationForProtectedRoute() throws Exception {
        when(jdbc.queryForObject(contains("FROM auth_session"), any(RowMapper.class), any(Object[].class)))
                .thenReturn(new OwnerPrincipal(java.util.UUID.fromString("7267c894-593a-4c2e-8919-583472af6d32"),
                        "reader@example.test"));
        when(jdbc.update(contains("UPDATE auth_session"), any(Object[].class))).thenReturn(1);

        mvc.perform(get("/api/v1/private")
                        .cookie(new Cookie("__Host-MAKERSESSION", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void malformedSessionCookieIsRejectedBeforeDatabaseLookup() throws Exception {
        mvc.perform(get("/api/v1/private").cookie(new Cookie("__Host-MAKERSESSION", "not-a-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        verify(jdbc, never()).queryForObject(anyString(), any(RowMapper.class), any(Object[].class));
    }

    @Test
    void unavailableSessionStoreFailsClosedWithoutDisclosingDatabaseDetails() throws Exception {
        when(jdbc.queryForObject(contains("FROM auth_session"), any(RowMapper.class), any(Object[].class)))
                .thenThrow(new DataAccessResourceFailureException("private database diagnostic"));

        mvc.perform(get("/api/v1/private")
                        .cookie(new Cookie("__Host-MAKERSESSION", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SECURITY_CONTROL_UNAVAILABLE"))
                .andExpect(jsonPath("$.detail").value("Authentication cannot be verified right now."))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("private database diagnostic"))))
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void missingOrExpiredSessionRemainsUnauthenticated() throws Exception {
        when(jdbc.queryForObject(contains("FROM auth_session"), any(RowMapper.class), any(Object[].class)))
                .thenThrow(new EmptyResultDataAccessException(1));

        mvc.perform(get("/api/v1/private")
                        .cookie(new Cookie("__Host-MAKERSESSION", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
    }
}
