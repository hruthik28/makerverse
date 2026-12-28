package com.makerverse.platform.projects;

import com.makerverse.platform.persistence.DatabaseClockWatermark;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import javax.sql.DataSource;

/** Private owner-scoped project metadata mutations. No HTTP route is registered for this service. */
@Repository
public class ProjectMetadataPersistence {
    private static final RowMapper<ProjectMetadata> PROJECT = (row, index) -> new ProjectMetadata(
            row.getObject("id", UUID.class), row.getString("name"), row.getLong("metadata_version"),
            row.getLong("current_version"), row.getTimestamp("updated_at").toInstant());

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final DatabaseClockWatermark clock;
    private final ProjectReceiptRetention receiptRetention;

    public ProjectMetadataPersistence(JdbcTemplate jdbc, TransactionTemplate transactions, DataSource dataSource) {
        this.jdbc = jdbc;
        this.transactions = transactions;
        DataSource requiredDataSource = Objects.requireNonNull(dataSource, "project persistence requires a DataSource");
        this.clock = new DatabaseClockWatermark(requiredDataSource, java.time.Duration.ofSeconds(10));
        this.receiptRetention = new ProjectReceiptRetention(requiredDataSource, java.time.Duration.ofSeconds(10));
    }

    /** Permanently deletes an owned project through a least-privilege database function. */
    public void deletePermanently(UUID ownerId, UUID projectId, long expectedMetadataVersion,
                                  boolean confirmPermanently, UUID lineageId, UUID authorityEpoch) {
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(lineageId, "lineageId");
        Objects.requireNonNull(authorityEpoch, "authorityEpoch");
        if (expectedMetadataVersion < 1) throw new IllegalArgumentException("expected metadata version must be positive");

        clock.inFencedTransaction(lineageId, authorityEpoch, (connection, boundary) -> {
            try (var statement = connection.prepareStatement("""
                    SELECT outcome,current_metadata_version
                      FROM permanently_delete_owned_project(?,?,?,?)
                    """)) {
                statement.setObject(1, ownerId);
                statement.setObject(2, projectId);
                statement.setLong(3, expectedMetadataVersion);
                statement.setBoolean(4, confirmPermanently);
                try (var result = statement.executeQuery()) {
                    if (!result.next()) throw new PersistenceIntegrityException();
                    String outcome = result.getString(1);
                    Long currentVersion = result.getObject(2, Long.class);
                    switch (outcome) {
                        case "DELETED" -> { return null; }
                        case "NOT_FOUND" -> throw new ProjectNotFoundException();
                        case "CONFIRMATION_REQUIRED" -> throw new ConfirmationRequiredException();
                        case "VERSION_CONFLICT" -> throw new MetadataConflictException(
                                expectedMetadataVersion, Objects.requireNonNull(currentVersion));
                        default -> throw new PersistenceIntegrityException();
                    }
                }
            }
        });
    }

    /** Deletes only expired retirement receipts, with a caller-bounded batch under trusted DB time. */
    public int cleanupExpiredOperationReceipts(UUID lineageId, UUID authorityEpoch, int batchLimit) {
        return receiptRetention.cleanupExpiredOperationReceipts(lineageId, authorityEpoch, batchLimit);
    }

    public ProjectMetadata rename(UUID ownerId, UUID projectId, long expectedMetadataVersion, String name) {
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(name, "name");
        if (expectedMetadataVersion < 1) throw new IllegalArgumentException("expected metadata version must be positive");

        return transactions.execute(status -> {
            ProjectMetadata current;
            try {
                current = jdbc.queryForObject("""
                        SELECT id,name,metadata_version,current_version,updated_at
                          FROM project WHERE id=? AND owner_user_id=? FOR UPDATE
                        """, PROJECT, projectId, ownerId);
            } catch (EmptyResultDataAccessException absentOrForeign) {
                throw new ProjectNotFoundException();
            }
            if (current.metadataVersion() != expectedMetadataVersion) {
                throw new MetadataConflictException(expectedMetadataVersion, current.metadataVersion());
            }
            ProjectArchiveGuard.requireActive(jdbc, projectId);
            int changed = jdbc.update("""
                    UPDATE project SET name=?,metadata_version=metadata_version+1,updated_at=CURRENT_TIMESTAMP
                     WHERE id=? AND owner_user_id=? AND metadata_version=?
                    """, name, projectId, ownerId, expectedMetadataVersion);
            if (changed != 1) throw new MetadataConflictException(expectedMetadataVersion, current.metadataVersion());
            return jdbc.queryForObject("""
                    SELECT id,name,metadata_version,current_version,updated_at
                      FROM project WHERE id=? AND owner_user_id=?
                    """, PROJECT, projectId, ownerId);
        });
    }

    public record ProjectMetadata(UUID projectId, String name, long metadataVersion,
                                  long currentVersion, Instant updatedAt) { }

    public static final class ProjectNotFoundException extends RuntimeException { }

    public static final class ConfirmationRequiredException extends RuntimeException { }

    public static final class PersistenceIntegrityException extends RuntimeException { }

    public static final class MetadataConflictException extends RuntimeException {
        private final long expectedVersion;
        private final long currentVersion;

        public MetadataConflictException(long expectedVersion, long currentVersion) {
            super("project metadata version does not match");
            this.expectedVersion = expectedVersion;
            this.currentVersion = currentVersion;
        }

        public long expectedVersion() { return expectedVersion; }
        public long currentVersion() { return currentVersion; }
    }
}
