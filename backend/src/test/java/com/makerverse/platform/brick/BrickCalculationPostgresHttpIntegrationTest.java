package com.makerverse.platform.brick;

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
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.ObjectMapper;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.ArrayList;
import java.sql.DriverManager;
import com.makerverse.brick.BrickDesign;
import com.makerverse.brick.BrickPlacement;
import com.makerverse.brick.BrickInventoryKey;
import com.makerverse.brick.BrickInventoryValue;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Real PostgreSQL, session, HTTP and transient export boundary for Brick in the disposable E2E profile. */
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
        "makerverse.brick.calculation.enabled=true",
        "makerverse.brick.persistence.enabled=true",
        "makerverse.brick.history.enabled=true",
        "makerverse.brick.export.enabled=true"
})
@AutoConfigureMockMvc
class BrickCalculationPostgresHttpIntegrationTest {
    private final UUID userId = UUID.randomUUID();
    private final String password = "brick-calculation-integration-password";
    private String email;
    private final java.util.List<UUID> createdProjects = new ArrayList<>();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;
    @Autowired BrickProjectPersistence brickPersistence;
    @Autowired TransactionTemplate transactions;
    @Autowired ObjectMapper mapper;

    @BeforeEach
    void insertAccount() {
        email = "brick-calc-" + UUID.randomUUID() + "@example.invalid";
        jdbc.update("""
                INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                    password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                """, userId, email, passwords.encode(password));
    }

