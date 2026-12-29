package com.makerverse.platform.shared;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** Project-scoped collaboration. The project row serializes revocation and mutations. */
@Repository
public class ProjectCollaborationStore {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public ProjectCollaborationStore(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    public record Member(UUID userId, String role) {}
    public record Sharing(String role, List<Member> members) {}
    public record Assistance(UUID id, UUID authorId, String message, Instant createdAt) {}
    public record Workflow(UUID id, String title, String state, long version, Instant updatedAt) {}
    private record Access(UUID ownerId, String role) {}

    public static final class Failure extends RuntimeException {
        private final int status;
        public Failure(int status) { this.status = status; }
        public int status() { return status; }
    }

    private Access access(UUID actor, UUID project, boolean edit, boolean ownerOnly) {
        // Acquire the project lock before reading membership. A separate statement
        // observes revocations committed while the lock was being acquired.
        var owners = jdbc.query("SELECT owner_user_id FROM project WHERE id=? FOR UPDATE",
                (rs, row) -> rs.getObject(1, UUID.class), project);
        if (owners.isEmpty()) throw new Failure(404);
        var rows = jdbc.query("""
                SELECT p.owner_user_id, m.role FROM project p
                LEFT JOIN project_member m ON m.project_id=p.id AND m.user_id=?
                WHERE p.id=?
                """, (rs, row) -> new Access(rs.getObject(1, UUID.class),
                actor.equals(rs.getObject(1, UUID.class)) ? "OWNER" : rs.getString(2)), actor, project);
        if (rows.isEmpty() || rows.getFirst().role() == null) throw new Failure(404);
        var access = rows.getFirst();
        if ((ownerOnly && !access.role().equals("OWNER")) || (edit && access.role().equals("VIEWER")))
            throw new Failure(403);
        return access;
    }

    /** Resolve the actual owner only after checking the caller's current membership. */
    public <T> T withStudioRead(UUID actor, UUID project, Function<UUID, T> read) {
        return transactions.execute(status -> read.apply(access(actor, project, false, false).ownerId()));
    }

    /** Authorize an export before loading its snapshot. Rendering must run outside
     * the authorization transaction so worker threads can acquire pool connections. */
    public UUID studioOwner(UUID actor, UUID project) {
        return transactions.execute(status -> access(actor, project, false, false).ownerId());
    }

    private void audit(UUID project, UUID actor, String action, UUID subject) {
        jdbc.update("INSERT INTO project_collaboration_audit(id,project_id,actor_id,action,subject_id) VALUES (?,?,?,?,?)",
                UUID.randomUUID(), project, actor, action, subject);
    }

    public Sharing sharing(UUID actor, UUID project) {
        return transactions.execute(status -> {
            var access = access(actor, project, false, false);
            var members = jdbc.query("SELECT user_id,role FROM project_member WHERE project_id=? ORDER BY user_id",
                    (rs, row) -> new Member(rs.getObject(1, UUID.class), rs.getString(2)), project);
            return new Sharing(access.role(), members);
        });
    }

    public void grant(UUID actor, UUID project, String email, String role) {
        if (!List.of("VIEWER", "EDITOR").contains(role)) throw new Failure(400);
        transactions.executeWithoutResult(status -> {
            var access = access(actor, project, false, true);
            var users = jdbc.query("SELECT id FROM app_user WHERE email_normalized=? AND guest_expires_at IS NULL AND registration_status='ACTIVE' AND disabled_at IS NULL",
                    (rs, row) -> rs.getObject(1, UUID.class), email);
            if (users.isEmpty() || users.getFirst().equals(access.ownerId())) throw new Failure(404);
            UUID user = users.getFirst();
            jdbc.update("""
                    INSERT INTO project_member(project_id,user_id,role) VALUES (?,?,?)
                    ON CONFLICT(project_id,user_id) DO UPDATE SET role=EXCLUDED.role,granted_at=CURRENT_TIMESTAMP
                    """, project, user, role);
            audit(project, actor, "MEMBER_GRANTED", user);
        });
    }

    public void revoke(UUID actor, UUID project, UUID user) {
        transactions.executeWithoutResult(status -> {
            access(actor, project, false, true);
            if (jdbc.update("DELETE FROM project_member WHERE project_id=? AND user_id=?", project, user) == 0)
                throw new Failure(404);
            audit(project, actor, "MEMBER_REVOKED", user);
        });
    }

    public List<Assistance> assistance(UUID actor, UUID project) {
        return transactions.execute(status -> {
            access(actor, project, false, false);
            return jdbc.query("""
                    SELECT id,author_id,message,created_at FROM project_assistance
                    WHERE project_id=? ORDER BY created_at DESC,id DESC LIMIT 100
                    """, (rs, row) -> new Assistance(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                    rs.getString(3), rs.getTimestamp(4).toInstant()), project);
        });
    }

    public void postAssistance(UUID actor, UUID project, UUID id, String message) {
        transactions.executeWithoutResult(status -> {
            access(actor, project, false, false);
            int inserted = jdbc.update("""
                    INSERT INTO project_assistance(id,project_id,author_id,message) VALUES (?,?,?,?)
                    ON CONFLICT (id) DO NOTHING
                    """, id, project, actor, message);
            if (inserted == 0) {
                var matches = jdbc.query("""
                        SELECT id FROM project_assistance WHERE id=? AND project_id=? AND author_id=? AND message=?
                        """, (rs, row) -> rs.getObject(1, UUID.class), id, project, actor, message);
                if (matches.isEmpty()) throw new Failure(409);
                return;
            }
            audit(project, actor, "ASSISTANCE_POSTED", id);
        });
    }

    public List<Workflow> workflow(UUID actor, UUID project) {
        return transactions.execute(status -> {
            access(actor, project, false, false);
            return jdbc.query("""
                    SELECT id,title,state,version,updated_at FROM project_workflow
                    WHERE project_id=? ORDER BY updated_at DESC,id DESC LIMIT 100
                    """, (rs, row) -> new Workflow(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                    rs.getLong(4), rs.getTimestamp(5).toInstant()), project);
        });
    }

    public void createWorkflow(UUID actor, UUID project, UUID id, String title) {
        transactions.executeWithoutResult(status -> {
            access(actor, project, true, false);
            int inserted = jdbc.update("""
                    INSERT INTO project_workflow(id,project_id,created_by,title,state) VALUES (?,?,?,?,'OPEN')
                    ON CONFLICT (id) DO NOTHING
                    """, id, project, actor, title);
            if (inserted == 0) {
                // State and version may have advanced since the original creation.
                var matches = jdbc.query("""
                        SELECT id FROM project_workflow WHERE id=? AND project_id=? AND created_by=? AND title=?
                        """, (rs, row) -> rs.getObject(1, UUID.class), id, project, actor, title);
                if (matches.isEmpty()) throw new Failure(409);
                return;
            }
            audit(project, actor, "WORKFLOW_CREATED", id);
        });
    }

    public void transition(UUID actor, UUID project, UUID id, String state, long version) {
        transactions.executeWithoutResult(status -> {
            access(actor, project, true, false);
            var current = jdbc.query("SELECT state,version FROM project_workflow WHERE project_id=? AND id=? FOR UPDATE",
                    (rs, row) -> new Workflow(id, "", rs.getString(1), rs.getLong(2), null), project, id);
            if (current.isEmpty()) throw new Failure(404);
            var item = current.getFirst();
            if (item.version() != version || !allowedTransition(item.state(), state)) throw new Failure(409);
            jdbc.update("UPDATE project_workflow SET state=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE project_id=? AND id=?",
                    state, project, id);
            audit(project, actor, "WORKFLOW_TRANSITION", id);
        });
    }

    static boolean allowedTransition(String from, String to) {
        return (from.equals("OPEN") && to.equals("IN_PROGRESS"))
                || (from.equals("IN_PROGRESS") && (to.equals("DONE") || to.equals("OPEN")));
    }
}
