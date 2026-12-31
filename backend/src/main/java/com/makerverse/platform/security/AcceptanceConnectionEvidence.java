package com.makerverse.platform.security;

import java.sql.Connection;
import java.sql.SQLException;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Read-only, nonsecret connection evidence for the isolated acceptance service. */
@Component
@Profile("acceptance & !makerverse-disposable-e2e")
public final class AcceptanceConnectionEvidence implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(AcceptanceConnectionEvidence.class);
    private final DataSource dataSource;
    private final String configuredUser;

    public AcceptanceConnectionEvidence(DataSource dataSource,
            @Value("${MAKERVERSE_DATABASE_USER:}") String configuredUser) {
        this.dataSource = dataSource;
        this.configuredUser = configuredUser;
    }

    record Observation(boolean postgresDriver, boolean verifyFullConfigured,
                       boolean roleMatches, Boolean serverConnectionTls, boolean primary) { }

    static Observation inspect(Connection connection, String configuredUser) throws SQLException {
        var metadata = connection.getMetaData();
        boolean postgres = "PostgreSQL JDBC Driver".equals(metadata.getDriverName());
        boolean verifyFull = postgres && ProductionConfigurationValidator.validDatabaseUrl(metadata.getURL());
        // pg_stat_ssl describes the PostgreSQL-facing connection. A pooler may terminate
        // client TLS separately, so this value cannot establish client-to-pooler TLS.
        try (var query = connection.prepareStatement("""
                SELECT (current_user = ? OR current_user = split_part(?, '.', 1)),
                       (SELECT ssl FROM pg_stat_ssl WHERE pid = pg_backend_pid()),
                       NOT pg_is_in_recovery()
                """)) {
            query.setString(1, configuredUser);
            query.setString(2, configuredUser);
            try (var result = query.executeQuery()) {
                if (!result.next()) throw new SQLException("Connection evidence unavailable");
                return new Observation(postgres, verifyFull, result.getBoolean(1),
                        result.getObject(2, Boolean.class), result.getBoolean(3));
            }
        }
    }

    enum EndpointTls { VERIFIED, INVALID_CONFIG, CONNECT_FAILED, TLS_DECLINED, CA_UNAVAILABLE, HANDSHAKE_FAILED, PROBE_FAILED }

    /** Independently challenges the same PostgreSQL endpoint using the pinned CA and hostname validation. */
    static EndpointTls probeEndpointTls(String jdbcUrl) {
        if (jdbcUrl == null || !ProductionConfigurationValidator.validDatabaseUrl(jdbcUrl)) return EndpointTls.INVALID_CONFIG;
        EndpointTls failureStage = EndpointTls.CONNECT_FAILED;
        try {
            URI endpoint = URI.create(jdbcUrl.substring(5));
            String host = endpoint.getHost();
            int port = endpoint.getPort() == -1 ? 5432 : endpoint.getPort();
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), 5000);
                socket.setSoTimeout(5000);
                var output = new DataOutputStream(socket.getOutputStream());
                output.writeInt(8);
                output.writeInt(80877103); // PostgreSQL SSLRequest
                output.flush();
                failureStage = EndpointTls.TLS_DECLINED;
                if (new DataInputStream(socket.getInputStream()).read() != 'S') return EndpointTls.TLS_DECLINED;
                failureStage = EndpointTls.CA_UNAVAILABLE;
                var context = pinnedContext();
                failureStage = EndpointTls.HANDSHAKE_FAILED;
                try (var tls = (SSLSocket) context.getSocketFactory()
                        .createSocket(socket, host, port, true)) {
                    var parameters = tls.getSSLParameters();
                    parameters.setEndpointIdentificationAlgorithm("HTTPS");
                    tls.setSSLParameters(parameters);
                    tls.startHandshake();
                    return EndpointTls.VERIFIED;
                }
            }
        } catch (SSLHandshakeException failure) {
            return EndpointTls.HANDSHAKE_FAILED;
        } catch (IOException | GeneralSecurityException | RuntimeException failure) {
            return failureStage;
        }
    }

    private static SSLContext pinnedContext() throws IOException, GeneralSecurityException {
        var store = KeyStore.getInstance(KeyStore.getDefaultType());
        store.load(null, null);
        try (var input = Files.newInputStream(Path.of("/etc/makerverse/supabase-session-pooler-ca.crt"))) {
            var certificates = CertificateFactory.getInstance("X.509").generateCertificates(input);
            if (certificates.isEmpty()) throw new GeneralSecurityException("Pinned CA unavailable");
            int index = 0;
            for (var certificate : certificates) store.setCertificateEntry("ca-" + index++, certificate);
        }
        var trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        var context = SSLContext.getInstance("TLS");
        context.init(null, trust.getTrustManagers(), null);
        return context;
    }

    @Override
    public void run(ApplicationArguments args) {
        Thread.ofVirtual().name("acceptance-connection-evidence").start(this::collect);
    }

    private void collect() {
        try (var connection = dataSource.getConnection()) {
            var evidence = inspect(connection, configuredUser);
            EndpointTls endpointTls = evidence.postgresDriver() && evidence.verifyFullConfigured()
                    ? probeEndpointTls(connection.getMetaData().getURL()) : EndpointTls.INVALID_CONFIG;
            LOG.info("acceptance_connection_evidence postgresDriver={} verifyFullConfigured={} roleMatches={} postgresFacingTls={} primary={} endpointTls={}",
                    evidence.postgresDriver(), evidence.verifyFullConfigured(), evidence.roleMatches(),
                    evidence.serverConnectionTls(), evidence.primary(), endpointTls);
        } catch (SQLException | RuntimeException failure) {
            // Exception messages can contain connection addresses or credentials.
            LOG.warn("acceptance_connection_evidence unavailable");
        }
    }
}
