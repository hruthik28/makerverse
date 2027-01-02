package com.makerverse.platform.persistence;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class DatabaseClockFenceFailureTest {
    @Test void discardsSessionWhenLockAcquisitionResponseIsLost() throws Exception {
        var source = mock(DataSource.class);
        var connection = mock(Connection.class);
        var statement = mock(java.sql.PreparedStatement.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenThrow(new SQLException("response lost"));
        var clock = new DatabaseClockWatermark(source, Duration.ofSeconds(1));
        assertThrows(DatabaseClockWatermark.ClockUnavailableException.class,
                () -> clock.withFencedSession(UUID.randomUUID(), UUID.randomUUID(), session -> null));
        verify(connection).abort(any());
        verify(connection).close();
    }

    @Test void reportsUncertainCleanupIfAbortFails() throws Exception {
        var source = mock(DataSource.class);
        var connection = mock(Connection.class);
        var statement = mock(java.sql.PreparedStatement.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenThrow(new SQLException("response lost"));
        doThrow(new SQLException("abort unavailable")).when(connection).abort(any());
        var clock = new DatabaseClockWatermark(source, Duration.ofSeconds(1));
        assertThrows(DatabaseClockWatermark.OutcomeUnknownException.class,
                () -> clock.withFencedSession(UUID.randomUUID(), UUID.randomUUID(), session -> null));
        verify(connection).close();
    }
}
