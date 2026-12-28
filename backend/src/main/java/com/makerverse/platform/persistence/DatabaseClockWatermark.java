package com.makerverse.platform.persistence;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Holds one PostgreSQL session advisory fence from durable boundary issuance
 * through business commit or confirmed rollback. The migration intentionally
 * leaves a new lineage fenced; this class never bootstraps one from emptiness.
 */
public final class DatabaseClockWatermark {
    private static final int LOCK_NAMESPACE = 0x4d565252;
    private static final int LOCK_KEY = 0x434c4f43;
    private static final Duration MAX_CLOCK_SKEW = Duration.ofMillis(100);
    private final DataSource dataSource;
    private final Duration lockWait;
    // The database fence is global. Avoid occupying every pool connection while
    // local callers wait for the same fence. Other processes still use the DB lock.
    private static final WeakHashMap<DataSource, Semaphore> ADMISSION = new WeakHashMap<>();
    private final Semaphore admission;

    public DatabaseClockWatermark(DataSource dataSource, Duration lockWait) {
        this.dataSource = Objects.requireNonNull(dataSource);
        this.lockWait = Objects.requireNonNull(lockWait);
        if (lockWait.isNegative() || lockWait.isZero()) throw new IllegalArgumentException("lockWait must be positive");
        synchronized (ADMISSION) {
            this.admission = ADMISSION.computeIfAbsent(dataSource, ignored -> new Semaphore(1, true));
        }
    }

    /** Issues durable E, then executes work under the same session fence until commit/rollback is known. */
    public <T> T inFencedTransaction(UUID lineageId, UUID authorityEpoch, Work<T> work) {
        return withFencedSession(lineageId, authorityEpoch, session -> session.transaction(work));
    }

