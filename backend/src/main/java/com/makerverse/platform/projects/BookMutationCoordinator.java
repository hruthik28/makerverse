package com.makerverse.platform.projects;

import com.makerverse.platform.persistence.DatabaseClockWatermark;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.ZoneOffset;
import java.util.UUID;

/** Fenced, owner-scoped Book mutations using the shared durable intent/attempt ledger. */
@Service
@Profile("makerverse-disposable-e2e | (production & acceptance & makerverse-authorized-studio-writes)")
@ConditionalOnExpression("${makerverse.book.persistence.enabled:false} or ${makerverse.brick.persistence.enabled:false}")
public final class BookMutationCoordinator {
    private final MutationRecoveryStore store = new MutationRecoveryStore();
    private final DatabaseClockWatermark clock;
    private final ObjectMapper mapper = new ObjectMapper();
    private final UUID lineage, epoch;
    private static final DateTimeFormatter DEADLINE = DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS'Z'").withResolverStyle(ResolverStyle.STRICT).withZone(ZoneOffset.UTC);

    public BookMutationCoordinator(DataSource source,
            @Value("${makerverse.database-clock.lineage-id:}") String lineage,
            @Value("${makerverse.database-clock.authority-epoch:}") String epoch) {
        this.clock = new DatabaseClockWatermark(source, Duration.ofSeconds(10));
        this.lineage = UUID.fromString(lineage);
        this.epoch = UUID.fromString(epoch);
    }

    public record Result(UUID projectId, UUID revisionId, long version) { }
    @FunctionalInterface public interface Write { Result apply(Connection connection, Instant boundary) throws SQLException; }

