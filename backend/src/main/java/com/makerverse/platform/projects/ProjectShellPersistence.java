package com.makerverse.platform.projects;

import tools.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Creates metadata-only project shells; it never creates studio revisions or content. */
@Repository
public class ProjectShellPersistence {
    private static final int CREATE_LOCK_NAMESPACE = 0x4d565252;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final ObjectMapper mapper;

    public ProjectShellPersistence(JdbcTemplate jdbc, PlatformTransactionManager transactionManager,
                                   ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(transactionManager);
        this.mapper = mapper;
    }

    public Shell create(UUID ownerId, UUID operationId, String name, String studio) {
        Objects.requireNonNull(ownerId); Objects.requireNonNull(operationId);
        Objects.requireNonNull(name); Objects.requireNonNull(studio);
        byte[] requestHash = requestHash(name, studio);
        UUID candidateId = UUID.randomUUID();
        return transactions.execute(status -> {
            lockCreateIdentity(ownerId, operationId);
            Receipt receipt = findReceipt(ownerId, operationId);
            if (receipt != null) {
                if (!MessageDigest.isEqual(receipt.requestHash(), requestHash))
                    throw new OperationIdReusedException();
                if (receipt.deletedAt() != null) throw new ProjectRetiredException();
                return findOwnedShell(ownerId, receipt.projectId(), true)
                        .orElseThrow(ProjectShellPersistenceIntegrityException::new);
            }

            Timestamp createdAt = jdbc.queryForObject("SELECT clock_timestamp()", Timestamp.class);
            if (createdAt == null) throw new ProjectShellPersistenceIntegrityException();
            jdbc.update("""
                    INSERT INTO public.project(id,owner_user_id,studio_type,name,created_at,updated_at,
                                              current_version,metadata_version)
                    VALUES (?,?,?,?,?,?,0,1)
                    """, candidateId, ownerId, studio, name, createdAt, createdAt);
            jdbc.update("""
                    INSERT INTO public.project_operation_receipt(id,owner_user_id,operation_kind,operation_id,
                            request_hash,result_project_id,created_at)
                    VALUES (? ,?,'CREATE',?,?,?,?)
                    """, UUID.randomUUID(), ownerId, operationId, requestHash, candidateId, createdAt);
            return findOwnedShell(ownerId, candidateId, false)
                    .orElseThrow(ProjectShellPersistenceIntegrityException::new);
        });
    }

    private void lockCreateIdentity(UUID ownerId, UUID operationId) {
        String scope = "CREATE:" + ownerId.toString().toLowerCase(java.util.Locale.ROOT)
                + ":" + operationId.toString().toLowerCase(java.util.Locale.ROOT);
        byte[] digest = sha256(scope.getBytes(StandardCharsets.UTF_8));
        int key = ByteBuffer.wrap(digest, 0, Integer.BYTES).getInt();
        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            try (var statement = connection.prepareStatement("SELECT pg_advisory_xact_lock(?,?)")) {
                statement.setInt(1, CREATE_LOCK_NAMESPACE);
                statement.setInt(2, key);
                statement.execute();
            }
            return null;
        });
    }

    private Receipt findReceipt(UUID owner, UUID operationId) {
        List<Receipt> found = jdbc.query("""
                SELECT request_hash,result_project_id,result_deleted_at
                  FROM public.project_operation_receipt
                 WHERE owner_user_id=? AND operation_kind='CREATE' AND operation_id=?
                """, (row, index) -> new Receipt(row.getBytes(1), row.getObject(2, UUID.class),
                row.getTimestamp(3) == null ? null : row.getTimestamp(3).toInstant()), owner, operationId);
        return found.isEmpty() ? null : found.getFirst();
    }

    private java.util.Optional<Shell> findOwnedShell(UUID owner, UUID projectId, boolean replayed) {
        return jdbc.query("""
                SELECT id,studio_type,name,created_at,updated_at,metadata_version,current_version
                  FROM public.project WHERE id=? AND owner_user_id=? AND current_version=0
                """, (row, index) -> new Shell(row.getObject(1, UUID.class), row.getString(2), row.getString(3),
                row.getTimestamp(4).toInstant(), row.getTimestamp(5).toInstant(), row.getLong(6),
                row.getLong(7), null, replayed), projectId, owner).stream().findFirst();
    }

    private byte[] requestHash(String name, String studio) {
        try {
            // Fixed key order and normalized scalar values make retries byte-stable.
            String canonical = "{\"name\":" + mapper.writeValueAsString(name)
                    + ",\"operation\":\"PROJECT_SHELL_CREATE\",\"studio\":"
                    + mapper.writeValueAsString(studio) + ",\"version\":1}";
            return sha256(canonical.getBytes(StandardCharsets.UTF_8));
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Canonical project request encoding failed", exception);
        }
    }

    private static byte[] sha256(byte[] value) {
        try { return MessageDigest.getInstance("SHA-256").digest(value); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 unavailable", impossible); }
    }

    private record Receipt(byte[] requestHash, UUID projectId, Instant deletedAt) { }
    public record Shell(UUID id, String studio, String name, Instant createdAt, Instant updatedAt,
                        long metadataVersion, long currentVersion, UUID currentRevisionId, boolean replayed) { }
    public static final class OperationIdReusedException extends RuntimeException { }
    public static final class ProjectRetiredException extends RuntimeException { }
    public static final class ProjectShellPersistenceIntegrityException extends RuntimeException { }
}
