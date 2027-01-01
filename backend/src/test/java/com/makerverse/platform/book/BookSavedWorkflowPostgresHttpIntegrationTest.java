package com.makerverse.platform.book;

import com.makerverse.platform.security.JdbcOpaqueSessionSecurityContextRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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
        "makerverse.book.persistence.enabled=true",
        "makerverse.book.export.enabled=true",
        "makerverse.brick.persistence.enabled=true",
        "makerverse.database-clock.lineage-id=${MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID}",
        "makerverse.database-clock.authority-epoch=${MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH}"
})
@AutoConfigureMockMvc
class BookSavedWorkflowPostgresHttpIntegrationTest {
    private static final String ORIGIN = "https://auth-test.makerverse.invalid";
    private static final String PASSWORD = "book-workflow-test-password";
    private final UUID owner = UUID.randomUUID(), other = UUID.randomUUID();
    private final String email = "book-" + UUID.randomUUID() + "@example.invalid";
    private final String otherEmail = "book-" + UUID.randomUUID() + "@example.invalid";
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;
    @Autowired com.makerverse.platform.brick.BrickProjectPersistence brick;
    @Autowired com.makerverse.platform.projects.BookMutationCoordinator coordinator;
    @Autowired tools.jackson.databind.ObjectMapper mapper;
    @Autowired com.makerverse.platform.brick.BrickCatalogueResolver brickCatalogues;
    @Autowired com.makerverse.identity.PersistentRateLimiter limits;
    @Autowired com.makerverse.platform.security.ClientAddressResolver addresses;

    @BeforeAll static void provisionClock() throws Exception {
        clockFixture(true);
    }

    @AfterAll static void fenceClock() throws Exception {
        clockFixture(false);
    }

