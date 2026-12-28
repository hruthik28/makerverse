package com.makerverse.platform.projects;

import com.jayway.jsonpath.JsonPath;
import com.makerverse.platform.security.JdbcOpaqueSessionSecurityContextRepository;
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

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Authenticated real-PostgreSQL HTTP coverage for the disposable Paper integration only. */
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DISPOSABLE_DATABASES", matches = "true")
@SpringBootTest(properties = {
        "spring.datasource.url=${MAKERVERSE_TEST_DATABASE_URL}",
        "spring.datasource.username=${MAKERVERSE_TEST_DATABASE_USER}",
        "spring.datasource.password=${MAKERVERSE_TEST_DATABASE_PASSWORD}",
        "spring.flyway.enabled=false",
        "spring.profiles.active=makerverse-disposable-e2e",
        "makerverse.paper.integration.enabled=true",
        "makerverse.book.persistence.enabled=true",
        "makerverse.brick.persistence.enabled=true",
        "makerverse.security.allowed-origin=https://auth-test.makerverse.invalid",
        "makerverse.security.csrf.active-key-id=integration-v1",
        "makerverse.security.csrf.active-key=${MAKERVERSE_TEST_CSRF_KEY}",
        "makerverse.security.rate-limit.hmac-key=${MAKERVERSE_TEST_RATE_LIMIT_KEY}",
        "makerverse.email.outbox-key-id=integration-outbox-v1",
        "makerverse.email.outbox-key=${MAKERVERSE_TEST_OUTBOX_KEY}",
        "makerverse.database-clock.lineage-id=${MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID}",
        "makerverse.database-clock.authority-epoch=${MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH}"
})
@AutoConfigureMockMvc
class PaperProjectHttpPostgresIntegrationTest {
    private static final String PASSWORD = "paper-http-integration-password";
    private static final String ORIGIN = "https://auth-test.makerverse.invalid";
    private static final DateTimeFormatter DEADLINE = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS'Z'")
            .withZone(ZoneOffset.UTC);
    private final UUID ownerId = UUID.randomUUID();
    private final UUID foreignOwnerId = UUID.randomUUID();
    private final UUID lineageId = UUID.fromString(System.getenv("MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID"));
    private final UUID authorityEpoch = UUID.fromString(System.getenv("MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH"));
    private String ownerEmail;
    private String foreignEmail;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;

    @BeforeEach
    void seedAccountsAndIsolatePersistentRateLimits() {
        jdbc.update("DELETE FROM rate_limit_bucket");
        ownerEmail = "paper-http-" + UUID.randomUUID() + "@example.invalid";
        foreignEmail = "paper-http-foreign-" + UUID.randomUUID() + "@example.invalid";
        insertUser(ownerId, ownerEmail);
        insertUser(foreignOwnerId, foreignEmail);
    }