    public Result execute(UUID owner, UUID project, UUID identity, String deadline, byte[] canonicalRequest, Write write) {
        if (identity == null || deadline == null || !deadline.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{6}Z"))
            throw new InvalidIdentity();
        Instant notAfter;
        try { notAfter = Instant.from(DEADLINE.parse(deadline)); }
        catch (RuntimeException bad) { throw new InvalidIdentity(); }
        String route = project == null ? "POST /projects" : "PUT /projects/" + project + "/configuration";
        byte[] digest;
        try {
            var body = (ObjectNode) mapper.readTree(canonicalRequest);
            if (project != null) body.put("requestId", identity.toString());
            ObjectNode envelope = mapper.createObjectNode();
            envelope.set("body", body);
            envelope.put("notAfter", deadline);
            envelope.put("operation", project == null ? "CREATE" : "SAVE");
            if (project == null) envelope.putNull("target"); else envelope.put("route", route);
            envelope.put("version", 1);
            digest = MessageDigest.getInstance("SHA-256").digest(CanonicalRequestJson
                    .encode(envelope).getBytes(StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
        return clock.withFencedSession(lineage, epoch, session -> {
            MutationRecoveryStore.Intent intent = session.transaction((connection, boundary) -> project == null
                    ? store.reserveCreate(connection, owner, identity, digest, notAfter, boundary)
                    : store.reserveSave(connection, owner, identity, project, digest, notAfter, route, boundary));
            if (!intent.sameRequest(digest, notAfter, route, project, null))
                throw new PaperProjectPersistence.IdempotencyKeyReusedException();
            if (intent.state() == MutationRecoveryStore.State.COMMITTED) {
                if (intent.resultProjectId() == null || intent.resultRevisionId() == null || intent.resultVersion() == null)
                    throw new PaperProjectPersistence.RecoveryIntegrityException();
                session.transaction((connection, boundary) -> {
                    String sql = project == null
                            ? "SELECT request_hash,result_project_id,NULL::uuid,NULL::bigint,NULL::timestamptz FROM project_operation_receipt WHERE owner_user_id=? AND operation_kind='CREATE' AND operation_id=?"
                            : "SELECT request_hash,resource_id,result_revision_id,result_version,expires_at FROM idempotency_record WHERE user_id=? AND request_id=? AND route_key=?";
                    try (var query = connection.prepareStatement(sql)) {
                        query.setObject(1, owner); query.setObject(2, identity);
                        if (project != null) query.setString(3, route);
                        try (var row = query.executeQuery()) {
                            if (!row.next()) {
                                if (project != null && intent.committedAt() != null
                                        && !boundary.isBefore(intent.committedAt().plusSeconds(86400)))
                                    throw new PaperProjectPersistence.IdempotencyReceiptExpiredException();
                                throw new PaperProjectPersistence.RecoveryIntegrityException();
                            }
                            if (!MessageDigest.isEqual(digest, row.getBytes(1))
                                    || !intent.resultProjectId().equals(row.getObject(2, UUID.class)))
                                throw new PaperProjectPersistence.RecoveryIntegrityException();
                            if (project != null) {
                                if (!intent.resultRevisionId().equals(row.getObject(3, UUID.class))
                                        || intent.resultVersion() != row.getLong(4))
                                    throw new PaperProjectPersistence.RecoveryIntegrityException();
                                if (!boundary.isBefore(row.getTimestamp(5).toInstant()))
                                    throw new PaperProjectPersistence.IdempotencyReceiptExpiredException();
                            }
                        }
                    }
                    return null;
                });
                return new Result(intent.resultProjectId(), intent.resultRevisionId(), intent.resultVersion());
            }
            if (intent.state() == MutationRecoveryStore.State.IN_PROGRESS || intent.state() == MutationRecoveryStore.State.OUTCOME_UNKNOWN) {
                session.transaction((connection, boundary) -> { store.markNotCommitted(connection, intent, intent.attemptCount(), boundary); return null; });
                throw new PaperProjectPersistence.MutationIntentClosedException();
            }
            if (intent.state() == MutationRecoveryStore.State.CLOSED_NOT_COMMITTED)
                throw new PaperProjectPersistence.MutationIntentClosedException();
            if (!notAfter.isAfter(session.eligibilityBoundary())) {
                session.transaction((connection, boundary) -> { store.closePrepared(connection, intent, boundary); return null; });
                throw new PaperProjectPersistence.MutationWindowClosedException();
            }
            session.transaction((connection, boundary) -> { store.beginFirstAttempt(connection, intent, digest, boundary); return null; });
            try {
                return session.transaction((connection, boundary) -> {
                    Result result = write.apply(connection, boundary);
                    if (project == null) {
                        try (var receipt = connection.prepareStatement("""
                            INSERT INTO project_operation_receipt(id,owner_user_id,operation_kind,operation_id,
                                request_hash,result_project_id,created_at) VALUES (?,?,'CREATE',?,?,?,?)
                            """)) {
                            receipt.setObject(1, UUID.randomUUID()); receipt.setObject(2, owner);
                            receipt.setObject(3, identity); receipt.setBytes(4, digest);
                            receipt.setObject(5, result.projectId()); receipt.setTimestamp(6, Timestamp.from(boundary));
                            receipt.executeUpdate();
                        }
                    } else {
                        try (var receipt = connection.prepareStatement("""
                            INSERT INTO idempotency_record(id,user_id,route_key,request_id,request_hash,
                                request_encoding_version,resource_id,result_version,result_revision_id,created_at,expires_at)
                            VALUES (?,?,?,?,?,1,?,?,?,?,?)
                            """)) {
                            receipt.setObject(1, UUID.randomUUID()); receipt.setObject(2, owner);
                            receipt.setString(3, route); receipt.setObject(4, identity); receipt.setBytes(5, digest);
                            receipt.setObject(6, project); receipt.setLong(7, result.version());
                            receipt.setObject(8, result.revisionId()); receipt.setTimestamp(9, Timestamp.from(boundary));
                            receipt.setTimestamp(10, Timestamp.from(boundary.plusSeconds(86400))); receipt.executeUpdate();
                        }
                    }
                    store.markCommitted(connection, intent, 1, result.projectId(), result.revisionId(), result.version(), boundary);
                    return result;
                });
            } catch (DatabaseClockWatermark.OutcomeUnknownException uncertain) { throw uncertain; }
            catch (RuntimeException failure) {
                session.transaction((connection, boundary) -> { store.markNotCommitted(connection, intent, 1, boundary); return null; });
                throw failure;
            }
        });
    }

    public static final class InvalidIdentity extends RuntimeException { }
}
