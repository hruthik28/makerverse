package com.makerverse.platform.projects;

import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Internal persistence for the approved intent/attempt state model; deliberately has no HTTP surface. */
final class MutationRecoveryStore {
    enum State { PREPARED, IN_PROGRESS, OUTCOME_UNKNOWN, COMMITTED, CLOSED_NOT_COMMITTED }

    record Intent(UUID id, UUID ownerId, String kind, UUID operationId, UUID requestId, UUID projectId,
                  UUID sourceProjectId, String routeScope, byte[] requestHash, Instant notAfter,
                  Instant createdAt, Instant stateChangedAt, State state, int attemptCount,
                  UUID resultProjectId, Long resultVersion, UUID resultRevisionId, Instant committedAt) {
        boolean sameRequest(byte[] digest, Instant deadline, String scope, UUID routeProject, UUID source) {
            return MessageDigest.isEqual(requestHash, digest) && notAfter.equals(deadline)
                    && routeScope.equals(scope) && Optional.ofNullable(projectId).equals(Optional.ofNullable(routeProject))
                    && Optional.ofNullable(sourceProjectId).equals(Optional.ofNullable(source));
        }
    }

    Intent reserveCreate(UUID owner, UUID operationId, byte[] digest, Instant notAfter,
                         com.makerverse.platform.persistence.DatabaseClockWatermark clock,
                         UUID lineage, UUID epoch) {
        return clock.inFencedTransaction(lineage, epoch,
                (connection, boundary) -> reserveCreate(connection, owner, operationId, digest, notAfter, boundary));
    }

    Intent reserveCreate(Connection c, UUID owner, UUID operationId, byte[] digest, Instant notAfter,
                         Instant boundary) throws SQLException {
        Intent existing = findCreate(c, owner, operationId, true).orElse(null);
        if (existing != null) {
            if (!existing.sameRequest(digest, notAfter, "POST /projects", null, null))
                throw new PaperProjectPersistence.OperationIdReusedException();
            return existing;
        }
        if (!notAfter.isAfter(boundary)) throw new PaperProjectPersistence.MutationWindowClosedException();
        if (notAfter.isAfter(boundary.plusSeconds(300)))
            throw new PaperProjectPersistence.InvalidMutationDeadlineException();
        UUID id = UUID.randomUUID();
        try (var insert = c.prepareStatement("""
                INSERT INTO mutation_recovery_record(intent_id,owner_user_id,kind,operation_id,request_id,
                    project_id,source_project_id,route_scope,request_hash,not_after,created_at,state_changed_at,state)
                VALUES (?,?,'CREATE',?,NULL,NULL,NULL,'POST /projects',?,?,?,?,'PREPARED')
                """)) {
            insert.setObject(1, id); insert.setObject(2, owner); insert.setObject(3, operationId);
            insert.setBytes(4, digest); insert.setTimestamp(5, Timestamp.from(notAfter));
            insert.setTimestamp(6, Timestamp.from(boundary)); insert.setTimestamp(7, Timestamp.from(boundary));
            insert.executeUpdate();
        }
        return findCreate(c, owner, operationId, false).orElseThrow(SQLException::new);
    }

    Optional<Intent> findCreate(Connection c, UUID owner, UUID operationId, boolean lock) throws SQLException {
        String sql = """
                SELECT intent_id,owner_user_id,kind,operation_id,request_id,project_id,source_project_id,
                       route_scope,request_hash,not_after,created_at,state_changed_at,state,attempt_count,
                       result_project_id,result_version,result_revision_id,committed_at
                  FROM mutation_recovery_record WHERE owner_user_id=? AND kind='CREATE' AND operation_id=?
                """ + (lock ? " FOR UPDATE" : "");
        try (var query = c.prepareStatement(sql)) {
            query.setObject(1, owner); query.setObject(2, operationId);
            try (var row = query.executeQuery()) {
                if (!row.next()) return Optional.empty();
                return Optional.of(new Intent(row.getObject(1, UUID.class), row.getObject(2, UUID.class),
                        row.getString(3), row.getObject(4, UUID.class), row.getObject(5, UUID.class),
                        row.getObject(6, UUID.class), row.getObject(7, UUID.class), row.getString(8),
                        row.getBytes(9), row.getTimestamp(10).toInstant(), row.getTimestamp(11).toInstant(),
                        row.getTimestamp(12).toInstant(), State.valueOf(row.getString(13)), row.getInt(14),
                        row.getObject(15, UUID.class), (Long) row.getObject(16), row.getObject(17, UUID.class),
                        row.getTimestamp(18) == null ? null : row.getTimestamp(18).toInstant()));
            }
        }
    }

