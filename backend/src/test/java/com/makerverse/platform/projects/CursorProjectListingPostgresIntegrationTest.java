package com.makerverse.platform.projects;

import com.jayway.jsonpath.JsonPath;
import com.makerverse.platform.security.JdbcOpaqueSessionSecurityContextRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AfterAll;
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

import java.sql.DriverManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** PostgreSQL-backed owner-scoped keyset listing, enabled only in the disposable E2E profile. */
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
        "makerverse.security.cursor.enabled=true",
        "makerverse.security.cursor.listing-enabled=true",
        "makerverse.projects.shell-creation-enabled=true",
        "makerverse.projects.detail-enabled=true",
        "makerverse.projects.rename-enabled=true",
        "makerverse.security.cursor.active-key-id=${MAKERVERSE_CURSOR_ACTIVE_KEY_ID}",
        "makerverse.security.cursor.active-key-base64=${MAKERVERSE_TEST_CURSOR_KEY}",
        "makerverse.security.cursor.active-key-created-at=${MAKERVERSE_TEST_CURSOR_KEY_CREATED_AT}",
        "makerverse.database-clock.lineage-id=${MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID}",
        "makerverse.database-clock.authority-epoch=${MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH}"
})
@AutoConfigureMockMvc
class CursorProjectListingPostgresIntegrationTest {
    private static final String PASSWORD = "cursor-listing-integration-password";
    private final UUID ownerId = UUID.randomUUID();
    private final UUID foreignOwnerId = UUID.randomUUID();
    private final List<UUID> projectIds = new ArrayList<>();
    private String email;
    private String foreignEmail;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;

    @BeforeEach
    void seed() throws Exception {
        // This class exercises many authenticated HTTP flows against a shared disposable database.
        // Start each case with isolated fixed-window counters so unrelated integration classes (or
        // earlier cases here) cannot cause a false 429 before the assertions under test run.
        jdbc.update("DELETE FROM rate_limit_bucket");
        email = "cursor-list-" + UUID.randomUUID() + "@example.invalid";
        insertUser(ownerId, email);
        foreignEmail = "cursor-foreign-" + UUID.randomUUID() + "@example.invalid";
        insertUser(foreignOwnerId, foreignEmail);
        insertProject(ownerId, "Alpha", Instant.parse("2026-12-01T00:00:00Z"));
        insertProject(ownerId, "Bravo", Instant.parse("2026-12-02T00:00:00Z"));
        insertProject(ownerId, "Charlie", Instant.parse("2026-12-03T00:00:00Z"));
        insertProject(foreignOwnerId, "Aardvark foreign", Instant.parse("2026-12-04T00:00:00Z"));
    }

