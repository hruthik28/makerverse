package com.makerverse.platform.security;

import com.makerverse.platform.persistence.DatabaseClockWatermark;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Adapts the existing durable database eligibility fence; it never substitutes application time. */
public final class DatabaseCursorTrustedClock implements CursorTokenVerifier.TrustedClock {
    private final DatabaseClockWatermark watermark;
    private final UUID lineageId;
    private final UUID authorityEpoch;

    public DatabaseCursorTrustedClock(DatabaseClockWatermark watermark, UUID lineageId, UUID authorityEpoch) {
        this.watermark = Objects.requireNonNull(watermark, "database clock watermark");
        this.lineageId = Objects.requireNonNull(lineageId, "database lineage");
        this.authorityEpoch = Objects.requireNonNull(authorityEpoch, "database authority epoch");
    }

    @Override
    public Instant eligibilityBoundary() {
        return watermark.withFencedSession(lineageId, authorityEpoch,
                session -> session.eligibilityBoundary());
    }
}
