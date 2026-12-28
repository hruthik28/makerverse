package com.makerverse.platform.shared;

import com.makerverse.platform.projects.ProjectListingPersistence;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.DriverManager;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DISPOSABLE_DATABASES", matches = "true")
class ProjectCollaborationPostgresIntegrationTest {
    private final UUID owner = UUID.randomUUID(), editor = UUID.randomUUID(), outsider = UUID.randomUUID(), project = UUID.randomUUID();
    private JdbcTemplate admin;
    private ProjectCollaborationStore store;
    private String url, password;

    @BeforeEach void setup() {
        String name = System.getenv("MAKERVERSE_E2E_PROJECT");
        url = System.getenv("MAKERVERSE_TEST_DATABASE_URL");
        assertEquals("true", System.getenv("MAKERVERSE_TEST_DISPOSABLE_DATABASES"));
        assertTrue(name != null && name.matches("makerverse-e2e-[0-9a-f]{32}"));
        assertTrue(url != null && url.startsWith("jdbc:postgresql://database:5432/makerverse"));
        password = System.getenv("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        admin = new JdbcTemplate(new DriverManagerDataSource(url, "makerverse_migrator", password));
        assertEquals("makerverse", admin.queryForObject("SELECT current_database()", String.class));
        var ds = new DriverManagerDataSource(url, "makerverse_app", System.getenv("MAKERVERSE_TEST_DATABASE_PASSWORD"));
        store = new ProjectCollaborationStore(new JdbcTemplate(ds), new TransactionTemplate(new DataSourceTransactionManager(ds)));
        for (UUID user : new UUID[]{owner, editor, outsider}) {
            admin.update("""
                    INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,password_hash,
                        created_at,updated_at,password_changed_at)
                    VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,'test-fixture',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, user, user + "@example.test");
        }
        admin.update("""
                INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version)
                VALUES (?,?,'BOOK','collaboration test',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0)
                """, project, owner);
    }

    @AfterEach void cleanup() {
        if (admin != null) {
            admin.update("DELETE FROM project WHERE id=?", project);
            for (UUID user : new UUID[]{owner, editor, outsider}) admin.update("DELETE FROM app_user WHERE id=?", user);
        }
    }

    private static void status(int expected, Runnable operation) {
        assertEquals(expected, assertThrows(ProjectCollaborationStore.Failure.class, operation::run).status());
    }

    @Test void grantsAreScopedAndRevocationRemovesAccess() {
        status(404, () -> store.sharing(outsider, project));
        store.grant(owner, project, editor + "@example.test", "VIEWER");
        assertEquals("VIEWER", store.sharing(editor, project).role());
        assertEquals(owner, store.withStudioRead(editor, project, id -> id));
        status(404, () -> store.withStudioRead(outsider, project, id -> id));
        var listing = new ProjectListingPersistence(new JdbcTemplate(
                new DriverManagerDataSource(url, "makerverse_app", System.getenv("MAKERVERSE_TEST_DATABASE_PASSWORD"))));
        assertTrue(listing.findOwned(editor, project).isPresent());
        assertTrue(listing.findOwned(outsider, project).isEmpty());
        status(403, () -> store.grant(editor, project, outsider + "@example.test", "EDITOR"));
        status(403, () -> store.createWorkflow(editor, project, UUID.randomUUID(), "task"));
        store.postAssistance(editor, project, UUID.randomUUID(), "Please review the layout");
        assertEquals(editor, store.assistance(owner, project).getFirst().authorId());
        store.grant(owner, project, editor + "@example.test", "EDITOR");
        store.createWorkflow(editor, project, UUID.randomUUID(), "Review");
        var task = store.workflow(owner, project).getFirst();
        store.transition(editor, project, task.id(), "IN_PROGRESS", task.version());
        status(409, () -> store.transition(editor, project, task.id(), "DONE", task.version()));
        store.transition(owner, project, task.id(), "DONE", task.version() + 1);
        store.revoke(owner, project, editor);
        status(404, () -> store.withStudioRead(editor, project, id -> id));
        status(404, () -> store.assistance(editor, project));
        status(404, () -> store.createWorkflow(editor, project, UUID.randomUUID(), "forbidden"));
        assertTrue(listing.findOwned(editor, project).isEmpty());
        assertTrue(admin.queryForObject("SELECT count(*) FROM project_collaboration_audit WHERE project_id=?",
                Long.class, project) >= 7);
    }

    @Test void creationReplaysOnlyForTheSameActorProjectAndPayload() {
        store.grant(owner, project, editor + "@example.test", "EDITOR");
        UUID messageId = UUID.randomUUID(), workflowId = UUID.randomUUID();
        store.postAssistance(editor, project, messageId, "Review");
        store.postAssistance(editor, project, messageId, "Review");
        status(409, () -> store.postAssistance(editor, project, messageId, "Different"));
        status(409, () -> store.postAssistance(owner, project, messageId, "Review"));
        store.createWorkflow(editor, project, workflowId, "Task");
        var item = store.workflow(owner, project).getFirst();
        store.transition(editor, project, workflowId, "IN_PROGRESS", item.version());
        store.createWorkflow(editor, project, workflowId, "Task");
        status(409, () -> store.createWorkflow(editor, project, workflowId, "Different"));
        status(409, () -> store.createWorkflow(owner, project, workflowId, "Task"));
        assertEquals(1L, admin.queryForObject("""
                SELECT count(*) FROM project_collaboration_audit WHERE project_id=? AND subject_id=? AND action='ASSISTANCE_POSTED'
                """, Long.class, project, messageId));
        assertEquals(1L, admin.queryForObject("""
                SELECT count(*) FROM project_collaboration_audit WHERE project_id=? AND subject_id=? AND action='WORKFLOW_CREATED'
                """, Long.class, project, workflowId));
    }

    @Test void revocationCommittedWhileMutationWaitsIsObserved() throws Exception {
        store.grant(owner, project, editor + "@example.test", "EDITOR");
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator", password);
             var executor = Executors.newSingleThreadExecutor()) {
            connection.setAutoCommit(false);
            try (var statement = connection.prepareStatement("SELECT id FROM project WHERE id=? FOR UPDATE")) {
                statement.setObject(1, project);
                try (var rows = statement.executeQuery()) { assertTrue(rows.next()); }
            }
            var started = new CountDownLatch(1);
            var result = executor.submit(() -> {
                started.countDown();
                try { store.createWorkflow(editor, project, UUID.randomUUID(), "must not be saved"); return 0; }
                catch (ProjectCollaborationStore.Failure e) { return e.status(); }
            });
            assertTrue(started.await(5, TimeUnit.SECONDS));
            try (var statement = connection.prepareStatement("DELETE FROM project_member WHERE project_id=? AND user_id=?")) {
                statement.setObject(1, project); statement.setObject(2, editor); statement.executeUpdate();
            }
            connection.commit();
            assertEquals(404, result.get(10, TimeUnit.SECONDS));
            assertTrue(store.workflow(owner, project).isEmpty());
        }
    }
}