    Intent reserveCopy(Connection c, UUID owner, UUID operationId, UUID sourceProjectId, byte[] digest,
                       Instant notAfter, String routeScope, Instant boundary) throws SQLException {
        Intent existing = findCopy(c, owner, operationId, true).orElse(null);
        if (existing != null) {
            if (!existing.sameRequest(digest, notAfter, routeScope, null, sourceProjectId))
                throw new PaperProjectPersistence.OperationIdReusedException();
            return existing;
        }
        if (!notAfter.isAfter(boundary)) throw new PaperProjectPersistence.MutationWindowClosedException();
        if (notAfter.isAfter(boundary.plusSeconds(300)))
            throw new PaperProjectPersistence.InvalidMutationDeadlineException();
        UUID id = UUID.randomUUID();
        try (var insert = c.prepareStatement("""
                INSERT INTO mutation_recovery_record(intent_id,owner_user_id,kind,operation_id,request_id,
                    project_id,source_project_id,route_scope,request_hash,not_after,created_at,state_changed_at,state)
                VALUES (?,?,'COPY',?,NULL,NULL,?,?,?,?,?,?,'PREPARED')
                """)) {
            insert.setObject(1, id); insert.setObject(2, owner); insert.setObject(3, operationId);
            insert.setObject(4, sourceProjectId); insert.setString(5, routeScope); insert.setBytes(6, digest);
            insert.setTimestamp(7, Timestamp.from(notAfter)); insert.setTimestamp(8, Timestamp.from(boundary));
            insert.setTimestamp(9, Timestamp.from(boundary)); insert.executeUpdate();
        }
        return findCopy(c, owner, operationId, false).orElseThrow(SQLException::new);
    }

    Optional<Intent> findCopy(Connection c, UUID owner, UUID operationId, boolean lock) throws SQLException {
        String sql = """
                SELECT intent_id,owner_user_id,kind,operation_id,request_id,project_id,source_project_id,
                       route_scope,request_hash,not_after,created_at,state_changed_at,state,attempt_count,
                       result_project_id,result_version,result_revision_id,committed_at
                  FROM mutation_recovery_record WHERE owner_user_id=? AND kind='COPY' AND operation_id=?
                """ + (lock ? " FOR UPDATE" : "");
        try (var query = c.prepareStatement(sql)) {
            query.setObject(1, owner); query.setObject(2, operationId);
            try (var row = query.executeQuery()) {
                if (!row.next()) return Optional.empty();
                return Optional.of(new Intent(row.getObject(1, UUID.class), row.getObject(2, UUID.class),
                        row.getString(3), row.getObject(4, UUID.class), row.getObject(5, UUID.class),
                        row.getObject(6, UUID.class), row.getObject(7, UUID.class), row.getString(8),
                        row.getBytes(9), row.getTimestamp(10).toInstant(), row.getTimestamp(11).toInstant(),
                        row.getTimestamp(12).toInstant(), State.valueOf(row.getString(13)), row.getInt(14),
                        row.getObject(15, UUID.class), (Long) row.getObject(16), row.getObject(17, UUID.class),
                        row.getTimestamp(18) == null ? null : row.getTimestamp(18).toInstant()));
            }
        }
    }

