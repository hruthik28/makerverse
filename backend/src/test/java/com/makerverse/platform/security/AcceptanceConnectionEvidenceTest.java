package com.makerverse.platform.security;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.net.Socket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSession;
import java.security.cert.Certificate;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AcceptanceConnectionEvidenceTest {
    @Test
    void classifiesConfiguredEndpointsWithoutExposingTheirAddresses() {
        assertEquals(AcceptanceConnectionEvidence.Endpoint.SUPABASE_SHARED_SESSION,
                AcceptanceConnectionEvidence.classifyEndpoint("jdbc:postgresql://region.pooler.supabase.com:5432/app"));
        assertEquals(AcceptanceConnectionEvidence.Endpoint.SUPABASE_SHARED_TRANSACTION,
                AcceptanceConnectionEvidence.classifyEndpoint("jdbc:postgresql://region.pooler.supabase.com:6543/app"));
        assertEquals(AcceptanceConnectionEvidence.Endpoint.SUPABASE_DIRECT,
                AcceptanceConnectionEvidence.classifyEndpoint("jdbc:postgresql://db.abc.supabase.co/app"));
        assertEquals(AcceptanceConnectionEvidence.Endpoint.SUPABASE_DEDICATED_TRANSACTION,
                AcceptanceConnectionEvidence.classifyEndpoint("jdbc:postgresql://db.abc.supabase.co:6543/app"));
        assertEquals(AcceptanceConnectionEvidence.Endpoint.OTHER,
                AcceptanceConnectionEvidence.classifyEndpoint("jdbc:postgresql://region.pooler.supabase.com.example.org/app"));
        assertEquals(AcceptanceConnectionEvidence.Endpoint.UNAVAILABLE,
                AcceptanceConnectionEvidence.classifyEndpoint(null));
    }
    @Test
    void distinguishesPlaintextMissingAndVerifiedPeerSessions() throws Exception {
        assertEquals(AcceptanceConnectionEvidence.ClientTls.UNAVAILABLE, AcceptanceConnectionEvidence.inspectSocket(null));
        assertEquals(AcceptanceConnectionEvidence.ClientTls.PLAINTEXT, AcceptanceConnectionEvidence.inspectSocket(new Socket()));
        SSLSocket socket = mock(SSLSocket.class);
        SSLSession session = mock(SSLSession.class);
        when(socket.getSession()).thenReturn(session);
        when(session.isValid()).thenReturn(true);
        when(session.getProtocol()).thenReturn("TLSv1.3");
        when(session.getPeerCertificates()).thenReturn(new Certificate[]{mock(Certificate.class)});
        assertEquals(AcceptanceConnectionEvidence.ClientTls.PEER_CERT_PRESENT, AcceptanceConnectionEvidence.inspectSocket(socket));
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
