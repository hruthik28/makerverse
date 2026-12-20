package com.makerverse.platform.projects;

import com.makerverse.platform.persistence.DatabaseClockWatermark;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/** Executes bounded revision retention under the trusted DB-clock fence. */
@Component
public final class ProjectRevisionRetention {
    private final DatabaseClockWatermark clock;

    @Autowired
    public ProjectRevisionRetention(DataSource dataSource) {
        this(dataSource, Duration.ofSeconds(10));
    }

    public ProjectRevisionRetention(DataSource dataSource, Duration fenceWait) {
        this.clock = new DatabaseClockWatermark(Objects.requireNonNull(dataSource), Objects.requireNonNull(fenceWait));
    }

    public int cleanupExpired(UUID lineageId, UUID authorityEpoch, int batchLimit) {
        return execute(lineageId, authorityEpoch, batchLimit,
                "SELECT public.cleanup_expired_project_revisions(?, ?)");
    }

    /** Enforces the owner-approved count target within the SAVE transaction. */
    public int enforceCountCap(java.sql.Connection connection, java.time.Instant boundary,
                               UUID projectId, int batchLimit) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(boundary, "boundary");
        Objects.requireNonNull(projectId, "projectId");
        validateBatchLimit(batchLimit);
        try (var statement = connection.prepareStatement(
                "SELECT public.enforce_project_revision_cap(?, ?, ?)")) {
            statement.setTimestamp(1, java.sql.Timestamp.from(boundary));
            statement.setInt(2, batchLimit);
            statement.setObject(3, projectId);
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("revision cap enforcement returned no result");
                return result.getInt(1);
            }
        }
    }

    private int execute(UUID lineageId, UUID authorityEpoch, int batchLimit, String sql) {
        Objects.requireNonNull(lineageId, "lineageId");
        Objects.requireNonNull(authorityEpoch, "authorityEpoch");
        validateBatchLimit(batchLimit);
        return clock.withFencedSession(lineageId, authorityEpoch, session ->
                session.transaction((connection, boundary) -> {
                    try (var statement = connection.prepareStatement(sql)) {
                        statement.setTimestamp(1, java.sql.Timestamp.from(boundary));
                        statement.setInt(2, batchLimit);
                        try (var result = statement.executeQuery()) {
                            if (!result.next()) throw new SQLException("revision cleanup returned no result");
                            return result.getInt(1);
                        }
                    }
                }));
    }

    private static void validateBatchLimit(int batchLimit) {
        if (batchLimit < 1 || batchLimit > 500) {
            throw new IllegalArgumentException("revision cleanup batch limit must be 1..500");
        }
    }
}