    Intent reserveSave(Connection c, UUID owner, UUID requestId, UUID projectId, byte[] digest,
                       Instant notAfter, String routeScope, Instant boundary) throws SQLException {
        Intent existing = findSave(c, owner, projectId, requestId, true).orElse(null);
        if (existing != null) {
            if (!existing.sameRequest(digest, notAfter, routeScope, projectId, null))
                throw new PaperProjectPersistence.IdempotencyKeyReusedException();
            return existing;
        }
        if (!notAfter.isAfter(boundary)) throw new PaperProjectPersistence.MutationWindowClosedException();
        if (notAfter.isAfter(boundary.plusSeconds(300)))
            throw new PaperProjectPersistence.InvalidMutationDeadlineException();
        UUID id = UUID.randomUUID();
        try (var insert = c.prepareStatement("""
                INSERT INTO mutation_recovery_record(intent_id,owner_user_id,kind,operation_id,request_id,
                    project_id,source_project_id,route_scope,request_hash,not_after,created_at,state_changed_at,state)
                VALUES (?,?,'SAVE',NULL,?,?,NULL,?,?,?,?,?,'PREPARED')
                """)) {
            insert.setObject(1, id); insert.setObject(2, owner); insert.setObject(3, requestId);
            insert.setObject(4, projectId); insert.setString(5, routeScope); insert.setBytes(6, digest);
            insert.setTimestamp(7, Timestamp.from(notAfter)); insert.setTimestamp(8, Timestamp.from(boundary));
            insert.setTimestamp(9, Timestamp.from(boundary)); insert.executeUpdate();
        }
        return findSave(c, owner, projectId, requestId, false).orElseThrow(SQLException::new);
    }

    Optional<Intent> findSave(Connection c, UUID owner, UUID projectId, UUID requestId, boolean lock)
            throws SQLException {
        String sql = """
                SELECT intent_id,owner_user_id,kind,operation_id,request_id,project_id,source_project_id,
                       route_scope,request_hash,not_after,created_at,state_changed_at,state,attempt_count,
                       result_project_id,result_version,result_revision_id,committed_at
                  FROM mutation_recovery_record
                 WHERE owner_user_id=? AND kind='SAVE' AND project_id=? AND request_id=?
                """ + (lock ? " FOR UPDATE" : "");
        try (var query = c.prepareStatement(sql)) {
            query.setObject(1, owner); query.setObject(2, projectId); query.setObject(3, requestId);
            try (var row = query.executeQuery()) {
                if (!row.next()) return Optional.empty();
                return Optional.of(new Intent(row.getObject(1, UUID.class), row.getObject(2, UUID.class),
                        row.getString(3), row.getObject(4, UUID.class), row.getObject(5, UUID.class),
                        row.getObject(6, UUID.class), row.getObject(7, UUID.class), row.getString(8),
                        row.getBytes(9), row.getTimestamp(10).toInstant(), row.getTimestamp(11).toInstant(),
                        row.getTimestamp(12).toInstant(), State.valueOf(row.getString(13)), row.getInt(14),
                        row.getObject(15, UUID.class), (Long) row.getObject(16), row.getObject(17, UUID.class),
                        row.getTimestamp(18) == null ? null : row.getTimestamp(18).toInstant()));
            }
        }
    }

    UUID beginFirstAttempt(Connection c, Intent intent, byte[] digest, Instant boundary) throws SQLException {
        if (intent.state() != State.PREPARED || intent.attemptCount() != 0)
            throw new PaperProjectPersistence.MutationIntentClosedException();
        UUID deliveryId = UUID.randomUUID();
        try (var insert = c.prepareStatement("""
                INSERT INTO mutation_recovery_attempt(intent_id,attempt_number,delivery_request_id,request_hash,
                    state,started_at,state_changed_at)
                VALUES (?,1,?,?,'IN_PROGRESS',?,?)
                """)) {
            insert.setObject(1, intent.id()); insert.setObject(2, deliveryId); insert.setBytes(3, digest);
            insert.setTimestamp(4, Timestamp.from(boundary)); insert.setTimestamp(5, Timestamp.from(boundary));
            insert.executeUpdate();
        }
        try (var update = c.prepareStatement("""
                UPDATE mutation_recovery_record SET state='IN_PROGRESS',attempt_count=1,state_changed_at=?
                 WHERE intent_id=? AND state='PREPARED' AND attempt_count=0
                """)) {
            update.setTimestamp(1, Timestamp.from(boundary)); update.setObject(2, intent.id());
            if (update.executeUpdate() != 1) throw new PaperProjectPersistence.MutationIntentClosedException();
        }
        return deliveryId;
    }

