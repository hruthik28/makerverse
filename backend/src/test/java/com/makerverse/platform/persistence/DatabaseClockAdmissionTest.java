package com.makerverse.platform.persistence;

import org.junit.jupiter.api.Test;
import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DatabaseClockAdmissionTest {
    @Test
    void waitingCallersDoNotConsumePoolConnectionsAndFailureReleasesAdmission() throws Exception {
        DataSource source = mock(DataSource.class);
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        when(source.getConnection()).thenAnswer(invocation -> {
            entered.countDown();
            if (!release.await(5, TimeUnit.SECONDS)) throw new SQLException("test timeout");
            throw new SQLException("test failure");
        });
        var first = new DatabaseClockWatermark(source, Duration.ofSeconds(5));
        var second = new DatabaseClockWatermark(source, Duration.ofMillis(100));
        try (var executor = Executors.newSingleThreadExecutor()) {
            var running = executor.submit(() -> assertThrows(DatabaseClockWatermark.ClockUnavailableException.class,
                    () -> first.withFencedSession(UUID.randomUUID(), UUID.randomUUID(), session -> null)));
            try {
                assertTrue(entered.await(2, TimeUnit.SECONDS));
                assertThrows(DatabaseClockWatermark.ClockUnavailableException.class,
                        () -> second.withFencedSession(UUID.randomUUID(), UUID.randomUUID(), session -> null));
                verify(source, times(1)).getConnection();
            } finally { release.countDown(); }
            running.get(2, TimeUnit.SECONDS);
            assertThrows(DatabaseClockWatermark.ClockUnavailableException.class,
                    () -> second.withFencedSession(UUID.randomUUID(), UUID.randomUUID(), session -> null));
            verify(source, times(2)).getConnection();
        }
    }
}