    private static void clockFixture(boolean provision) throws Exception {
        String url = System.getenv("MAKERVERSE_TEST_DATABASE_URL");
        String project = System.getenv("MAKERVERSE_E2E_PROJECT");
        if (!"true".equals(System.getenv("MAKERVERSE_TEST_DISPOSABLE_DATABASES"))
                || project == null || !project.matches("makerverse-e2e-[0-9a-f]{32}")
                || url == null || !url.startsWith("jdbc:postgresql://database:5432/makerverse"))
            throw new IllegalStateException("Disposable clock fixture requires the sanctioned database");
        try (var c = java.sql.DriverManager.getConnection(url, "makerverse_migrator",
                System.getenv("MAKERVERSE_TEST_MIGRATOR_PASSWORD")); var s = c.createStatement()) {
            try (var r = s.executeQuery("SELECT current_database()")) {
                if (!r.next() || !"makerverse".equals(r.getString(1))) throw new IllegalStateException("Unexpected database");
            }
            if (provision) {
                try (var p = c.prepareStatement("""
                    UPDATE database_clock_watermark SET lifecycle_state='ACTIVE',lineage_id=?,authority_epoch=?,
                    watermark_at=clock_timestamp(),transition_id=?,provisioning_evidence_ref=?,
                    initialized_at=clock_timestamp(),updated_at=clock_timestamp() WHERE singleton AND lifecycle_state='FENCED'
                    """)) {
                    p.setObject(1, UUID.fromString(System.getenv("MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID")));
                    p.setObject(2, UUID.fromString(System.getenv("MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH")));
                    p.setObject(3, UUID.randomUUID()); p.setString(4, "disposable-book-test:" + UUID.randomUUID());
                    p.executeUpdate();
                }
            } else {
                s.executeUpdate("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
            }
        }
    }

    @BeforeEach void createAccounts() {
        jdbc.update("DELETE FROM rate_limit_bucket");
        account(owner, email);
        account(other, otherEmail);
    }

    private void account(UUID id, String address) {
        jdbc.update("""
            INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
            VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
            """, id, address, passwords.encode(PASSWORD));
    }

    // Recovery evidence is immutable. The disposable database is removed by the test harness.

    @Test void hostedBrickControllerUsesFencedOwnerScopedWrites() throws Exception {
        var controller = new com.makerverse.platform.brick.HostedBrickSavedConfigurationController(
                brick, brickCatalogues, limits, addresses, coordinator, mapper);
        var http = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new BookPersistenceErrors(), new com.makerverse.platform.api.ApiExceptionHandler()).build();
        String config = """
                {"studio":"BRICK","catalogueVersion":1,"placements":[
                {"placementId":"00000000-0000-4000-8000-000000000001","partCode":"unit","color":"red","x":0,"y":0,"z":0,"rotationCode":"0"}],"inventory":[]}
                """;
        String body = "{\"operationId\":\"" + UUID.randomUUID() + "\",\"configuration\":" + config + "}";
        String deadline = deadline();
        var context = org.springframework.security.core.context.SecurityContextHolder.getContext();
        try {
            context.setAuthentication(org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(
                    new com.makerverse.identity.OwnerPrincipal(owner, email), null, java.util.List.of()));
            String created = http.perform(post("/api/v1/brick/saved-configurations").contentType(MediaType.APPLICATION_JSON)
                    .header("Mutation-Not-After", deadline).content(body)).andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            String project = com.jayway.jsonpath.JsonPath.read(created, "$.projectId");
            http.perform(post("/api/v1/brick/saved-configurations").contentType(MediaType.APPLICATION_JSON)
                    .header("Mutation-Not-After", deadline).content(body)).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.projectId").value(project));
            String base = "/api/v1/brick/saved-configurations/" + project;
            String save = "{\"requestId\":\"" + UUID.randomUUID() + "\",\"expectedVersion\":1,\"configuration\":" + config + "}";
            http.perform(post(base + "/revisions").contentType(MediaType.APPLICATION_JSON)
                    .header("Mutation-Not-After", deadline).content(save)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.revisionVersion").value(2));
            http.perform(get(base + "/revisions/1")).andExpect(status().isOk());
            context.setAuthentication(org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(
                    new com.makerverse.identity.OwnerPrincipal(other, otherEmail), null, java.util.List.of()));
            http.perform(get(base + "/revisions/1")).andExpect(status().isNotFound());
            http.perform(post(base + "/revisions").contentType(MediaType.APPLICATION_JSON)
                    .header("Mutation-Not-After", deadline).content(save)).andExpect(status().isNotFound());
        } finally { org.springframework.security.core.context.SecurityContextHolder.clearContext(); }
    }

    @Test void fencedBrickWritesReplayRestoreAndRejectForeignOwners() {
        var mutations = new com.makerverse.platform.brick.FencedBrickMutations(coordinator, brick, mapper);
        var design = new com.makerverse.brick.BrickDesign("test", java.util.List.of(
                new com.makerverse.brick.BrickPlacement("a", "unit", "red", 0, 0, 0, 0)), java.util.Map.of());
        var operation = UUID.randomUUID();
        String deadline = deadline();
        var created = mutations.execute(owner, null, operation, deadline, null, design, 1);
        org.junit.jupiter.api.Assertions.assertEquals(created,
                mutations.execute(owner, null, operation, deadline, null, design, 1));
        var saved = mutations.execute(owner, created.projectId(), UUID.randomUUID(), deadline, 1L, design, 1);
        org.junit.jupiter.api.Assertions.assertEquals(2, saved.version());
        var first = brick.reopen(owner, created.projectId(), 1);
        brick.readCurrentForExport(owner, created.projectId(), saved.revisionId());
        var restored = mutations.execute(owner, created.projectId(), UUID.randomUUID(), deadline, 2L, first.design(), 1);
        org.junit.jupiter.api.Assertions.assertEquals(3, restored.version());
        org.junit.jupiter.api.Assertions.assertEquals(3, brick.history(owner, created.projectId()).revisions().size());
        org.junit.jupiter.api.Assertions.assertThrows(com.makerverse.platform.brick.BrickProjectNotFoundException.class,
                () -> mutations.execute(other, created.projectId(), UUID.randomUUID(), deadline, 3L, design, 1));
        org.junit.jupiter.api.Assertions.assertThrows(com.makerverse.platform.brick.BrickProjectNotFoundException.class,
                () -> brick.readCurrentForExport(other, created.projectId(), restored.revisionId()));
    }

    @Test void bothBindingsSaveReopenAndExportOnlyCurrentOwnedFittingRevision() throws Exception {
        Session session = login(email), foreign = login(otherEmail);
        for (String binding : new String[]{"SADDLE_STITCH", "PAMPHLET_STITCH"}) {
            jdbc.update("DELETE FROM rate_limit_bucket");
            String config = config(binding, "0", "0.25");
            UUID operation = UUID.randomUUID();
            String deadline = deadline();
            String createBody = "{\"operationId\":\"" + operation + "\",\"configuration\":" + config + "}";
            var created = mvc.perform(mutation(auth(post("/api/v1/book/saved-configurations"), session), deadline)
                    .content(createBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.calculation.design.materials.spineWidthMm").value(2.0))
                    .andReturn().getResponse().getContentAsString();
            String project = com.jayway.jsonpath.JsonPath.read(created, "$.projectId");
            String revision = com.jayway.jsonpath.JsonPath.read(created, "$.revisionId");
            mvc.perform(mutation(auth(post("/api/v1/book/saved-configurations"), session), deadline).content(createBody))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.projectId").value(project));
            String base = "/api/v1/book/saved-configurations/" + project;
            String export = "/api/v1/projects/" + project + "/exports";
            mvc.perform(auth(get(base + "/revisions"), session)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.currentVersion").value(1))
                    .andExpect(jsonPath("$.revisions[0].revisionId").value(revision));
            mvc.perform(auth(get(base + "/revisions"), foreign)).andExpect(status().isNotFound());
            mvc.perform(auth(get(base + "/revisions?unexpected=1"), session)).andExpect(status().isBadRequest());
            mvc.perform(auth(get(base + "/revisions/1"), session)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.configuration.bindingType").value(binding));
            mvc.perform(auth(get(base + "/revisions/1"), foreign)).andExpect(status().isNotFound());
            for (String format : new String[]{"PDF", "SVG"}) {
                String body = "{\"revisionId\":\"" + revision + "\",\"format\":\"" + format + "\"}";
                mvc.perform(auth(post(export), session).content(body))
                        .andExpect(status().isOk()).andExpect(header().exists("Content-Disposition"));
                mvc.perform(auth(post(export), foreign).content(body)).andExpect(status().isNotFound());
                mvc.perform(post(export).cookie(session.cookie).header("Origin", ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
            }
            var updated = mvc.perform(mutation(auth(post(base + "/revisions"), session), deadline)
                    .content("{\"requestId\":\"" + UUID.randomUUID() + "\",\"expectedVersion\":1,\"configuration\":" + config(binding, "1", "0.10") + "}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.revisionVersion").value(2))
                    .andReturn().getResponse().getContentAsString();
            String newRevision = com.jayway.jsonpath.JsonPath.read(updated, "$.revisionId");
            mvc.perform(auth(get(base + "/revisions"), session)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.currentVersion").value(2))
                    .andExpect(jsonPath("$.revisions[0].revisionId").value(newRevision))
                    .andExpect(jsonPath("$.revisions[0].current").value(true))
                    .andExpect(jsonPath("$.revisions[1].revisionId").value(revision));
            mvc.perform(mutation(auth(post(base + "/revisions"), session), deadline)
                    .content("{\"requestId\":\"" + UUID.randomUUID() + "\",\"expectedVersion\":1,\"configuration\":" + config + "}"))
                    .andExpect(status().isConflict());
            jdbc.update("DELETE FROM rate_limit_bucket");
            mvc.perform(auth(post(export), session)
                    .content("{\"revisionId\":\"" + revision + "\",\"format\":\"PDF\"}"))
                    .andExpect(status().isConflict());
            mvc.perform(auth(post(export), session)
                    .content("{\"revisionId\":\"" + newRevision + "\",\"format\":\"PDF\"}"))
                    .andExpect(status().isUnprocessableEntity());
        }
    }

    private static String config(String binding, String margin, String thickness) {
        return """
            {"bindingType":"%s","printedPageCount":16,"signatureCapacity":8,
             "trimWidthMm":"100","trimHeightMm":"140","sheetWidthMm":"200","sheetHeightMm":"140",
             "stockThicknessMm":"%s","margins":{"topMm":"%s","rightMm":"%s","bottomMm":"%s","leftMm":"%s"}}
            """.formatted(binding, thickness, margin, margin, margin, margin);
    }

    private Session login(String address) throws Exception {
        var bootstrap = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String token = com.jayway.jsonpath.JsonPath.read(bootstrap.getContentAsString(), "$.csrfToken");
        var response = mvc.perform(post("/api/v1/auth/login").header("Origin", ORIGIN).header("X-CSRF-TOKEN", token)
                .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + address + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse();
        return new Session(response.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE),
                com.jayway.jsonpath.JsonPath.read(response.getContentAsString(), "$.csrfToken"));
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, Session session) {
        return request.cookie(session.cookie).header("Origin", ORIGIN).header("X-CSRF-TOKEN", session.csrf)
                .contentType(MediaType.APPLICATION_JSON);
    }
    private static MockHttpServletRequestBuilder mutation(MockHttpServletRequestBuilder request, String deadline) {
        return request.header("Mutation-Not-After", deadline);
    }
    private static String deadline() {
        return new java.time.format.DateTimeFormatterBuilder().appendInstant(6).toFormatter()
                .format(java.time.Instant.now().plusSeconds(120));
    }
    private record Session(Cookie cookie, String csrf) { }
}
