package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Requires the migrated disposable PostgreSQL test database. */
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DATABASE_URL", matches = ".+")
@ActiveProfiles("local-guest")
@SpringBootTest(properties = {
        "MAKERVERSE_GUEST_ENABLED=true",
        "spring.datasource.url=${MAKERVERSE_TEST_DATABASE_URL}",
        "spring.datasource.username=${MAKERVERSE_TEST_DATABASE_USER}",
        "spring.datasource.password=${MAKERVERSE_TEST_DATABASE_PASSWORD}",
        "spring.flyway.enabled=false",
        "makerverse.security.allowed-origin=http://localhost:8080",
        "makerverse.security.csrf.active-key-id=integration-v1",
        "makerverse.security.csrf.active-key=${MAKERVERSE_TEST_CSRF_KEY}",
        "makerverse.security.rate-limit.hmac-key=${MAKERVERSE_TEST_RATE_LIMIT_KEY}",
        "makerverse.email.outbox-key-id=integration-outbox-v1",
        "makerverse.email.outbox-key=${MAKERVERSE_TEST_OUTBOX_KEY}",
        "makerverse.projects.detail-enabled=true"
})
@AutoConfigureMockMvc
@Transactional
class GuestSessionPostgresHttpIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    private org.springframework.mock.web.MockHttpServletResponse guest() throws Exception {
        var bootstrap = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String csrf = com.jayway.jsonpath.JsonPath.read(bootstrap.getContentAsString(), "$.csrfToken");
        return mvc.perform(post("/api/v1/auth/guest").header("Origin", "http://localhost:8080")
                .header("X-CSRF-TOKEN", csrf).cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.guest").value(true)).andReturn().getResponse();
    }

    @Test
    void guestSessionsAreIsolatedAndExpire() throws Exception {
        mvc.perform(post("/api/v1/auth/guest")).andExpect(status().isForbidden());
        var first = guest();
        var second = guest();
        UUID firstId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(first.getContentAsString(), "$.user.id"));
        UUID secondId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(second.getContentAsString(), "$.user.id"));
        org.junit.jupiter.api.Assertions.assertNotEquals(firstId, secondId);
        var cookie = first.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        mvc.perform(get("/api/v1/auth/session").cookie(cookie))
                .andExpect(status().isOk()).andExpect(jsonPath("$.guest").value(true));
        mvc.perform(get("/api/v1/projects").cookie(second.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE)))
                .andExpect(status().isOk());
        UUID project = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at)
                VALUES (?,?,'BOOK','Private guest project',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """, project, firstId);
        mvc.perform(get("/api/v1/projects/" + project).cookie(second.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE)))
                .andExpect(status().isNotFound());
        jdbc.update("UPDATE app_user SET guest_expires_at=CURRENT_TIMESTAMP WHERE id=?", firstId);
        mvc.perform(get("/api/v1/auth/session").cookie(cookie)).andExpect(status().isUnauthorized());
    }
}