    @AfterEach
    void clean() throws Exception {
        try (var c = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                required("MAKERVERSE_TEST_MIGRATOR_PASSWORD"))) {
            try (var receipts = c.prepareStatement("DELETE FROM project_operation_receipt WHERE owner_user_id IN (?,?)")) {
                receipts.setObject(1, ownerId); receipts.setObject(2, foreignOwnerId); receipts.executeUpdate();
            }
            try (var s = c.prepareStatement("DELETE FROM project WHERE owner_user_id IN (?,?)")) {
                s.setObject(1, ownerId); s.setObject(2, foreignOwnerId); s.executeUpdate();
            }
            try (var users = c.prepareStatement("DELETE FROM app_user WHERE id IN (?,?)")) {
                users.setObject(1, ownerId); users.setObject(2, foreignOwnerId); users.executeUpdate();
            }
        }
    }

    @AfterAll
    static void fenceDisposableClockAfterListingSuite() throws Exception {
        try (var c = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                required("MAKERVERSE_TEST_MIGRATOR_PASSWORD")); var reset = c.createStatement()) {
            reset.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
        }
    }

    @Test
    void pagesAreStableOwnerScopedAndContinueWithoutDuplicateRows() throws Exception {
        Session session = login(email);
        var first = mvc.perform(get("/api/v1/projects?sort=name&direction=asc&limit=2").cookie(session.cookie()))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.items.length()").value(2)).andReturn();
        String firstJson = first.getResponse().getContentAsString();
        List<String> pageOne = JsonPath.read(firstJson, "$.items[*].name");
        assertEquals(List.of("Alpha", "Bravo"), pageOne);
        String cursor = JsonPath.read(firstJson, "$.nextCursor");
        var second = mvc.perform(get("/api/v1/projects?sort=name&direction=asc&limit=2&cursor=" + cursor)
                        .cookie(session.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1)).andReturn();
        assertEquals(List.of("Charlie"), JsonPath.read(second.getResponse().getContentAsString(), "$.items[*].name"));
        assertNull(JsonPath.read(second.getResponse().getContentAsString(), "$.nextCursor"));
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM public.project p WHERE p.owner_user_id=?", Integer.class, ownerId));
        assertNotEquals(ownerId, foreignOwnerId);
    }

    @Test
    void rejectsForeignOwnerAndChangedQuerySortOrLimitCursorReuse() throws Exception {
        Session owner = login(email);
        String cursor = JsonPath.read(mvc.perform(get("/api/v1/projects?limit=1").cookie(owner.cookie()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.nextCursor");
        mvc.perform(get("/api/v1/projects?limit=2&cursor=" + cursor).cookie(owner.cookie()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("CURSOR_INVALID"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("/cursor"));
        mvc.perform(get("/api/v1/projects?query=Alpha&limit=1&cursor=" + cursor).cookie(owner.cookie()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/projects?sort=name&limit=1&cursor=" + cursor).cookie(owner.cookie()))
                .andExpect(status().isBadRequest());
        String tampered = cursor.substring(0, cursor.length() - 1) + (cursor.endsWith("A") ? "B" : "A");
        mvc.perform(get("/api/v1/projects?limit=1&cursor=" + tampered).cookie(owner.cookie()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("/cursor"));
        Session foreign = login(foreignEmail);
        mvc.perform(get("/api/v1/projects?limit=1&cursor=" + cursor).cookie(foreign.cookie()))
                .andExpect(status().isBadRequest());
        jdbc.update("UPDATE auth_session SET revoked_at=CURRENT_TIMESTAMP WHERE token_hash=?",
                com.makerverse.platform.security.OpaqueTokenSupport.hashCookie(foreign.cookie().getValue()));
        mvc.perform(get("/api/v1/projects").cookie(foreign.cookie())).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredSessionCannotReadOwnerListing() throws Exception {
        Session session = login(email);
        jdbc.update("UPDATE auth_session SET idle_expires_at=CURRENT_TIMESTAMP - INTERVAL '1 second' WHERE token_hash=?",
                com.makerverse.platform.security.OpaqueTokenSupport.hashCookie(session.cookie().getValue()));
        mvc.perform(get("/api/v1/projects").cookie(session.cookie())).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMalformedDuplicateAndOutOfRangeParametersAndRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/projects?limit=1")).andExpect(status().isUnauthorized());
        Session session = login(email);
        mvc.perform(get("/api/v1/projects?limit=001").cookie(session.cookie())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/projects?limit=101").cookie(session.cookie())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/projects?unknown=x").cookie(session.cookie())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/projects?limit=1&limit=2").cookie(session.cookie())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/projects?cursor=malformed").cookie(session.cookie())).andExpect(status().isBadRequest());
    }

    @Test
    void appliesStudioAndLiteralSubstringFiltersBeforePagination() throws Exception {
        Session session = login(email);
        mvc.perform(get("/api/v1/projects?query=rav&studio=BOOK&sort=name&direction=asc&limit=20").cookie(session.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Bravo"));
        jdbc.update("UPDATE auth_session SET revoked_at=CURRENT_TIMESTAMP WHERE token_hash=?",
                com.makerverse.platform.security.OpaqueTokenSupport.hashCookie(session.cookie().getValue()));
        mvc.perform(get("/api/v1/projects").cookie(session.cookie())).andExpect(status().isUnauthorized());
    }

    @Test
    void listingDoesNotRequireCsrfButExistingUnsafeRoutesStillEnforceOriginAndCsrf() throws Exception {
        Session session = login(email);
        mvc.perform(get("/api/v1/projects").cookie(session.cookie())).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/logout").cookie(session.cookie()).header("Origin", "https://evil.invalid"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_REJECTED"));
        mvc.perform(post("/api/v1/auth/logout").cookie(session.cookie()).header("Origin", "https://auth-test.makerverse.invalid"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
    }

    @Test
    void createsOwnerScopedMetadataOnlyShellAndExactRetryReplaysWithoutStudioRows() throws Exception {
        Session session = login(email);
        UUID operationId = UUID.randomUUID();
        String body = "{\"operationId\":\"" + operationId + "\",\"name\":\"  Cafe\\u0301 shell  \","
                + "\"studio\":\"PAPER\"}";
        String csrf = authenticatedCsrf(session);
        var created = mvc.perform(post("/api/v1/project-shells").cookie(session.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.studio").value("PAPER"))
                .andExpect(jsonPath("$.name").value("Café shell"))
                .andExpect(jsonPath("$.currentVersion").value(0)).andExpect(jsonPath("$.currentRevisionId").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.replayed").value(false)).andReturn();
        UUID createdId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM public.project WHERE id=? AND owner_user_id=?", Integer.class, createdId, ownerId));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM public.project_revision WHERE project_id=?", Integer.class, createdId));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM public.paper_configuration WHERE revision_id IN (SELECT id FROM project_revision WHERE project_id=?)", Integer.class, createdId));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM public.project_operation_receipt WHERE owner_user_id=? AND operation_kind='CREATE' AND operation_id=? AND result_project_id=?", Integer.class, ownerId, operationId, createdId));

        mvc.perform(post("/api/v1/project-shells").cookie(session.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(createdId.toString()))
                .andExpect(jsonPath("$.replayed").value(true));
        mvc.perform(get("/api/v1/projects").param("query", "Café shell").param("studio", "PAPER").cookie(session.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(createdId.toString()))
                .andExpect(jsonPath("$.items[0].name").value("Café shell"))
                .andExpect(jsonPath("$.items[0].currentVersion").value(0))
                .andExpect(jsonPath("$.items[0].currentRevisionId").doesNotExist());
        mvc.perform(get("/api/v1/projects/" + createdId).cookie(session.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lifecycleState").value("NOT_STARTED"))
                .andExpect(jsonPath("$.id").value(createdId.toString()));
        Session foreign = login(foreignEmail);
        mvc.perform(get("/api/v1/projects").param("query", "Café shell").param("studio", "PAPER").cookie(foreign.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void rejectsOwnerSpoofingInvalidFieldsChangedReplayAndMissingAuthentication() throws Exception {
        UUID op = UUID.randomUUID();
        mvc.perform(post("/api/v1/project-shells").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationId\":\"" + op + "\",\"name\":\"Hidden\",\"studio\":\"BOOK\"}"))
                .andExpect(status().isUnauthorized());
        Session session = login(email);
        String csrf = authenticatedCsrf(session);
        String ownerSpoof = "{\"operationId\":\"" + op + "\",\"name\":\"Hidden\",\"studio\":\"BOOK\",\"ownerId\":\"" + foreignOwnerId + "\"}";
        postShell(session, csrf, ownerSpoof).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("/ownerId"));
        postShell(session, csrf, "{\"operationId\":\"" + UUID.randomUUID() + "\",\"name\":\"   \",\"studio\":\"BOOK\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("/name"));
        postShell(session, csrf, "{\"operationId\":\"" + UUID.randomUUID() + "\",\"name\":\"Good\",\"studio\":\"paper\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("/studio"));
        String valid = "{\"operationId\":\"" + op + "\",\"name\":\"First name\",\"studio\":\"BOOK\"}";
        postShell(session, csrf, valid).andExpect(status().isCreated());
        postShell(session, csrf, "{\"operationId\":\"" + op + "\",\"name\":\"Changed name\",\"studio\":\"BOOK\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OPERATION_ID_REUSED"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM public.project WHERE owner_user_id=? AND name='First name'", Integer.class, ownerId));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM public.project WHERE owner_user_id=? AND name='Changed name'", Integer.class, ownerId));
    }

    @Test
    void csrfAndOriginAreRequiredAndRepeatedOperationInParallelCreatesOnlyOneShell() throws Exception {
        Session session = login(email);
        String csrf = authenticatedCsrf(session);
        String noCsrf = "{\"operationId\":\"" + UUID.randomUUID() + "\",\"name\":\"No CSRF\",\"studio\":\"BRICK\"}";
        mvc.perform(post("/api/v1/project-shells").cookie(session.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .contentType(MediaType.APPLICATION_JSON).content(noCsrf))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
        String badOrigin = "{\"operationId\":\"" + UUID.randomUUID() + "\",\"name\":\"Bad origin\",\"studio\":\"BRICK\"}";
        mvc.perform(post("/api/v1/project-shells").cookie(session.cookie())
                        .header("Origin", "https://evil.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON).content(badOrigin))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_REJECTED"));
        UUID operationId = UUID.randomUUID();
        String concurrent = "{\"operationId\":\"" + operationId + "\",\"name\":\"One shell\",\"studio\":\"BRICK\"}";
        // The database advisory identity and receipt uniqueness ensure that a repeated request returns the same shell.
        var first = postShell(session, csrf, concurrent).andExpect(status().isCreated()).andReturn();
        UUID id = UUID.fromString(JsonPath.read(first.getResponse().getContentAsString(), "$.id"));
        postShell(session, csrf, concurrent).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.toString()));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM public.project WHERE owner_user_id=? AND name='One shell'", Integer.class, ownerId));
    }

    @Test
    void projectDetailIsOwnerScopedAndReturnsOnlyMetadataAndLifecycleState() throws Exception {
        Session owner = login(email);
        String ownId = projectIds.getFirst().toString();
        var ownResponse = mvc.perform(get("/api/v1/projects/" + ownId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.id").value(ownId))
                .andExpect(jsonPath("$.name").value("Alpha"))
                .andExpect(jsonPath("$.lifecycleState").value("HAS_SAVED_REVISION"))
                .andExpect(jsonPath("$.metadataVersion").value(1))
                .andReturn();
        @SuppressWarnings("unchecked")
        var keys = ((java.util.Map<String, Object>) new tools.jackson.databind.ObjectMapper()
                .readValue(ownResponse.getResponse().getContentAsString(), java.util.Map.class)).keySet();
        assertEquals(java.util.Set.of("id", "studio", "name", "createdAt", "updatedAt", "lifecycleState", "metadataVersion"), keys);

        Session foreign = login(foreignEmail);
        var foreignResult = mvc.perform(get("/api/v1/projects/" + ownId).cookie(foreign.cookie()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"))
                .andReturn();
        String missingId = UUID.randomUUID().toString();
        var missingResult = mvc.perform(get("/api/v1/projects/" + missingId).cookie(owner.cookie()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"))
                .andReturn();
        assertEquals((String) JsonPath.read(foreignResult.getResponse().getContentAsString(), "$.detail"),
                (String) JsonPath.read(missingResult.getResponse().getContentAsString(), "$.detail"));
        assertEquals((String) JsonPath.read(foreignResult.getResponse().getContentAsString(), "$.title"),
                (String) JsonPath.read(missingResult.getResponse().getContentAsString(), "$.title"));
    }

    @Test
    void projectDetailRequiresLiveSessionAndRejectsClientOwnerParameters() throws Exception {
        mvc.perform(get("/api/v1/projects/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
        Session owner = login(email);
        mvc.perform(get("/api/v1/projects/" + projectIds.getFirst()).param("ownerId", foreignOwnerId.toString())
                        .cookie(owner.cookie()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        jdbc.update("UPDATE auth_session SET idle_expires_at=CURRENT_TIMESTAMP - INTERVAL '1 second' WHERE token_hash=?",
                com.makerverse.platform.security.OpaqueTokenSupport.hashCookie(owner.cookie().getValue()));
        mvc.perform(get("/api/v1/projects/" + projectIds.getFirst()).cookie(owner.cookie()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void projectDetailDoesNotRequireCsrfAndOriginDoesNotChangeReadAuthorization() throws Exception {
        Session owner = login(email);
        mvc.perform(get("/api/v1/projects/" + projectIds.getFirst()).cookie(owner.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/logout").cookie(owner.cookie()).header("Origin", "https://evil.invalid"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_REJECTED"));
    }

    @Test
    void projectRenameIsOwnerScopedOptimisticAndMetadataOnly() throws Exception {
        String projectId = projectIds.getFirst().toString();
        Session owner = login(email);
        String csrf = authenticatedCsrf(owner);
        int revisionsBefore = jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class,
                UUID.fromString(projectId));
        int receiptsBefore = jdbc.queryForObject("SELECT count(*) FROM project_operation_receipt WHERE owner_user_id=?", Integer.class, ownerId);
        long currentVersionBefore = jdbc.queryForObject("SELECT current_version FROM project WHERE id=?", Long.class, UUID.fromString(projectId));
        long metadataVersionBefore = jdbc.queryForObject("SELECT metadata_version FROM project WHERE id=?", Long.class, UUID.fromString(projectId));

        mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedMetadataVersion\":" + metadataVersionBefore + ",\"name\":\"  Renamed project  \"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
        mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                        .header("Origin", "https://evil.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"expectedMetadataVersion\":1,\"name\":\"bad\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ORIGIN_REJECTED"));
        var anonymousBoot = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String anonymousCsrf = JsonPath.read(anonymousBoot.getContentAsString(), "$.csrfToken");
        mvc.perform(patch("/api/v1/projects/" + projectId)
                        .cookie(anonymousBoot.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", anonymousCsrf)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"expectedMetadataVersion\":1,\"name\":\"unauthenticated\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedMetadataVersion\":1,\"name\":\"spoof\",\"ownerId\":\"" + foreignOwnerId + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("/ownerId"));
        mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedMetadataVersion\":\"1\",\"name\":\"bad version\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("/expectedMetadataVersion"));
        mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedMetadataVersion\":1,\"name\":\"   \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("/name"));

        mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedMetadataVersion\":" + metadataVersionBefore + ",\"name\":\"  Renamed project  \"}"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.projectId").value(projectId)).andExpect(jsonPath("$.name").value("Renamed project"))
                .andExpect(jsonPath("$.metadataVersion").value(metadataVersionBefore + 1))
                .andExpect(jsonPath("$.currentVersion").value(currentVersionBefore));

        mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedMetadataVersion\":" + metadataVersionBefore + ",\"name\":\"stale write\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("METADATA_CONFLICT"));

        Session foreign = login(foreignEmail);
        var foreignResult = mvc.perform(patch("/api/v1/projects/" + projectId).cookie(foreign.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", authenticatedCsrf(foreign))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"expectedMetadataVersion\":1,\"name\":\"hidden\"}"))
                .andExpect(status().isNotFound()).andReturn();
        var missingResult = mvc.perform(patch("/api/v1/projects/" + UUID.randomUUID()).cookie(owner.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"expectedMetadataVersion\":1,\"name\":\"hidden\"}"))
                .andExpect(status().isNotFound()).andReturn();
        assertTrue(Objects.equals(JsonPath.read(foreignResult.getResponse().getContentAsString(), "$.detail"),
                JsonPath.read(missingResult.getResponse().getContentAsString(), "$.detail")));
        assertEquals("Renamed project", jdbc.queryForObject("SELECT name FROM project WHERE id=?", String.class, UUID.fromString(projectId)));
        assertEquals(currentVersionBefore, jdbc.queryForObject("SELECT current_version FROM project WHERE id=?", Long.class, UUID.fromString(projectId)));
        assertEquals(revisionsBefore, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class, UUID.fromString(projectId)));
        assertEquals(receiptsBefore, jdbc.queryForObject("SELECT count(*) FROM project_operation_receipt WHERE owner_user_id=?", Integer.class, ownerId));
    }

    @Test
    void projectRenameUsesTheExistingPersistentIdentityRateLimit() throws Exception {
        UUID projectId = projectIds.getFirst();
        Session owner = login(email);
        String csrf = authenticatedCsrf(owner);
        long metadataVersion = jdbc.queryForObject("SELECT metadata_version FROM project WHERE id=?", Long.class, projectId);

        // The limiter uses database-minute windows. Start away from a boundary so
        // this sequence measures one window even when CI starts near the minute.
        double secondsRemaining = jdbc.queryForObject(
                "SELECT 60 - EXTRACT(SECOND FROM clock_timestamp())", Double.class);
        if (secondsRemaining < 15) Thread.sleep((long) Math.ceil(secondsRemaining * 1000) + 100);
        Timestamp window = jdbc.queryForObject("SELECT date_trunc('minute', clock_timestamp())", Timestamp.class);

        for (int attempt = 1; attempt <= 6; attempt++) {
            int expectedStatus = attempt == 1 ? 200 : 409;
            mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                            .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"expectedMetadataVersion\":" + metadataVersion + ",\"name\":\"rename attempt " + attempt + "\"}"))
                    .andExpect(status().is(expectedStatus));
        }
        mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                        .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedMetadataVersion\":" + metadataVersion + ",\"name\":\"over limit\"}"))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("RATE_LIMITED"));
        assertEquals(window, jdbc.queryForObject("SELECT date_trunc('minute', clock_timestamp())", Timestamp.class),
                "Rate-limit assertions must run within one database minute");
        assertEquals(2, jdbc.queryForObject("SELECT metadata_version FROM project WHERE id=?", Long.class, projectId));
        assertEquals(1, jdbc.queryForObject("SELECT current_version FROM project WHERE id=?", Long.class, projectId));
    }

    @Test
    void projectRenameDatabaseFailureRollsBackMetadata() throws Exception {
        UUID projectId = projectIds.getFirst();
        Session owner = login(email);
        String csrf = authenticatedCsrf(owner);
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String function = "reject_project_rename_" + suffix;
        String trigger = "reject_project_rename_tr_" + suffix;
        String nameBefore = jdbc.queryForObject("SELECT name FROM project WHERE id=?", String.class, projectId);
        long metadataVersionBefore = jdbc.queryForObject("SELECT metadata_version FROM project WHERE id=?", Long.class, projectId);
        Timestamp updatedAtBefore = jdbc.queryForObject("SELECT updated_at FROM project WHERE id=?", Timestamp.class, projectId);
        long currentVersionBefore = jdbc.queryForObject("SELECT current_version FROM project WHERE id=?", Long.class, projectId);
        int revisionCountBefore = jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class, projectId);
        int receiptCountBefore = jdbc.queryForObject("SELECT count(*) FROM project_operation_receipt WHERE owner_user_id=?", Integer.class, ownerId);

        try (var c = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                required("MAKERVERSE_TEST_MIGRATOR_PASSWORD")); var statement = c.createStatement()) {
            statement.execute("CREATE FUNCTION " + function + "() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'injected project rename failure' USING ERRCODE='23514'; END $$");
            statement.execute("CREATE TRIGGER " + trigger + " BEFORE UPDATE OF name ON project FOR EACH ROW WHEN (NEW.id = '"
                    + projectId + "'::uuid) EXECUTE FUNCTION " + function + "()");
        }
        try {
            mvc.perform(patch("/api/v1/projects/" + projectId).cookie(owner.cookie())
                            .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"expectedMetadataVersion\":" + metadataVersionBefore + ",\"name\":\"must roll back\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
        } finally {
            try (var c = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                    required("MAKERVERSE_TEST_MIGRATOR_PASSWORD")); var statement = c.createStatement()) {
                statement.execute("DROP TRIGGER IF EXISTS " + trigger + " ON project");
                statement.execute("DROP FUNCTION IF EXISTS " + function + "()");
            }
        }
        assertEquals(nameBefore, jdbc.queryForObject("SELECT name FROM project WHERE id=?", String.class, projectId));
        assertEquals(metadataVersionBefore, jdbc.queryForObject("SELECT metadata_version FROM project WHERE id=?", Long.class, projectId));
        assertEquals(updatedAtBefore, jdbc.queryForObject("SELECT updated_at FROM project WHERE id=?", Timestamp.class, projectId));
        assertEquals(currentVersionBefore, jdbc.queryForObject("SELECT current_version FROM project WHERE id=?", Long.class, projectId));
        assertEquals(revisionCountBefore, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Integer.class, projectId));
        assertEquals(receiptCountBefore, jdbc.queryForObject("SELECT count(*) FROM project_operation_receipt WHERE owner_user_id=?", Integer.class, ownerId));
    }

    private org.springframework.test.web.servlet.ResultActions postShell(Session session, String csrf, String body) throws Exception {
        return mvc.perform(post("/api/v1/project-shells").cookie(session.cookie())
                .header("Origin", "https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN", csrf)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String authenticatedCsrf(Session session) throws Exception {
        return JsonPath.read(mvc.perform(get("/api/v1/auth/csrf").cookie(session.cookie()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.csrfToken");
    }

    private Session login(String accountEmail) throws Exception {
        var boot = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String pre = JsonPath.read(boot.getContentAsString(), "$.csrfToken");
        var response = mvc.perform(post("/api/v1/auth/login").header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", pre).cookie(boot.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + accountEmail + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse();
        return new Session(response.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE));
    }

    private void insertUser(UUID id, String address) {
        jdbc.update("""
                INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                    password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                """, id, address, passwords.encode(PASSWORD));
    }

    private void insertProject(UUID owner, String name, Instant at) throws Exception {
        UUID id = UUID.randomUUID(); UUID revision = UUID.randomUUID(); projectIds.add(id);
        try (var c = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                required("MAKERVERSE_TEST_MIGRATOR_PASSWORD"))) {
            c.setAutoCommit(false);
            try (var p = c.prepareStatement("INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version) VALUES (?,?,'BOOK',?,?,?,1,1)")) {
                p.setObject(1,id);p.setObject(2,owner);p.setString(3,name);p.setTimestamp(4,Timestamp.from(at));p.setTimestamp(5,Timestamp.from(at));p.executeUpdate();
            }
            try (var p = c.prepareStatement("INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,studio_schema_version,derivation_version,created_at,configuration_hash,canonical_profile,canonical_snapshot,profile_snapshots) VALUES (?,?,?,1,'BOOK',1,'BOOK-DIGITAL-1',?,?,'MAKERVERSE-CONFIG-CANON-1',?,'[]'::jsonb)")) {
                p.setObject(1,revision);p.setObject(2,id);p.setObject(3,owner);p.setTimestamp(4,Timestamp.from(at));
                p.setBytes(5,BookRevisionTestFixture.HASH);p.setBytes(6,BookRevisionTestFixture.SNAPSHOT);p.executeUpdate();
            }
            BookRevisionTestFixture.subtype(c, revision);
            c.commit();
        }
    }
    private static String required(String name) { String v=System.getenv(name); if(v==null||v.isBlank())throw new IllegalStateException(name+" is required");return v; }
    private record Session(jakarta.servlet.http.Cookie cookie) { }
}
