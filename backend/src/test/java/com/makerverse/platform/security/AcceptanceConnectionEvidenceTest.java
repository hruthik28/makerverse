package com.makerverse.platform.security;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.net.ServerSocket;
import java.io.DataInputStream;
import java.util.concurrent.CompletableFuture;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AcceptanceConnectionEvidenceTest {
    @Test
    void endpointProbeRequiresVerifiedConfigurationAndTlsSupport() throws Exception {
        assertEquals(AcceptanceConnectionEvidence.EndpointTls.INVALID_CONFIG,
                AcceptanceConnectionEvidence.probeEndpointTls("jdbc:postgresql://localhost/db?sslmode=require"));
        try (var server = new ServerSocket(0)) {
            var request = CompletableFuture.supplyAsync(() -> {
                try (var socket = server.accept()) {
                    var input = new DataInputStream(socket.getInputStream());
                    int length = input.readInt();
                    int code = input.readInt();
                    socket.getOutputStream().write('N');
                    return length == 8 && code == 80877103;
                } catch (Exception failure) {
                    throw new RuntimeException(failure);
                }
            });
            assertEquals(AcceptanceConnectionEvidence.EndpointTls.TLS_DECLINED, AcceptanceConnectionEvidence.probeEndpointTls(
                    "jdbc:postgresql://localhost:" + server.getLocalPort() + "/db?sslmode=verify-full"));
            assertTrue(request.get(5, java.util.concurrent.TimeUnit.SECONDS));
        }
    }

    @Test
    void distinguishesVerifiedClientConfigurationFromServerFacingTls() throws Exception {
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        PreparedStatement query = mock(PreparedStatement.class);
        ResultSet result = mock(ResultSet.class);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getDriverName()).thenReturn("PostgreSQL JDBC Driver");
        when(metadata.getURL()).thenReturn("jdbc:postgresql://pool.example.org/app?sslmode=verify-full");
        when(connection.prepareStatement(anyString())).thenReturn(query);
        when(query.executeQuery()).thenReturn(result);
        when(result.next()).thenReturn(true);
        when(result.getBoolean(1)).thenReturn(true);
        when(result.getObject(2, Boolean.class)).thenReturn(false);
        when(result.getBoolean(3)).thenReturn(true);
        var evidence = AcceptanceConnectionEvidence.inspect(connection, "runtime.project");
        assertTrue(evidence.verifyFullConfigured());
        assertEquals(Boolean.FALSE, evidence.serverConnectionTls());
        assertTrue(evidence.roleMatches());
        verify(query).setString(1, "runtime.project");
        verify(query).setString(2, "runtime.project");
        verify(query).close();
    }

    @Test
    void rejectsNonVerifyingMetadataAndHandlesMissingEvidence() throws Exception {
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        PreparedStatement query = mock(PreparedStatement.class);
        ResultSet result = mock(ResultSet.class);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getDriverName()).thenReturn("PostgreSQL JDBC Driver");
        when(metadata.getURL()).thenReturn("jdbc:postgresql://pool.example.org/app?sslmode=require");
        when(connection.prepareStatement(anyString())).thenReturn(query);
        when(query.executeQuery()).thenReturn(result);
        when(result.next()).thenReturn(true, false);
        assertFalse(AcceptanceConnectionEvidence.inspect(connection, "runtime").verifyFullConfigured());
        assertThrows(SQLException.class, () -> AcceptanceConnectionEvidence.inspect(connection, "runtime"));
    }

    @Test
    void unavailableDatabaseDoesNotPreventStartup() throws Exception {
        DataSource source = mock(DataSource.class);
        when(source.getConnection()).thenThrow(new SQLException("sensitive connection details"));
        assertDoesNotThrow(() -> new AcceptanceConnectionEvidence(source, "runtime").run(null));
    }
}