    /**
     * Issues one durable E and keeps the global session fence while the caller performs
     * multiple individually durable transactions. Intended for intent admission,
     * business commit, and reconciliation sequences that must exclude stale writers.
     */
    public <T> T withFencedSession(UUID lineageId, UUID authorityEpoch, SessionWork<T> work) {
        Objects.requireNonNull(lineageId);
        Objects.requireNonNull(authorityEpoch);
        Objects.requireNonNull(work);
        try {
            if (!admission.tryAcquire(lockWait.toNanos(), TimeUnit.NANOSECONDS))
                throw new ClockUnavailableException("local clock admission timed out");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new ClockUnavailableException("local clock admission was interrupted", interrupted);
        }
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(true);
            acquireSessionFence(connection);
            try {
                verifyClockTrust(connection);
                Instant eligibilityBoundary = advanceDurably(connection, lineageId, authorityEpoch);
                verifyClockTrust(connection);
                return work.execute(new FencedSession(connection, eligibilityBoundary));
            } finally {
                // Session unlock is intentionally after a confirmed business outcome.
                try (var statement = connection.prepareStatement("SELECT pg_advisory_unlock(?, ?)")) {
                    statement.setInt(1, LOCK_NAMESPACE);
                    statement.setInt(2, LOCK_KEY);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next() || !result.getBoolean(1)) {
                            throw new SQLException("database clock session fence was not held at release");
                        }
                    }
                } catch (SQLException unlockFailure) {
                    // Closing the physical PostgreSQL session releases its session lock.
                    try {
                        connection.abort(Runnable::run);
                    } catch (SQLException abortFailure) {
                        unlockFailure.addSuppressed(abortFailure);
                    }
                    throw new OutcomeUnknownException("clock fence release is uncertain", unlockFailure);
                }
            }
        } catch (SQLException failure) {
            throw unavailable("database clock authority is unavailable", failure);
        } finally {
            admission.release();
        }
    }

    public final class FencedSession {
        private final Connection connection;
        private final Instant eligibilityBoundary;

        private FencedSession(Connection connection, Instant eligibilityBoundary) {
            this.connection = connection;
            this.eligibilityBoundary = eligibilityBoundary;
        }

        public Instant eligibilityBoundary() { return eligibilityBoundary; }

        /** Each transaction is settled before returning; the outer session fence remains held. */
        public <T> T transaction(Work<T> work) {
            Objects.requireNonNull(work);
            boolean started = false;
            try {
                connection.setAutoCommit(false);
                started = true;
                T value = work.execute(connection, eligibilityBoundary);
                verifyClockTrust(connection);
                try {
                    connection.commit();
                } catch (SQLException commitFailure) {
                    throw new OutcomeUnknownException("business commit outcome is unknown", commitFailure);
                }
                started = false;
                try {
                    connection.setAutoCommit(true);
                } catch (SQLException resetFailure) {
                    // Commit returned successfully. Do not misclassify that durable result as a
                    // rollback merely because this pooled session could not be reset; callers
                    // must reconcile from the atomically persisted receipt/intent evidence.
                    throw new OutcomeUnknownException("business commit succeeded but session reset is uncertain", resetFailure);
                }
                return value;
            } catch (RuntimeException | SQLException failure) {
                if (started) {
                    try {
                        connection.rollback();
                        started = false;
                        connection.setAutoCommit(true);
                    } catch (SQLException rollbackFailure) {
                        failure.addSuppressed(rollbackFailure);
                        throw new OutcomeUnknownException("business rollback outcome is unknown", failure);
                    }
                }
                if (failure instanceof OutcomeUnknownException unknown) throw unknown;
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw unavailable("fenced business transaction failed and was rolled back", failure);
            }
        }
    }

    private void acquireSessionFence(Connection connection) throws SQLException {
        long deadline = System.nanoTime() + lockWait.toNanos();
        do {
            try (var statement = connection.prepareStatement("SELECT pg_try_advisory_lock(?, ?)")) {
                statement.setInt(1, LOCK_NAMESPACE);
                statement.setInt(2, LOCK_KEY);
                try (ResultSet result = statement.executeQuery()) {
                    if (result.next() && result.getBoolean(1)) return;
                }
            }
            if (System.nanoTime() >= deadline) throw new ClockUnavailableException("clock issuance fence timed out");
            try {
                Thread.sleep(Math.min(25L, Math.max(1L, lockWait.toMillis())));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new ClockUnavailableException("clock issuance fence was interrupted", interrupted);
            }
        } while (true);
    }

    private Instant advanceDurably(Connection connection, UUID lineageId, UUID authorityEpoch) throws SQLException {
        try (var statement = connection.prepareStatement(
                "SELECT public.advance_database_clock_watermark(?, ?)")) {
            statement.setObject(1, lineageId);
            statement.setObject(2, authorityEpoch);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("clock function returned no boundary");
                return result.getTimestamp(1).toInstant();
            }
        }
    }

    /** App time challenges PostgreSQL trust; it never supplies eligibility time. */
    private void verifyClockTrust(Connection connection) throws SQLException {
        Instant appBefore = Instant.now();
        Instant databaseTime;
        boolean replica;
        try (var statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT pg_is_in_recovery(), clock_timestamp()")) {
            if (!result.next()) throw new SQLException("clock health query returned no row");
            replica = result.getBoolean(1);
            databaseTime = result.getTimestamp(2).toInstant();
        }
        Instant appAfter = Instant.now();
        Instant appMidpoint = appBefore.plusNanos(Duration.between(appBefore, appAfter).toNanos() / 2);
        Duration observedSkew = Duration.between(appMidpoint, databaseTime).abs();
        if (replica || observedSkew.compareTo(MAX_CLOCK_SKEW) > 0) {
            throw new ClockUnavailableException("database primary clock trust is outside the approved bound");
        }
    }

    private static ClockUnavailableException unavailable(String message, Throwable cause) {
        return new ClockUnavailableException(message, cause);
    }

    @FunctionalInterface
    public interface Work<T> {
        T execute(Connection connection, Instant eligibilityBoundary) throws SQLException;
    }

    @FunctionalInterface
    public interface SessionWork<T> {
        T execute(FencedSession session);
    }

    public static class ClockUnavailableException extends RuntimeException {
        public ClockUnavailableException(String message) { super(message); }
        public ClockUnavailableException(String message, Throwable cause) { super(message, cause); }
    }

    public static final class OutcomeUnknownException extends ClockUnavailableException {
        public OutcomeUnknownException(String message, Throwable cause) { super(message, cause); }
    }
}