    void markCommitted(Connection c, Intent intent, int attempt, UUID project, UUID revision,
                       long version, Instant boundary) throws SQLException {
        try (var updateAttempt = c.prepareStatement("""
                UPDATE mutation_recovery_attempt SET state='COMMITTED',state_changed_at=?,finished_at=?
                 WHERE intent_id=? AND attempt_number=? AND state IN ('IN_PROGRESS','OUTCOME_UNKNOWN')
                """)) {
            updateAttempt.setTimestamp(1, Timestamp.from(boundary)); updateAttempt.setTimestamp(2, Timestamp.from(boundary));
            updateAttempt.setObject(3, intent.id()); updateAttempt.setInt(4, attempt);
            if (updateAttempt.executeUpdate() != 1) throw new PaperProjectPersistence.RecoveryIntegrityException();
        }
        try (var updateIntent = c.prepareStatement("""
                UPDATE mutation_recovery_record SET state='COMMITTED',state_changed_at=?,result_project_id=?,
                    result_project_state='ACTIVE',result_version=?,result_revision_id=?,
                    result_revision_state='AVAILABLE',committed_at=?
                 WHERE intent_id=? AND state IN ('IN_PROGRESS','OUTCOME_UNKNOWN')
                """)) {
            updateIntent.setTimestamp(1, Timestamp.from(boundary)); updateIntent.setObject(2, project);
            updateIntent.setLong(3, version); updateIntent.setObject(4, revision); updateIntent.setTimestamp(5, Timestamp.from(boundary));
            updateIntent.setObject(6, intent.id());
            if (updateIntent.executeUpdate() != 1) throw new PaperProjectPersistence.RecoveryIntegrityException();
        }
    }

    void markNotCommitted(Connection c, Intent intent, int attempt, Instant boundary) throws SQLException {
        try (var updateAttempt = c.prepareStatement("""
                UPDATE mutation_recovery_attempt SET state='NOT_COMMITTED',state_changed_at=?,finished_at=?
                 WHERE intent_id=? AND attempt_number=? AND state IN ('IN_PROGRESS','OUTCOME_UNKNOWN')
                """)) {
            updateAttempt.setTimestamp(1, Timestamp.from(boundary)); updateAttempt.setTimestamp(2, Timestamp.from(boundary));
            updateAttempt.setObject(3, intent.id()); updateAttempt.setInt(4, attempt);
            if (updateAttempt.executeUpdate() != 1) throw new PaperProjectPersistence.RecoveryIntegrityException();
        }
        try (var updateIntent = c.prepareStatement("""
                UPDATE mutation_recovery_record SET state='CLOSED_NOT_COMMITTED',state_changed_at=?
                 WHERE intent_id=? AND state IN ('IN_PROGRESS','OUTCOME_UNKNOWN')
                """)) {
            updateIntent.setTimestamp(1, Timestamp.from(boundary)); updateIntent.setObject(2, intent.id());
            if (updateIntent.executeUpdate() != 1) throw new PaperProjectPersistence.RecoveryIntegrityException();
        }
    }

    void closePrepared(Connection c, Intent intent, Instant boundary) throws SQLException {
        try (var update = c.prepareStatement("""
                UPDATE mutation_recovery_record SET state='CLOSED_NOT_COMMITTED',state_changed_at=?
                 WHERE intent_id=? AND state='PREPARED' AND attempt_count=0
                """)) {
            update.setTimestamp(1, Timestamp.from(boundary)); update.setObject(2, intent.id());
            if (update.executeUpdate() != 1) throw new PaperProjectPersistence.RecoveryIntegrityException();
        }
    }

    void markUnknown(Connection c, Intent intent, int attempt, Instant boundary) throws SQLException {
        try (var updateAttempt = c.prepareStatement("""
                UPDATE mutation_recovery_attempt SET state='OUTCOME_UNKNOWN',state_changed_at=?
                 WHERE intent_id=? AND attempt_number=? AND state='IN_PROGRESS'
                """)) {
            updateAttempt.setTimestamp(1, Timestamp.from(boundary)); updateAttempt.setObject(2, intent.id());
            updateAttempt.setInt(3, attempt); if (updateAttempt.executeUpdate() != 1)
                throw new PaperProjectPersistence.RecoveryIntegrityException();
        }
        try (var updateIntent = c.prepareStatement("""
                UPDATE mutation_recovery_record SET state='OUTCOME_UNKNOWN',state_changed_at=?
                 WHERE intent_id=? AND state='IN_PROGRESS'
                """)) {
            updateIntent.setTimestamp(1, Timestamp.from(boundary)); updateIntent.setObject(2, intent.id());
            if (updateIntent.executeUpdate() != 1) throw new PaperProjectPersistence.RecoveryIntegrityException();
        }
    }
}