    @AfterEach
    void deleteAccount() {
        try (var migration = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                required("MAKERVERSE_TEST_MIGRATOR_PASSWORD")); var statement = migration.prepareStatement("DELETE FROM project WHERE id=?")) {
            for (UUID project : createdProjects) { statement.setObject(1, project); statement.addBatch(); }
            statement.executeBatch();
        } catch (Exception cleanupFailure) { throw new IllegalStateException("Brick integration cleanup failed", cleanupFailure); }
        jdbc.update("DELETE FROM app_user WHERE id=?", userId);
    }

    @Test
    void calculationsRequireAuthenticatedSession() throws Exception {
        int projectsBefore = projectCount();
        mvc.perform(post("/api/v1/brick/calculations").contentType(MediaType.APPLICATION_JSON).content(request(validPlacements(), "[]")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        assertEquals(projectsBefore, projectCount());
    }

    @Test
    void authenticatedCalculationReturnsDerivedStagesAndDoesNotPersistProjects() throws Exception {
        AuthenticatedSession session = login();
        int projectsBefore = projectCount();
        mvc.perform(postJson(session, "/api/v1/brick/calculations", request(validPlacements(), "[]")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.catalogueRelease").value("T10-GENERIC-CANDIDATE-1"))
                .andExpect(jsonPath("$.status").value("READY"))
                .andExpect(jsonPath("$.stages.length()").value(2))
                .andExpect(jsonPath("$.stages[0].number").value(1))
                .andExpect(jsonPath("$.stages[0].placementIds.length()").value(2))
                .andExpect(jsonPath("$.stages[1].number").value(2))
                .andExpect(jsonPath("$.instructions.steps.length()").value(3));
        assertEquals(projectsBefore, projectCount());
    }

    @Test
    void invalidRotationReturnsFieldErrorAndCollisionReturnsValidationFindings() throws Exception {
        AuthenticatedSession session = login();
        String invalidRotation = validPlacements().replace("\"rotationCode\":\"0\"", "\"rotationCode\":\"45\"");
        mvc.perform(postJson(session, "/api/v1/brick/calculations", request(invalidRotation, "[]")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("/configuration/placements/0/rotationCode"));
        String overlap = placements("""
                {"placementId":"00000000-0000-4000-8000-000000000001","partCode":"unit","color":"red","x":0,"y":0,"z":0,"rotationCode":"0"},
                {"placementId":"00000000-0000-4000-8000-000000000002","partCode":"unit","color":"red","x":0,"y":0,"z":0,"rotationCode":"0"}
                """);
        mvc.perform(postJson(session, "/api/v1/brick/calculations", request(overlap, "[]")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"))
                .andExpect(jsonPath("$.findings[0].code").value("COLLISION"))
                .andExpect(jsonPath("$.instructions.steps.length()").value(0));
    }

    @Test
    void catalogueIsAuthenticatedAndMatchesTheCalculationRelease() throws Exception {
        mvc.perform(get("/api/v1/brick/catalogue")).andExpect(status().isUnauthorized());
        var session = login();
        mvc.perform(get("/api/v1/brick/catalogue").cookie(session.cookie()))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.releaseId").value("T10-GENERIC-CANDIDATE-1"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.parts.length()").value(2))
                .andExpect(jsonPath("$.parts[0].partCode").value("plate2"))
                .andExpect(jsonPath("$.parts[0].sizeX").value(2))
                .andExpect(jsonPath("$.parts[0].rotations.length()").value(2));
    }

    @Test
    void blockedDraftReopensAndCanBeCorrectedWithInventoryAndRotation() throws Exception {
        var owner = login();
        String disconnected = validPlacements().replace("\"x\":1", "\"x\":5");
        String inventory = "[{\"partCode\":\"unit\",\"color\":\"red\",\"availableQuantity\":0}]";
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(disconnected, inventory)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.calculation.status").value("BLOCKED"))
                .andExpect(jsonPath("$.calculation.instructions.steps.length()").value(0))
                .andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        createdProjects.add(projectId);
        mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions/1", projectId).cookie(owner.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calculation.status").value("BLOCKED"))
                .andExpect(jsonPath("$.calculation.findings[0].code").value("DISCONNECTED"))
                .andExpect(jsonPath("$.configuration.placements[1].rotationCode").value("90"));
        mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations/" + projectId + "/revisions",
                        "{\"expectedVersion\":1," + createRequest(validPlacements(), inventory).substring(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calculation.status").value("READY"))
                .andExpect(jsonPath("$.calculation.connected").value(true))
                .andExpect(jsonPath("$.calculation.inventory[0].availableQuantity").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.calculation.inventory[0].missingQuantity").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.calculation.inventory[1].availableQuantity").value(0))
                .andExpect(jsonPath("$.calculation.inventory[1].missingQuantity").value(2));
    }

    @Test
    void csvAndPdfExportsUseAuthenticatedTransientCalculation() throws Exception {
        AuthenticatedSession session = login();
        int projectsBefore = projectCount();
        mvc.perform(postJson(session, "/api/v1/brick/calculations/csv",
                        request(validPlacements(), "[{\"partCode\":\"unit\",\"color\":\"red\",\"availableQuantity\":0}]")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=brick-parts.csv"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "unit,Synthetic catalogue part unit,red,2,0,2")));
        byte[] pdf = mvc.perform(postJson(session, "/api/v1/brick/calculations/pdf", request(validPlacements(), "[]")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertTrue(new String(pdf, 0, 8, java.nio.charset.StandardCharsets.US_ASCII).startsWith("%PDF-1.4"));
        assertEquals(projectsBefore, projectCount());
    }

    @Test
    void explicitSaveCreatesOwnerScopedRevisionAndReopensExactCatalogueRelease() throws Exception {
        AuthenticatedSession owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.configuration.catalogueVersion").value(1))
                .andExpect(jsonPath("$.configuration.catalogueRelease").value("T10-GENERIC-CANDIDATE-1"))
                .andExpect(jsonPath("$.revisionVersion").value(1)).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        String expectedRevisionId = com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.revisionId");
        createdProjects.add(projectId);
        mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions/1", projectId)
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .cookie(owner.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configuration.catalogueRelease").value("T10-GENERIC-CANDIDATE-1"))
                .andExpect(jsonPath("$.calculation.catalogueRelease").value("T10-GENERIC-CANDIDATE-1"))
                .andExpect(jsonPath("$.revisionId").value((Object) expectedRevisionId));

        UUID foreignUser = UUID.randomUUID();
        String foreignEmail = "brick-owner-" + UUID.randomUUID() + "@example.invalid";
        String foreignPassword = "brick-other-owner-integration-password";
        jdbc.update("""
                INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                    password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                """, foreignUser, foreignEmail, passwords.encode(foreignPassword));
        AuthenticatedSession foreign = login(foreignEmail, foreignPassword);
        mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions/1", projectId)
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .cookie(foreign.cookie()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        jdbc.update("DELETE FROM app_user WHERE id=?", foreignUser);
    }

    @Test
    void savedRevisionConflictIsOptimisticAndUnavailableOrCorruptCatalogueFailsClosed() throws Exception {
        AuthenticatedSession owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        createdProjects.add(projectId);
        mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations/" + projectId + "/revisions",
                        "{\"expectedVersion\":1," + createRequest(validPlacements(), "[]").substring(1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisionVersion").value(2));
        mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations/" + projectId + "/revisions",
                        "{\"expectedVersion\":1," + createRequest(validPlacements(), "[]").substring(1)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVISION_CONFLICT"));

        BrickCatalogueResolver missing = (releaseId, version) -> { throw new BrickCatalogueReleaseException(); };
        var unavailable = new BrickProjectPersistence(jdbc, transactions, missing, mapper);
        assertThrows(BrickCatalogueReleaseException.class, () -> unavailable.reopen(userId, projectId, 1));
        var corruptRelease = new com.makerverse.brick.BrickCatalogueRelease(1,
                com.makerverse.brick.BrickCatalogueRelease.T10_CANDIDATE_1,
                java.util.Map.of("unit", new com.makerverse.brick.BrickPart("unit", 2, 1, 1,
                        java.util.Set.of("red", "blue"), java.util.Set.of(0,90,180,270), "stud")));
        BrickCatalogueResolver corrupt = (releaseId, version) -> corruptRelease;
        var corrupted = new BrickProjectPersistence(jdbc, transactions, corrupt, mapper);
        assertThrows(BrickCatalogueReleaseException.class, () -> corrupted.reopen(userId, projectId, 1));
        assertEquals(2, jdbc.queryForObject("SELECT current_version FROM project WHERE id=? AND owner_user_id=?", Long.class, projectId, userId));
    }

    @Test
    void brickRevisionHistoryReturnsOrderedIntegrityCheckedMetadataOnly() throws Exception {
        AuthenticatedSession owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        createdProjects.add(projectId);
        mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations/" + projectId + "/revisions",
                        "{\"expectedVersion\":1," + createRequest(validPlacements(), "[]").substring(1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisionVersion").value(2));

        var response = mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions", projectId)
                        .cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.currentVersion").value(2))
                .andExpect(jsonPath("$.revisions.length()").value(2))
                .andExpect(jsonPath("$.revisions[0].version").value(2))
                .andExpect(jsonPath("$.revisions[0].current").value(true))
                .andExpect(jsonPath("$.revisions[1].version").value(1))
                .andExpect(jsonPath("$.revisions[1].current").value(false))
                .andExpect(jsonPath("$.revisions[0].catalogueReleaseId").value("T10-GENERIC-CANDIDATE-1"))
                .andExpect(jsonPath("$.revisions[0].catalogueVersion").value(1))
                .andExpect(jsonPath("$.revisions[0].catalogueDigest").value(org.hamcrest.Matchers.matchesRegex("[0-9a-f]{64}")))
                .andExpect(jsonPath("$.revisions[0].configuration").doesNotExist())
                .andExpect(jsonPath("$.revisions[0].snapshot").doesNotExist())
                .andReturn().getResponse();
        java.util.Map<String, Object> envelope = mapper.readValue(response.getContentAsString(), java.util.Map.class);
        assertEquals(java.util.Set.of("projectId", "currentVersion", "revisions"), envelope.keySet());
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> revision = ((java.util.List<java.util.Map<String, Object>>) envelope.get("revisions")).get(0);
        assertEquals(java.util.Set.of("revisionId", "version", "createdAt", "catalogueReleaseId", "catalogueVersion",
                "catalogueDigest", "current"), revision.keySet());
        byte[] persistedDigest = jdbc.queryForObject("SELECT catalogue_sha256 FROM brick_configuration WHERE revision_id=?",
                byte[].class, UUID.fromString((String) revision.get("revisionId")));
        assertEquals(java.util.HexFormat.of().formatHex(persistedDigest), revision.get("catalogueDigest"));
    }

    @Test
    void explicitlySelectedHistoricalRevisionReadsExactSnapshotWithoutMutationOrCurrentFallback() throws Exception {
        AuthenticatedSession owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        createdProjects.add(projectId);
        String revisionOneId = com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.revisionId");
        mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations/" + projectId + "/revisions",
                        "{\"expectedVersion\":1," + createRequest(validPlacements(),
                                "[{\"partCode\":\"unit\",\"color\":\"red\",\"availableQuantity\":4}]").substring(1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisionVersion").value(2));

        long revisionsBefore = jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Long.class, projectId);
        long subtypesBefore = jdbc.queryForObject("SELECT count(*) FROM brick_configuration c JOIN project_revision r ON r.id=c.revision_id WHERE r.project_id=?", Long.class, projectId);
        long receiptsBefore = jdbc.queryForObject("SELECT count(*) FROM project_operation_receipt WHERE owner_user_id=? AND result_project_id=?",
                Long.class, userId, projectId);
        var stateBefore = jdbc.queryForMap("SELECT current_version, updated_at FROM project WHERE id=? AND owner_user_id=?", projectId, userId);

        mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions/1", projectId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.revisionId").value(revisionOneId))
                .andExpect(jsonPath("$.revisionVersion").value(1)).andExpect(jsonPath("$.currentVersion").value(2))
                .andExpect(jsonPath("$.current").value(false)).andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.catalogueDigest").value(org.hamcrest.Matchers.matchesRegex("[0-9a-f]{64}")))
                .andExpect(jsonPath("$.configuration.inventory.length()").value(0))
                .andExpect(jsonPath("$.configuration.catalogueRelease").value("T10-GENERIC-CANDIDATE-1"))
                .andExpect(jsonPath("$.calculation.catalogueRelease").value("T10-GENERIC-CANDIDATE-1"));
        mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions/2", projectId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisionVersion").value(2))
                .andExpect(jsonPath("$.currentVersion").value(2)).andExpect(jsonPath("$.current").value(true))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.catalogueDigest").value(org.hamcrest.Matchers.matchesRegex("[0-9a-f]{64}")))
                .andExpect(jsonPath("$.configuration.inventory.length()").value(1));
        String missingRevision = mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions/99", projectId).cookie(owner.cookie()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andReturn().getResponse().getContentAsString();

        UUID foreignUser = UUID.randomUUID();
        String foreignEmail = "br-exact-" + UUID.randomUUID() + "@example.invalid";
        String foreignPassword = "brick-exact-revision-foreign-password";
        jdbc.update("""
                INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                    password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                """, foreignUser, foreignEmail, passwords.encode(foreignPassword));
        try {
            AuthenticatedSession foreign = login(foreignEmail, foreignPassword);
            String foreignRevision = mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions/1", projectId)
                            .cookie(foreign.cookie()))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"))
                    .andReturn().getResponse().getContentAsString();
            String missingDetail = com.jayway.jsonpath.JsonPath.read(missingRevision, "$.detail");
            String foreignDetail = com.jayway.jsonpath.JsonPath.read(foreignRevision, "$.detail");
            assertEquals(missingDetail, foreignDetail);
        } finally {
            jdbc.update("DELETE FROM app_user WHERE id=?", foreignUser);
        }

        assertEquals(revisionsBefore, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Long.class, projectId));
        assertEquals(subtypesBefore, jdbc.queryForObject("SELECT count(*) FROM brick_configuration c JOIN project_revision r ON r.id=c.revision_id WHERE r.project_id=?", Long.class, projectId));
        assertEquals(receiptsBefore, jdbc.queryForObject("SELECT count(*) FROM project_operation_receipt WHERE owner_user_id=? AND result_project_id=?",
                Long.class, userId, projectId));
        var stateAfter = jdbc.queryForMap("SELECT current_version, updated_at FROM project WHERE id=? AND owner_user_id=?", projectId, userId);
        assertEquals(stateBefore, stateAfter);
    }

    @Test
    void brickRevisionHistoryMasksForeignAndMissingProjectsAndRejectsClientOwnerInput() throws Exception {
        AuthenticatedSession owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        createdProjects.add(projectId);
        String path = "/api/v1/brick/saved-configurations/" + projectId + "/revisions";

        mvc.perform(get(path).cookie(owner.cookie()).param("ownerId", userId.toString()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(get(path)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));

        UUID foreignUser = UUID.randomUUID();
        String foreignEmail = "brick-history-foreign-" + UUID.randomUUID() + "@example.invalid";
        String foreignPassword = "brick-history-foreign-owner-password";
        jdbc.update("""
                INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                    password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                """, foreignUser, foreignEmail, passwords.encode(foreignPassword));
        try {
            AuthenticatedSession foreign = login(foreignEmail, foreignPassword);
            var foreignRead = mvc.perform(get(path).cookie(foreign.cookie()))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"))
                    .andReturn().getResponse().getContentAsString();
            var absentRead = mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions", UUID.randomUUID())
                            .cookie(owner.cookie()))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"))
                    .andReturn().getResponse().getContentAsString();
            String absentDetail = com.jayway.jsonpath.JsonPath.read(absentRead, "$.detail");
            String foreignDetail = com.jayway.jsonpath.JsonPath.read(foreignRead, "$.detail");
            assertEquals(absentDetail, foreignDetail);
        } finally {
            jdbc.update("DELETE FROM app_user WHERE id=?", foreignUser);
        }
    }

    @Test
    void brickRevisionHistoryRequiresLiveSessionAndUnsafeBrickMutationStillRequiresCsrfAndOrigin() throws Exception {
        AuthenticatedSession owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        createdProjects.add(projectId);
        String historyPath = "/api/v1/brick/saved-configurations/" + projectId + "/revisions";
        String reopenPath = historyPath + "/1";
        mvc.perform(get(historyPath).cookie(owner.cookie()).header("Origin", "https://untrusted.example"))
                .andExpect(status().isOk()); // Safe reads do not require mutation CSRF/Origin proof.
        mvc.perform(get(reopenPath).cookie(owner.cookie()).header("Origin", "https://untrusted.example"))
                .andExpect(status().isOk()); // Exact historical reopen is also a read-only GET.
        mvc.perform(get(reopenPath)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        mvc.perform(post("/api/v1/brick/saved-configurations/" + projectId + "/revisions")
                        .cookie(owner.cookie()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedVersion\":1," + createRequest(validPlacements(), "[]").substring(1)))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/auth/logout").cookie(owner.cookie()).header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", owner.csrfToken()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNoContent());
        mvc.perform(get(historyPath).cookie(owner.cookie()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        mvc.perform(get(reopenPath).cookie(owner.cookie()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
    }

    @Test
    void brickRevisionHistoryFailsClosedWhenStoredRevisionIntegrityIsTampered() throws Exception {
        AuthenticatedSession owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        createdProjects.add(projectId);
        UUID revisionId = jdbc.queryForObject("SELECT id FROM project_revision WHERE project_id=? AND version=1",
                UUID.class, projectId);
        try (var migration = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                required("MAKERVERSE_TEST_MIGRATOR_PASSWORD"));
             var statement = migration.prepareStatement("UPDATE brick_configuration SET canonical_configuration=? WHERE revision_id=?")) {
            statement.setBytes(1, "{\\\"tampered\\\":true}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            statement.setObject(2, revisionId);
            assertEquals(1, statement.executeUpdate());
        }
        mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions", projectId).cookie(owner.cookie()))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("REVISION_INTEGRITY_FAILURE"));
        mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions/1", projectId).cookie(owner.cookie()))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("REVISION_INTEGRITY_FAILURE"));
    }

    @Test
    void currentAndStaleExportsCompareVersionsByValueAboveLongCache() throws Exception {
        clearExportRateLimitBuckets();
        var owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        UUID first = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.revisionId"));
        createdProjects.add(projectId);
        var saved = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations/" + projectId + "/revisions",
                        "{\"expectedVersion\":1," + createRequest(validPlacements(), "[]").substring(1)))
                .andExpect(status().isOk()).andReturn().getResponse();
        UUID second = UUID.fromString(com.jayway.jsonpath.JsonPath.read(saved.getContentAsString(), "$.revisionId"));

        // Seed high revision numbers in the disposable database without generating 126 extra revisions.
        try (var migration = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                required("MAKERVERSE_TEST_MIGRATOR_PASSWORD"))) {
            migration.setAutoCommit(false);
            try (var revisions = migration.prepareStatement("UPDATE project_revision SET version=? WHERE id=? AND project_id=?");
                 var project = migration.prepareStatement("UPDATE project SET current_version=? WHERE id=? AND owner_user_id=?")) {
                revisions.setLong(1, 127); revisions.setObject(2, first); revisions.setObject(3, projectId);
                assertEquals(1, revisions.executeUpdate());
                revisions.setLong(1, 128); revisions.setObject(2, second);
                assertEquals(1, revisions.executeUpdate());
                project.setLong(1, 128); project.setObject(2, projectId); project.setObject(3, userId);
                assertEquals(1, project.executeUpdate());
                migration.commit();
            } catch (Exception | AssertionError failure) {
                migration.rollback();
                throw failure;
            }
        }
        String path = "/api/v1/projects/" + projectId + "/exports";
        mvc.perform(postJson(owner, path, exportRequest(second.toString(), "CSV")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"makerverse-brick-" + projectId + "-r128.csv\""));
        mvc.perform(postJson(owner, path, exportRequest(first.toString(), "CSV")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EXPORT_REVISION_STALE"))
                .andExpect(jsonPath("$.currentVersion").value(128));
    }

    @Test
    void savedRevisionExportRequiresExactCurrentRevisionAndIsReadOnlyAndOwnerScoped() throws Exception {
        clearExportRateLimitBuckets();
        AuthenticatedSession owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        String revisionOne = com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.revisionId");
        createdProjects.add(projectId);
        String exportPath = "/api/v1/projects/" + projectId + "/exports";

        long revisionsBefore = jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Long.class, projectId);
        long receiptsBefore = jdbc.queryForObject("SELECT count(*) FROM project_operation_receipt WHERE owner_user_id=? AND result_project_id=?",
                Long.class, userId, projectId);
        var csv = mvc.perform(postJson(owner, exportPath, exportRequest(revisionOne, "CSV")))
                .andExpect(status().isOk()).andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"makerverse-brick-" + projectId + "-r1.csv\""))
                .andReturn().getResponse().getContentAsByteArray();
        String csvText = new String(csv, java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(csvText.contains("# projectId: " + projectId));
        assertTrue(csvText.contains("# revisionId: " + revisionOne));
        assertTrue(csvText.contains("# revisionVersion: 1"));
        assertTrue(csvText.contains("# catalogueDigest: a92be8d6d1f3d958249cd5aaeb1083d14e11e201e5478b2a5180af7b8f069b11"));
        assertTrue(csvText.contains("partId,description,color,requiredQuantity,availableQuantity,missingQuantity\r\n"));
        assertArrayEquals(csv, mvc.perform(postJson(owner, exportPath, exportRequest(revisionOne, "CSV")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());

        byte[] pdf = mvc.perform(postJson(owner, exportPath, exportRequest(revisionOne, "PDF")))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        String pdfText = new String(pdf, java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(pdfText.contains("Project ID: " + projectId));
        assertTrue(pdfText.contains("Revision ID: " + revisionOne));
        assertTrue(pdfText.contains("Revision version: 1"));
        assertTrue(pdfText.contains("Catalogue release ID: T10-GENERIC-CANDIDATE-1"));
        assertTrue(pdfText.contains("Catalogue digest: a92be8d6d1f3d958249cd5aaeb1083d14e11e201e5478b2a5180af7b8f069b11"));

        mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations/" + projectId + "/revisions",
                        "{\"expectedVersion\":1," + createRequest(validPlacements(), "[]").substring(1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisionVersion").value(2));
        var beforeExportsState = jdbc.queryForMap("SELECT current_version, updated_at FROM project WHERE id=? AND owner_user_id=?", projectId, userId);
        long revisionsBeforeCurrentExport = jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Long.class, projectId);
        long receiptsBeforeCurrentExport = jdbc.queryForObject("SELECT count(*) FROM project_operation_receipt WHERE owner_user_id=? AND result_project_id=?",
                Long.class, userId, projectId);
        mvc.perform(postJson(owner, exportPath, exportRequest(revisionOne, "PDF")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EXPORT_REVISION_STALE"))
                .andExpect(jsonPath("$.currentVersion").value(2));
        var current = mvc.perform(get("/api/v1/brick/saved-configurations/{projectId}/revisions", projectId).cookie(owner.cookie()))
                .andExpect(status().isOk()).andReturn().getResponse();
        String revisionTwo = com.jayway.jsonpath.JsonPath.read(current.getContentAsString(), "$.revisions[0].revisionId");
        mvc.perform(postJson(owner, exportPath, exportRequest(revisionTwo, "CSV")))
                .andExpect(status().isOk());

        mvc.perform(post(exportPath).cookie(owner.cookie()).contentType(MediaType.APPLICATION_JSON)
                        .content(exportRequest(revisionTwo, "CSV")))
                .andExpect(status().isForbidden());
        mvc.perform(post(exportPath).cookie(owner.cookie()).header("Origin", "https://untrusted.example")
                        .header("X-CSRF-TOKEN", owner.csrfToken()).contentType(MediaType.APPLICATION_JSON)
                        .content(exportRequest(revisionTwo, "CSV")))
                .andExpect(status().isForbidden());
        mvc.perform(post(exportPath).contentType(MediaType.APPLICATION_JSON).content(exportRequest(revisionTwo, "CSV")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));

        mvc.perform(postJson(owner, exportPath, "{\"revisionId\":\"" + revisionTwo + "\",\"format\":\"CSV\",\"ownerId\":\"" + userId + "\"}"))
                .andExpect(status().isBadRequest());
        clearExportRateLimitBuckets();
        mvc.perform(postJson(owner, exportPath, "{\"revisionId\":\"" + revisionTwo + "\",\"revisionId\":\"" + revisionTwo + "\",\"format\":\"CSV\"}"))
                .andExpect(status().isBadRequest());
        clearExportRateLimitBuckets();
        mvc.perform(postJson(owner, exportPath, exportRequest(revisionTwo, "SVG")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("FORMAT_NOT_SUPPORTED"));

        UUID foreignUser = UUID.randomUUID();
        String foreignEmail = "brick-export-foreign-" + UUID.randomUUID() + "@example.invalid";
        String foreignPassword = "brick-export-foreign-password";
        jdbc.update("""
                INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                    password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                """, foreignUser, foreignEmail, passwords.encode(foreignPassword));
        try {
            AuthenticatedSession foreign = login(foreignEmail, foreignPassword);
            String foreignDetail = mvc.perform(postJson(foreign, exportPath, exportRequest(revisionTwo, "CSV")))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"))
                    .andReturn().getResponse().getContentAsString();
            String missingDetail = mvc.perform(postJson(owner, "/api/v1/projects/" + UUID.randomUUID() + "/exports",
                            exportRequest(revisionTwo, "CSV")))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"))
                    .andReturn().getResponse().getContentAsString();
            String missingSafeDetail = com.jayway.jsonpath.JsonPath.read(missingDetail, "$.detail");
            String foreignSafeDetail = com.jayway.jsonpath.JsonPath.read(foreignDetail, "$.detail");
            assertEquals(missingSafeDetail, foreignSafeDetail);
        } finally { jdbc.update("DELETE FROM app_user WHERE id=?", foreignUser); }

        assertEquals(revisionsBefore + 1, revisionsBeforeCurrentExport);
        assertEquals(receiptsBefore, receiptsBeforeCurrentExport,
                "Brick save/export does not create Paper operation receipts; export must leave receipt rows unchanged");
        assertEquals(revisionsBeforeCurrentExport, jdbc.queryForObject("SELECT count(*) FROM project_revision WHERE project_id=?", Long.class, projectId));
        assertEquals(receiptsBeforeCurrentExport, jdbc.queryForObject("SELECT count(*) FROM project_operation_receipt WHERE owner_user_id=? AND result_project_id=?",
                Long.class, userId, projectId));
        var stateAfter = jdbc.queryForMap("SELECT current_version, updated_at FROM project WHERE id=? AND owner_user_id=?", projectId, userId);
        assertEquals(2L, ((Number) stateAfter.get("current_version")).longValue());
        assertEquals(beforeExportsState, stateAfter);
    }

    @Test
    void corruptSavedSnapshotReturnsProblemWithoutDownloadHeaders() throws Exception {
        AuthenticatedSession owner = login();
        var created = mvc.perform(postJson(owner, "/api/v1/brick/saved-configurations", createRequest(validPlacements(), "[]")))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID projectId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.projectId"));
        String revisionId = com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.revisionId");
        createdProjects.add(projectId);
        UUID persistedRevision = UUID.fromString(revisionId);
        try (var migration = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                required("MAKERVERSE_TEST_MIGRATOR_PASSWORD"));
             var statement = migration.prepareStatement("UPDATE project_revision SET configuration_hash=? WHERE id=?")) {
            statement.setBytes(1, new byte[32]);
            statement.setObject(2, persistedRevision);
            assertEquals(1, statement.executeUpdate());
        }
        var failure = mvc.perform(postJson(owner, "/api/v1/projects/" + projectId + "/exports", exportRequest(revisionId, "PDF")))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("REVISION_INTEGRITY_FAILURE"))
                .andReturn().getResponse();
        assertTrue(failure.getContentAsByteArray().length > 0, "the safe RFC 9457 problem is returned instead of a partial artifact");
        assertNull(failure.getHeader("Content-Disposition"));
    }

    private int projectCount() { return jdbc.queryForObject("SELECT count(*) FROM project", Integer.class); }

    /** Isolate request-validation assertions from the persistent limiter's intended six-per-minute identity cap. */
    private void clearExportRateLimitBuckets() throws Exception {
        try (var migration = DriverManager.getConnection(required("MAKERVERSE_TEST_DATABASE_URL"), "makerverse_migrator",
                required("MAKERVERSE_TEST_MIGRATOR_PASSWORD"));
             var statement = migration.prepareStatement("DELETE FROM rate_limit_bucket WHERE scope IN (?, ?, ?)")) {
            statement.setString(1, "studio:brick:export:global");
            statement.setString(2, "studio:brick:export:source");
            statement.setString(3, "studio:brick:export:identity");
            statement.executeUpdate();
        }
    }

    private AuthenticatedSession login() throws Exception { return login(email, password); }

    private AuthenticatedSession login(String accountEmail, String accountPassword) throws Exception {
        var bootstrap = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String preAuthToken = com.jayway.jsonpath.JsonPath.read(bootstrap.getContentAsString(), "$.csrfToken");
        var response = mvc.perform(post("/api/v1/auth/login")
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", preAuthToken).cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + accountEmail + "\",\"password\":\"" + accountPassword + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse();
        String csrfToken = com.jayway.jsonpath.JsonPath.read(response.getContentAsString(), "$.csrfToken");
        return new AuthenticatedSession(response.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE), csrfToken);
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder postJson(
            AuthenticatedSession session, String path, String body) {
        return post(path).header("Origin", "https://auth-test.makerverse.invalid")
                .header("X-CSRF-TOKEN", session.csrfToken()).cookie(session.cookie())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String request(String placements, String inventory) {
        return "{\"configuration\":{\"studio\":\"BRICK\",\"catalogueVersion\":1,\"placements\":["
                + placements + "],\"inventory\":" + inventory + "}}";
    }

    private static String exportRequest(String revisionId, String format) {
        return "{\"revisionId\":\"" + revisionId + "\",\"format\":\"" + format + "\"}";
    }

    private static String createRequest(String placements, String inventory) {
        return "{\"configuration\":{\"studio\":\"BRICK\",\"catalogueVersion\":1,\"placements\":["
                + placements + "],\"inventory\":" + inventory + "}}";
    }

    private static String validPlacements() {
        return placements("""
                {"placementId":"00000000-0000-4000-8000-000000000001","partCode":"unit","color":"red","x":0,"y":0,"z":0,"rotationCode":"0"},
                {"placementId":"00000000-0000-4000-8000-000000000002","partCode":"unit","color":"red","x":1,"y":0,"z":0,"rotationCode":"90"},
                {"placementId":"00000000-0000-4000-8000-000000000003","partCode":"unit","color":"blue","x":0,"y":0,"z":1,"rotationCode":"0"}
                """);
    }

    private static String placements(String value) { return value.trim(); }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalStateException(name + " is required");
        return value;
    }
    private record AuthenticatedSession(jakarta.servlet.http.Cookie cookie, String csrfToken) { }
}