    @Test
    void archiveRetainsRevisionsAndRejectsFurtherWrites() throws Exception {
        Session owner = login(ownerEmail), foreign = login(foreignEmail);
        String csrf = authenticatedCsrf(owner), deadline = deadline();
        var created = mvc.perform(create(owner, UUID.randomUUID(), "Archived project", deadline))
                .andExpect(status().isCreated()).andReturn();
        UUID project = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.project.projectId"));
        mvc.perform(save(owner, project, deadline, saveBody(UUID.randomUUID(), 1, "20"), csrf)).andExpect(status().isOk());
        UUID operation = UUID.randomUUID();
        String body = "{\"operationId\":\"" + operation + "\",\"expectedMetadataVersion\":2,\"confirmed\":true}";
        String path = "/api/v1/studio-workflow/projects/" + project + "/archive";
        for (int i = 0; i < 2; i++) mvc.perform(post(path).cookie(owner.cookie()).header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", csrf).header("Mutation-Not-After", deadline)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(post(path).cookie(foreign.cookie()).header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", authenticatedCsrf(foreign)).header("Mutation-Not-After", deadline)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNotFound());
        mvc.perform(save(owner, project, deadline, saveBody(UUID.randomUUID(), 2, "21"), csrf))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PROJECT_ARCHIVED"));
        mvc.perform(get("/api/v1/paper/projects/" + project + "/revisions/2").cookie(owner.cookie()))
                .andExpect(status().isOk());
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class, project));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM project_archive_receipt WHERE project_id=?", Integer.class, project));
    }

    @Test
    void confirmedTemplateAndRestoreAreAtomicIdempotentAndOwnerScoped() throws Exception {
        Session owner = login(ownerEmail), foreign = login(foreignEmail);
        String csrf = authenticatedCsrf(owner), deadline = deadline();
        var created = mvc.perform(create(owner, UUID.randomUUID(), "Workflow project", deadline))
                .andExpect(status().isCreated()).andReturn();
        UUID project = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.project.projectId"));
        String config = "{\"studio\":\"PAPER\",\"modelFamily\":\"CUBE\",\"dimensions\":{\"unit\":\"mm\",\"parameters\":{\"edge\":\"20\"}}}";
        UUID operation = UUID.randomUUID();
        String apply = "{\"operationId\":\"" + operation + "\",\"projectId\":\"" + project +
                "\",\"expectedVersion\":1,\"templateVersion\":1,\"confirmed\":true,\"configuration\":" + config + "}";
        String endpoint = "/api/v1/studio-templates/PAPER/paper-cube/applications";
        mvc.perform(post(endpoint).cookie(owner.cookie()).header("Origin", ORIGIN).header("X-CSRF-TOKEN", csrf)
                .header("Mutation-Not-After", deadline).contentType(MediaType.APPLICATION_JSON).content(apply))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisionVersion").value(2));
        mvc.perform(post(endpoint).cookie(owner.cookie()).header("Origin", ORIGIN).header("X-CSRF-TOKEN", csrf)
                .header("Mutation-Not-After", deadline).contentType(MediaType.APPLICATION_JSON).content(apply))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisionVersion").value(2));
        mvc.perform(get("/api/v1/studio-template-applications/" + operation).cookie(foreign.cookie()))
                .andExpect(status().isNotFound());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM template_application_receipt WHERE owner_user_id=? AND operation_id=?",
                Integer.class, ownerId, operation));
        UUID restore = UUID.randomUUID();
        String restoreBody = "{\"operationId\":\"" + restore + "\",\"expectedVersion\":2,\"sourceVersion\":2,\"confirmed\":true}";
        String restorePath = "/api/v1/studio-workflow/PAPER/projects/" + project + "/restore";
        for (int i = 0; i < 2; i++) {
            mvc.perform(post(restorePath).cookie(owner.cookie()).header("Origin", ORIGIN).header("X-CSRF-TOKEN", csrf)
                    .header("Mutation-Not-After", deadline).contentType(MediaType.APPLICATION_JSON).content(restoreBody))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3));
        }
        mvc.perform(post(restorePath).cookie(foreign.cookie()).header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", authenticatedCsrf(foreign)).header("Mutation-Not-After", deadline)
                .contentType(MediaType.APPLICATION_JSON).content(restoreBody)).andExpect(status().isNotFound());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM studio_restore_receipt WHERE owner_user_id=? AND operation_id=?",
                Integer.class, ownerId, restore));
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class, project));
    }

    @Test
    void savedPaperRevisionExportsOnlyForItsOwner() throws Exception {
        Session owner = login(ownerEmail);
        Session foreign = login(foreignEmail);
        String csrf = authenticatedCsrf(owner);
        var created = mvc.perform(create(owner, UUID.randomUUID(), "Export project", deadline()))
                .andExpect(status().isCreated()).andReturn();
        UUID project = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.project.projectId"));
        String body = saveBody(UUID.randomUUID(), 1, "20.0").replace("\"edge\":\"20.0\"}}}",
                "\"edge\":\"20.0\"}},\"sheet\":{\"source\":\"CUSTOM\",\"unit\":\"mm\",\"width\":\"297\",\"height\":\"420\",\"orientation\":\"PORTRAIT\",\"margins\":{\"unit\":\"mm\",\"top\":\"10\",\"right\":\"10\",\"bottom\":\"10\",\"left\":\"10\"}},\"copies\":1}");
        mvc.perform(save(owner, project, deadline(), body, csrf))
                .andExpect(status().isOk());
        String path = "/api/v1/paper/projects/" + project + "/revisions/2";
        mvc.perform(get(path).cookie(owner.cookie())).andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));
        mvc.perform(get(path).cookie(foreign.cookie())).andExpect(status().isNotFound());
        mvc.perform(get(path + "/export").param("format", "PDF").cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(header().string("Content-Type", "application/pdf"));
        mvc.perform(get(path + "/export").param("format", "SVG").cookie(foreign.cookie()))
                .andExpect(status().isNotFound());
    }

    @Test
    void paperCreateIsAuthenticatedOwnerScopedAndReturnsExactEmptyInitialDraft() throws Exception {
        mvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON).content(createBody(UUID.randomUUID(), "Unauthenticated"))
                        .header("Mutation-Not-After", deadline()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));

        Session owner = login(ownerEmail);
        var created = mvc.perform(create(owner, UUID.randomUUID(), "  Paper project  ", deadline()))
                .andExpect(status().isCreated()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.project.studio").value("PAPER"))
                .andExpect(jsonPath("$.project.name").value("Paper project"))
                .andExpect(jsonPath("$.project.currentVersion").value(1))
                .andExpect(jsonPath("$.revision.configuration.studio").value("PAPER"))
                .andExpect(jsonPath("$.revision.compatibility.status").value("NOT_EVALUATED"))
                .andExpect(jsonPath("$.revision.derived").doesNotExist()).andReturn();
        UUID projectId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.project.projectId"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM project WHERE id=? AND owner_user_id=? AND studio_type='PAPER'", Integer.class, projectId, ownerId));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=? AND version=1 AND convert_from(canonical_snapshot,'UTF8')::jsonb ->> 'studio'='PAPER' AND convert_from(canonical_snapshot,'UTF8')::jsonb -> 'configuration'='{}'::jsonb", Integer.class, projectId));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM paper_configuration WHERE revision_id=(SELECT id FROM project_revision WHERE project_id=? AND version=1)", Integer.class, projectId));
    }

    @Test
    void createReusesProjectShellNameNormalizationAndCodePointBoundary() throws Exception {
        Session owner = login(ownerEmail);
        String deadline = deadline();
        String boundaryName = "x".repeat(120);
        var accepted = mvc.perform(create(owner, UUID.randomUUID(), boundaryName, deadline))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.project.name").value(boundaryName)).andReturn();
        UUID acceptedId = UUID.fromString(JsonPath.read(accepted.getResponse().getContentAsString(), "$.project.projectId"));
        mvc.perform(create(owner, UUID.randomUUID(), "x".repeat(121), deadline))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(create(owner, UUID.randomUUID(), "e\u0301", deadline))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.project.name").value("é"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM project WHERE id=? AND owner_user_id=? AND name=?",
                Integer.class, acceptedId, ownerId, boundaryName));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM project WHERE owner_user_id=? AND studio_type='PAPER'",
                Integer.class, ownerId));
    }

    @Test
    void createReplayIsCompactAndChangedPayloadConflictsWithoutAnotherRevision() throws Exception {
        Session owner = login(ownerEmail); String csrf = authenticatedCsrf(owner); UUID operation = UUID.randomUUID(); String deadline = deadline();
        var first = mvc.perform(create(owner, operation, "One project", deadline).header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isCreated()).andReturn();
        UUID projectId = UUID.fromString(JsonPath.read(first.getResponse().getContentAsString(), "$.project.projectId"));
        mvc.perform(create(owner, operation, "One project", deadline).header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isOk()).andExpect(jsonPath("$.operationId").value(operation.toString()))
                .andExpect(jsonPath("$.projectId").value(projectId.toString())).andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.project").doesNotExist());
        mvc.perform(create(owner, operation, "Changed project", deadline).header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OPERATION_ID_REUSED"));
        mvc.perform(create(owner, operation, "One project", deadline()).header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OPERATION_ID_REUSED"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM project WHERE owner_user_id=? AND id=?", Integer.class, ownerId, projectId));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class, projectId));
    }

    @Test
    void concurrentExactCreateDeliveryProducesOneProjectAndOneRevision() throws Exception {
        Session owner = login(ownerEmail);
        UUID operation = UUID.randomUUID();
        String deadline = deadline();
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                assertEquals(true, start.await(5, TimeUnit.SECONDS));
                return mvc.perform(create(owner, operation, "Concurrent Paper", deadline)).andReturn().getResponse().getStatus();
            });
            var second = pool.submit(() -> {
                assertEquals(true, start.await(5, TimeUnit.SECONDS));
                return mvc.perform(create(owner, operation, "Concurrent Paper", deadline)).andReturn().getResponse().getStatus();
            });
            start.countDown();
            int a = first.get(20, TimeUnit.SECONDS);
            int b = second.get(20, TimeUnit.SECONDS);
            org.assertj.core.api.Assertions.assertThat(java.util.Set.of(a, b)).containsExactlyInAnyOrder(201, 200);
        }
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM project WHERE owner_user_id=? AND name='Concurrent Paper'", Integer.class, ownerId));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM project_revision r JOIN project p ON p.id=r.project_id WHERE p.owner_user_id=? AND p.name='Concurrent Paper'", Integer.class, ownerId));
    }

    @Test
    void createRejectsOwnerFieldsUnknownFieldsOtherStudiosAndInvalidNames() throws Exception {
        Session owner = login(ownerEmail); String csrf = authenticatedCsrf(owner); String deadline = deadline();
        for (String body : new String[]{
                "{\"operationId\":\"" + UUID.randomUUID() + "\",\"name\":\"x\",\"studio\":\"PAPER\",\"ownerId\":\"" + foreignOwnerId + "\"}",
                "{\"operationId\":\"" + UUID.randomUUID() + "\",\"name\":\"x\",\"studio\":\"BOOK\"}",
                "{\"operationId\":\"" + UUID.randomUUID() + "\",\"name\":\"  \",\"studio\":\"PAPER\"}",
                "{\"operationId\":\"" + UUID.randomUUID() + "\",\"name\":\"x\",\"studio\":\"PAPER\",\"configuration\":{\"studio\":\"PAPER\"}}"}) {
            mvc.perform(post("/api/v1/projects").cookie(owner.cookie()).header("Origin", ORIGIN)
                            .header("X-CSRF-TOKEN", csrf).header("Mutation-Not-After", deadline)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM project WHERE owner_user_id=? AND studio_type='PAPER'", Integer.class, ownerId));
    }

    @Test
    void saveAppendsImmutableRevisionAndExactReplayPrecedesExpectedVersionCheck() throws Exception {
        Session owner = login(ownerEmail); String csrf = authenticatedCsrf(owner); UUID operation = UUID.randomUUID();
        String deadline = deadline();
        var created = mvc.perform(create(owner, operation, "Save target", deadline).header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isCreated()).andReturn();
        UUID projectId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.project.projectId"));
        UUID requestId = UUID.randomUUID(); String body = saveBody(requestId, 1, "25.0");
        var first = mvc.perform(save(owner, projectId, deadline, body, csrf)).andExpect(status().isOk())
                .andExpect(jsonPath("$.replayed").value(false)).andExpect(jsonPath("$.project.currentVersion").value(2))
                .andExpect(jsonPath("$.project.currentRevisionId").exists())
                .andExpect(jsonPath("$.revision.configuration.dimensions.parameters.edge").value("25"))
                .andExpect(jsonPath("$.revision.compatibility.status").value("NOT_EVALUATED"))
                .andExpect(header().string("Cache-Control", "no-store")).andReturn();
        String revisionId = JsonPath.read(first.getResponse().getContentAsString(), "$.revision.revisionId");
        mvc.perform(save(owner, projectId, deadline, body, csrf)).andExpect(status().isOk())
                .andExpect(jsonPath("$.replayed").value(true)).andExpect(jsonPath("$.revisionId").value(revisionId))
                .andExpect(jsonPath("$.savedVersion").value(2)).andExpect(jsonPath("$.project").doesNotExist());
        assertEquals(2, jdbc.queryForObject("SELECT current_version FROM project WHERE id=?", Integer.class, projectId));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class, projectId));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM idempotency_record WHERE user_id=? AND request_id=?", Integer.class, ownerId, requestId));
    }

    @Test
    void saveChangedPayloadAndStaleVersionAreRejectedWithoutHeadAdvance() throws Exception {
        Session owner = login(ownerEmail); String csrf = authenticatedCsrf(owner); String deadline = deadline();
        var created = mvc.perform(create(owner, UUID.randomUUID(), "Conflict target", deadline).header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isCreated()).andReturn();
        UUID projectId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.project.projectId"));
        UUID firstRequest = UUID.randomUUID();
        mvc.perform(save(owner, projectId, deadline, saveBody(firstRequest, 1, "10.0"), csrf)).andExpect(status().isOk());
        mvc.perform(save(owner, projectId, deadline, saveBody(firstRequest, 1, "11.0"), csrf))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        mvc.perform(save(owner, projectId, deadline, saveBody(UUID.randomUUID(), 1, "12.0"), csrf))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"))
                .andExpect(jsonPath("$.currentVersion").value(2)).andExpect(jsonPath("$.currentRevisionId").exists())
                .andExpect(jsonPath("$.currentFingerprint").value(org.hamcrest.Matchers.startsWith("sha256:")));
        assertEquals(2, jdbc.queryForObject("SELECT current_version FROM project WHERE id=?", Integer.class, projectId));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class, projectId));
    }

    @Test
    void competingHttpSavesAgainstOneHeadHaveOneWinnerAndOneConflict() throws Exception {
        Session owner = login(ownerEmail);
        String csrf = authenticatedCsrf(owner);
        String deadline = deadline();
        var created = mvc.perform(create(owner, UUID.randomUUID(), "Concurrent save target", deadline))
                .andExpect(status().isCreated()).andReturn();
        UUID projectId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.project.projectId"));
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                assertEquals(true, start.await(5, TimeUnit.SECONDS));
                return mvc.perform(save(owner, projectId, deadline, saveBody(UUID.randomUUID(), 1, "20.0"), csrf))
                        .andReturn().getResponse().getStatus();
            });
            var second = pool.submit(() -> {
                assertEquals(true, start.await(5, TimeUnit.SECONDS));
                return mvc.perform(save(owner, projectId, deadline, saveBody(UUID.randomUUID(), 1, "30.0"), csrf))
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();
            int a = first.get(20, TimeUnit.SECONDS);
            int b = second.get(20, TimeUnit.SECONDS);
            org.assertj.core.api.Assertions.assertThat(java.util.List.of(a, b).stream().sorted().toList())
                    .containsExactly(200, 409);
        }
        assertEquals(2, jdbc.queryForObject("SELECT current_version FROM project WHERE id=? AND owner_user_id=?", Integer.class, projectId, ownerId));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class, projectId));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM idempotency_record WHERE user_id=? AND resource_id=?", Integer.class, ownerId, projectId));
    }

    @Test
    void ownerIsolationAndCsrfOriginSessionControlsApplyToPaperMutations() throws Exception {
        Session owner = login(ownerEmail); String ownerCsrf = authenticatedCsrf(owner); String deadline = deadline();
        var created = mvc.perform(create(owner, UUID.randomUUID(), "Private Paper", deadline).header("X-CSRF-TOKEN", ownerCsrf))
                .andExpect(status().isCreated()).andReturn();
        UUID projectId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.project.projectId"));

        mvc.perform(post("/api/v1/projects").cookie(owner.cookie()).header("Origin", ORIGIN)
                        .header("Mutation-Not-After", deadline).contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(UUID.randomUUID(), "No CSRF")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
        mvc.perform(post("/api/v1/projects").cookie(owner.cookie()).header("Origin", "https://evil.invalid")
                        .header("X-CSRF-TOKEN", ownerCsrf).header("Mutation-Not-After", deadline)
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(UUID.randomUUID(), "Bad origin")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_REJECTED"));

        Session foreign = login(foreignEmail); String foreignCsrf = authenticatedCsrf(foreign);
        var foreignResult = mvc.perform(save(foreign, projectId, deadline, saveBody(UUID.randomUUID(), 1, "20.0"), foreignCsrf))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND")).andReturn();
        var missingResult = mvc.perform(save(owner, UUID.randomUUID(), deadline, saveBody(UUID.randomUUID(), 1, "20.0"), ownerCsrf))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND")).andReturn();
        assertEquals((String) JsonPath.read(foreignResult.getResponse().getContentAsString(), "$.detail"),
                (String) JsonPath.read(missingResult.getResponse().getContentAsString(), "$.detail"));

        jdbc.update("UPDATE auth_session SET idle_expires_at=CURRENT_TIMESTAMP - INTERVAL '1 second' WHERE token_hash=?",
                com.makerverse.platform.security.OpaqueTokenSupport.hashCookie(owner.cookie().getValue()));
        mvc.perform(save(owner, projectId, deadline, saveBody(UUID.randomUUID(), 1, "21.0"), ownerCsrf))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        assertEquals(1, jdbc.queryForObject("SELECT current_version FROM project WHERE id=?", Integer.class, projectId));
    }

    @Test
    void generatedFacesPanelsAndUnknownSaveFieldsAreRejected() throws Exception {
        Session owner = login(ownerEmail); String csrf = authenticatedCsrf(owner); String deadline = deadline();
        var created = mvc.perform(create(owner, UUID.randomUUID(), "Shape target", deadline).header("X-CSRF-TOKEN", csrf))
                .andExpect(status().isCreated()).andReturn();
        UUID projectId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.project.projectId"));
        String faceBody = saveBody(UUID.randomUUID(), 1, "21.0").replace("\"edge\":\"21.0\"", "\"edge\":\"21.0\",\"faces\":[]");
        mvc.perform(save(owner, projectId, deadline, faceBody, csrf)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        String incompleteBody = saveBody(UUID.randomUUID(), 1, "21.0").replace("\"edge\":\"21.0\"", "\"unrelated\":\"21.0\"");
        mvc.perform(save(owner, projectId, deadline, incompleteBody, csrf)).andExpect(status().isBadRequest());
        assertEquals(1, jdbc.queryForObject("SELECT current_version FROM project WHERE id=?", Integer.class, projectId));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder create(Session session,
            UUID operation, String name, String deadline) {
        return post("/api/v1/projects").cookie(session.cookie()).header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", authenticatedCsrfUnchecked(session)).header("Mutation-Not-After", deadline)
                .contentType(MediaType.APPLICATION_JSON).content(createBody(operation, name));
    }

    private String authenticatedCsrfUnchecked(Session session) {
        try { return authenticatedCsrf(session); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder save(Session session, UUID project,
            String deadline, String body, String csrf) {
        return put("/api/v1/projects/" + project + "/configuration").cookie(session.cookie()).header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", csrf).header("Mutation-Not-After", deadline)
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String createBody(UUID operation, String name) {
        return "{\"operationId\":\"" + operation + "\",\"name\":\"" + name + "\",\"studio\":\"PAPER\"}";
    }

    private String saveBody(UUID requestId, long expectedVersion, String edge) {
        return "{\"requestId\":\"" + requestId + "\",\"expectedVersion\":" + expectedVersion +
                ",\"studioSchemaVersion\":1,\"derivationVersion\":\"PAPER-GEOMETRY-NET-1\",\"configuration\":{"+
                "\"studio\":\"PAPER\",\"modelFamily\":\"CUBE\",\"dimensions\":{"+
                "\"unit\":\"mm\",\"parameters\":{\"edge\":\"" + edge + "\"}}}}";
    }

    private String deadline() { return DEADLINE.format(Instant.now().plusSeconds(240)); }

    private String authenticatedCsrf(Session session) throws Exception {
        return JsonPath.read(mvc.perform(get("/api/v1/auth/csrf").cookie(session.cookie()))
                .andReturn().getResponse().getContentAsString(), "$.csrfToken");
    }

    private Session login(String address) throws Exception {
        var boot = mvc.perform(get("/api/v1/auth/csrf")).andReturn().getResponse();
        String pre = JsonPath.read(boot.getContentAsString(), "$.csrfToken");
        var response = mvc.perform(post("/api/v1/auth/login").header("Origin", ORIGIN)
                        .header("X-CSRF-TOKEN", pre).cookie(boot.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + address +
                                "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getResponse();
        return new Session(response.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE));
    }

    private void insertUser(UUID id, String email) {
        jdbc.update("""
                INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                    password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                """, id, email, passwords.encode(PASSWORD));
    }

    private record Session(jakarta.servlet.http.Cookie cookie) { }
}
