package com.makerverse.platform.projects;

import com.makerverse.platform.persistence.DatabaseClockWatermark;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProjectReceiptRetentionJobTest {
    private static final UUID LINEAGE = UUID.fromString("5448a7b6-bb1a-4477-9b96-477fa559c4a2");
    private static final UUID EPOCH = UUID.fromString("4b432229-521f-47fa-a1c4-23b610319159");

    @Test
    void configuredJobRunsBothCleanupDomainsWithBoundedBatches() {
        ProjectReceiptRetention retention = mock(ProjectReceiptRetention.class);
        when(retention.cleanupExpiredSaveReceipts(LINEAGE, EPOCH, 100)).thenReturn(2);
        when(retention.cleanupExpiredOperationReceipts(LINEAGE, EPOCH, 100)).thenReturn(1);

        new ProjectReceiptRetentionJob(retention, LINEAGE.toString(), EPOCH.toString()).cleanExpiredReceipts();

        verify(retention).cleanupExpiredSaveReceipts(LINEAGE, EPOCH, 100);
        verify(retention).cleanupExpiredOperationReceipts(LINEAGE, EPOCH, 100);
    }

    @Test
    void jobStaysInactiveWithoutProvisionedClockAuthority() {
        ProjectReceiptRetention retention = mock(ProjectReceiptRetention.class);

        new ProjectReceiptRetentionJob(retention, "", "").cleanExpiredReceipts();

        verifyNoInteractions(retention);
    }

    @Test
    void partialOrMalformedClockAuthorityFailsConstruction() {
        ProjectReceiptRetention retention = mock(ProjectReceiptRetention.class);

        assertThrows(IllegalArgumentException.class,
                () -> new ProjectReceiptRetentionJob(retention, LINEAGE.toString(), ""));
        assertThrows(IllegalArgumentException.class,
                () -> new ProjectReceiptRetentionJob(retention, "not-a-uuid", EPOCH.toString()));
    }

    @Test
    void unavailableTrustedClockStopsTheCleanupRun() {
        ProjectReceiptRetention retention = mock(ProjectReceiptRetention.class);
        when(retention.cleanupExpiredSaveReceipts(LINEAGE, EPOCH, 100))
                .thenThrow(new DatabaseClockWatermark.ClockUnavailableException("unavailable"));

        new ProjectReceiptRetentionJob(retention, LINEAGE.toString(), EPOCH.toString()).cleanExpiredReceipts();

        verify(retention).cleanupExpiredSaveReceipts(LINEAGE, EPOCH, 100);
        verify(retention, never()).cleanupExpiredOperationReceipts(LINEAGE, EPOCH, 100);
    }
}
