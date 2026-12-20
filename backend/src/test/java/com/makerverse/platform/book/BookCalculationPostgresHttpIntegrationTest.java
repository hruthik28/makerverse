package com.makerverse.platform.book;

import com.makerverse.platform.security.JdbcOpaqueSessionSecurityContextRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Real PostgreSQL, session and HTTP boundary for the disposable Book calculation workflow. */
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DISPOSABLE_DATABASES", matches = "true")
@SpringBootTest(properties = {
        "spring.datasource.url=${MAKERVERSE_TEST_DATABASE_URL}",
        "spring.datasource.username=${MAKERVERSE_TEST_DATABASE_USER}",
        "spring.datasource.password=${MAKERVERSE_TEST_DATABASE_PASSWORD}",
        "spring.flyway.enabled=false",
        "spring.profiles.active=makerverse-disposable-e2e",
        "makerverse.security.allowed-origin=https://auth-test.makerverse.invalid",
        "makerverse.security.csrf.active-key-id=integration-v1",
        "makerverse.security.csrf.active-key=${MAKERVERSE_TEST_CSRF_KEY}",
        "makerverse.security.rate-limit.hmac-key=${MAKERVERSE_TEST_RATE_LIMIT_KEY}",
        "makerverse.email.outbox-key-id=integration-outbox-v1",
        "makerverse.email.outbox-key=${MAKERVERSE_TEST_OUTBOX_KEY}",
        "makerverse.book.calculation.enabled=true"
})
@AutoConfigureMockMvc
class BookCalculationPostgresHttpIntegrationTest {
    // Each HTTP integration class gets its own servlet peer address so the
    // intentionally persistent source-rate bucket cannot leak across suites.
    private static final String TEST_SOURCE_ADDRESS = "198.51.100.77";
    private final UUID userId = UUID.randomUUID();
    private final String password = "book-calculation-integration-password";
    private String email;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;

    @BeforeEach
    void insertAccount() {
        email = "book-calc-" + UUID.randomUUID() + "@example.invalid";
        jdbc.update("""
                INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                    password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                """, userId, email, passwords.encode(password));
    }

    @AfterEach
    void deleteAccount() {
        jdbc.update("DELETE FROM app_user WHERE id=?", userId);
    }

    @Test
    void calculationRequiresAuthenticatedSession() throws Exception {
        int projectsBefore = jdbc.queryForObject("SELECT count(*) FROM project", Integer.class);
        mvc.perform(post("/api/v1/book/calculations").with(request -> { request.setRemoteAddr(TEST_SOURCE_ADDRESS); return request; })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequest("SADDLE_STITCH", 32, 16, "0")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        assertEquals(projectsBefore, jdbc.queryForObject("SELECT count(*) FROM project", Integer.class));
    }

    @Test
    void authenticatedCalculationCoversBothBindingsEverySupportedTupleAndFitOutcomes() throws Exception {
        AuthenticatedSession session = login();
        int projectsBefore = jdbc.queryForObject("SELECT count(*) FROM project", Integer.class);
        for (String binding : new String[]{"SADDLE_STITCH", "PAMPHLET_STITCH"}) {
            for (int pages = 8; pages <= 64; pages += 4) {
                for (int capacity = 8; capacity <= 64; capacity += 4) {
                    mvc.perform(calculate(session, validRequest(binding, pages, capacity, "0")))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.design.imposition.bindingType").value(binding))
                            .andExpect(jsonPath("$.design.summary.printedPageCount").value(pages))
                            .andExpect(jsonPath("$.design.summary.signatureCount").value((pages + capacity - 1) / capacity))
                            .andExpect(jsonPath("$.sheetFit.status").value("FITS"));
                }
            }
        }

        mvc.perform(calculate(session, validRequest("PAMPHLET_STITCH", 12, 8, "2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sheetFit.status").value("DOES_NOT_FIT"))
                .andExpect(jsonPath("$.sheetFit.outOfBoundsSlotIds.length()").value(16));
        assertEquals(projectsBefore, jdbc.queryForObject("SELECT count(*) FROM project", Integer.class));
    }

    @Test
    void invalidDimensionReturnsFieldAddressedValidationWithoutEchoingInput() throws Exception {
        AuthenticatedSession session = login();
        String malformed = "1.001-secret-test-value";
        mvc.perform(calculate(session, validRequest("SADDLE_STITCH", 8, 8, "0")
                        .replace("\"trimWidthMm\":\"100\"", "\"trimWidthMm\":\"" + malformed + "\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("/trim/width"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(malformed))));
    }

    private AuthenticatedSession login() throws Exception {
        var bootstrap = mvc.perform(get("/api/v1/auth/csrf")
                        .with(request -> { request.setRemoteAddr(TEST_SOURCE_ADDRESS); return request; }))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        String preAuthToken = com.jayway.jsonpath.JsonPath.read(bootstrap.getContentAsString(), "$.csrfToken");
        var login = mvc.perform(post("/api/v1/auth/login")
                        .with(request -> { request.setRemoteAddr(TEST_SOURCE_ADDRESS); return request; })
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", preAuthToken)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse();
        String csrfToken = com.jayway.jsonpath.JsonPath.read(login.getContentAsString(), "$.csrfToken");
        return new AuthenticatedSession(login.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE), csrfToken);
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder calculate(
            AuthenticatedSession session, String body) {
        return post("/api/v1/book/calculations")
                .with(request -> { request.setRemoteAddr(TEST_SOURCE_ADDRESS); return request; })
                .header("Origin", "https://auth-test.makerverse.invalid")
                .header("X-CSRF-TOKEN", session.csrfToken())
                .cookie(session.cookie()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String validRequest(String binding, int pages, int capacity, String margin) {
        return """
                {"bindingType":"%s","printedPageCount":%d,"signatureCapacity":%d,
                 "trimWidthMm":"100","trimHeightMm":"140","sheetWidthMm":"200","sheetHeightMm":"140",
                 "margins":{"topMm":"%s","rightMm":"%s","bottomMm":"%s","leftMm":"%s"}}
                """.formatted(binding, pages, capacity, margin, margin, margin, margin);
    }

    private record AuthenticatedSession(jakarta.servlet.http.Cookie cookie, String csrfToken) { }
}
