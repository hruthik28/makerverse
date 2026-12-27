package com.makerverse.platform.projects;

import com.makerverse.platform.persistence.DatabaseClockWatermark;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;

import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Hourly bounded receipt cleanup; clock authority identifiers come only from deployment configuration. */
@Component
@Profile("!forward-recovery")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class ProjectReceiptRetentionJob {
    private static final Logger LOG = Logger.getLogger(ProjectReceiptRetentionJob.class.getName());
    private static final int BATCH_LIMIT = 100;

    private final ProjectReceiptRetention retention;
    private final UUID lineageId;
    private final UUID authorityEpoch;

    public ProjectReceiptRetentionJob(
            ProjectReceiptRetention retention,
            @Value("${makerverse.database-clock.lineage-id:}") String lineage,
            @Value("${makerverse.database-clock.authority-epoch:}") String epoch) {
        this.retention = retention;
        if (lineage.isBlank() && epoch.isBlank()) {
            this.lineageId = null;
            this.authorityEpoch = null;
        } else if (lineage.isBlank() || epoch.isBlank()) {
            throw new IllegalArgumentException("both database clock lineage and authority epoch must be configured together");
        } else {
            try {
                this.lineageId = UUID.fromString(lineage);
                this.authorityEpoch = UUID.fromString(epoch);
            } catch (IllegalArgumentException malformed) {
                throw new IllegalArgumentException("database clock lineage and authority epoch must be UUIDs");
            }
        }
    }

    @Scheduled(fixedDelayString = "${makerverse.project.receipt-cleanup-delay-ms:3600000}")
    public void cleanExpiredReceipts() {
        if (lineageId == null) return; // No provisioned clock authority; cleanup remains inactive.
        try {
            retention.cleanupExpiredSaveReceipts(lineageId, authorityEpoch, BATCH_LIMIT);
            retention.cleanupExpiredOperationReceipts(lineageId, authorityEpoch, BATCH_LIMIT);
        } catch (DatabaseClockWatermark.ClockUnavailableException unavailable) {
            LOG.log(Level.WARNING, "Project receipt cleanup skipped because trusted database-clock authority is unavailable.");
        }
    }
}
