package com.makerverse.platform.projects;

import com.makerverse.platform.persistence.DatabaseClockWatermark;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/** Bounded cleanup for expired project mutation receipts under the trusted database-clock fence. */
@Component
public class ProjectReceiptRetention {
    private static final int MAX_FENCE_ATTEMPTS = 4;
    private final DatabaseClockWatermark clock;

    @Autowired
    public ProjectReceiptRetention(DataSource dataSource) {
        this(dataSource, Duration.ofSeconds(10));
    }

    ProjectReceiptRetention(DataSource dataSource, Duration fenceWait) {
        this.clock = new DatabaseClockWatermark(Objects.requireNonNull(dataSource), Objects.requireNonNull(fenceWait));
    }

    public int cleanupExpiredSaveReceipts(UUID lineageId, UUID authorityEpoch, int batchLimit) {
        validateBatchLimit(batchLimit);
        int deleted = 0;
        // The receipt guard requires a recently issued durable watermark for each
        // deletion. A large DELETE can outlive that freshness window. Issue a
        // fresh fenced boundary per row; the caller's batch limit still bounds
        // total work, and a retry safely resumes after any partial progress.
        while (deleted < batchLimit) {
            int count = deleteOneExpiredSaveReceipt(lineageId, authorityEpoch);
            if (count == 0) break;
            deleted += count;
        }
        return deleted;
    }

    private int deleteOneExpiredSaveReceipt(UUID lineageId, UUID authorityEpoch) {
        for (int attempt = 1; ; attempt++) {
            try {
                return execute(lineageId, authorityEpoch, (connection, boundary) -> {
                try (PreparedStatement statement = connection.prepareStatement("""
                    WITH expired AS (
                        SELECT id FROM idempotency_record
                         WHERE expires_at <= LEAST(?, clock_timestamp())
                         ORDER BY expires_at, id
                         LIMIT 1
                    )
                    DELETE FROM idempotency_record r USING expired e
                     WHERE r.id=e.id AND r.expires_at <= ?
                    """)) {
                    statement.setTimestamp(1, java.sql.Timestamp.from(boundary));
                    statement.setTimestamp(2, java.sql.Timestamp.from(boundary));
                    return statement.executeUpdate();
                }
                });
            } catch (DatabaseClockWatermark.ClockUnavailableException failure) {
                // The guard may reject an otherwise expired row if the durable
                // watermark aged out before the delete. Retry with a newly issued
                // fence only after a confirmed rollback; unknown outcomes propagate.
                if (failure instanceof DatabaseClockWatermark.OutcomeUnknownException
                        || attempt >= MAX_FENCE_ATTEMPTS || !isReceiptGuardRejection(failure.getCause())) {
                    throw failure;
                }
            }
        }
    }

    private static boolean isReceiptGuardRejection(Throwable cause) {
        return cause instanceof SQLException sql && "55000".equals(sql.getSQLState())
                && sql.getMessage() != null
                && sql.getMessage().contains("live SAVE idempotency receipt cannot be deleted");
    }

    public int cleanupExpiredOperationReceipts(UUID lineageId, UUID authorityEpoch, int batchLimit) {
        validateBatchLimit(batchLimit);
        return execute(lineageId, authorityEpoch, (connection, boundary) -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT public.cleanup_expired_project_operation_receipts(?)")) {
                statement.setInt(1, batchLimit);
                try (var result = statement.executeQuery()) {
                    if (!result.next()) throw new SQLException("receipt cleanup returned no result");
                    return result.getInt(1);
                }
            }
        });
    }

    private int execute(UUID lineageId, UUID authorityEpoch, DatabaseClockWatermark.Work<Integer> cleanup) {
        Objects.requireNonNull(lineageId, "lineageId");
        Objects.requireNonNull(authorityEpoch, "authorityEpoch");
        return clock.inFencedTransaction(lineageId, authorityEpoch, cleanup);
    }

    private static void validateBatchLimit(int batchLimit) {
        if (batchLimit < 1 || batchLimit > 500) {
            throw new IllegalArgumentException("receipt cleanup batch limit must be 1..500");
        }
    }
}
