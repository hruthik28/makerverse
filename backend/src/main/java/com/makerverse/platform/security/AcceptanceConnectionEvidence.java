package com.makerverse.platform.security;

import java.net.Socket;
import java.sql.Connection;
import java.sql.SQLException;
import javax.net.ssl.SSLSocket;
import javax.sql.DataSource;
import org.postgresql.core.BaseConnection;
import org.postgresql.core.PGStream;
import org.postgresql.core.QueryExecutorBase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Read-only, acceptance-only observations. No URLs, credentials or certificates are logged. */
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

    enum ClientTls { PEER_CERT_PRESENT, PLAINTEXT, UNAVAILABLE }
    record Observation(boolean postgresDriver, boolean verifyFullConfigured, boolean roleMatches,
                       Boolean serverConnectionTls, boolean primary, ClientTls clientTls) { }

    static Observation inspect(Connection connection, String configuredUser) throws SQLException {
        var metadata = connection.getMetaData();
        boolean postgres = "PostgreSQL JDBC Driver".equals(metadata.getDriverName());
        boolean verifyFull = postgres && ProductionConfigurationValidator.validDatabaseUrl(metadata.getURL());
        ClientTls clientTls = postgres ? inspectClientSocket(connection) : ClientTls.UNAVAILABLE;
        // This view describes the PostgreSQL-facing leg, which may terminate at a pooler.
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
                        result.getObject(2, Boolean.class), result.getBoolean(3), clientTls);
            }
        }
    }

    /** pgjdbc 42.7 exposes the socket on PGStream but keeps the stream protected.
     * Inspect only the existing connection; an incompatible driver yields UNAVAILABLE.
     * Hostname verification is established separately by the validated verify-full policy.
     */
    private static ClientTls inspectClientSocket(Connection connection) {
        try {
            var executor = connection.unwrap(BaseConnection.class).getQueryExecutor();
            if (!(executor instanceof QueryExecutorBase)) return ClientTls.UNAVAILABLE;
            var field = QueryExecutorBase.class.getDeclaredField("pgStream");
            if (!field.trySetAccessible()) return ClientTls.UNAVAILABLE;
            var stream = (PGStream) field.get(executor);
            return stream == null ? ClientTls.UNAVAILABLE : inspectSocket(stream.getSocket());
        } catch (SQLException | ReflectiveOperationException | RuntimeException failure) {
            return ClientTls.UNAVAILABLE;
        }
    }

    static ClientTls inspectSocket(Socket socket) {
        if (socket == null) return ClientTls.UNAVAILABLE;
        if (!(socket instanceof SSLSocket tls)) return ClientTls.PLAINTEXT;
        try {
            var session = tls.getSession();
            return session.isValid() && session.getProtocol().startsWith("TLS")
                    && session.getPeerCertificates().length > 0 ? ClientTls.PEER_CERT_PRESENT : ClientTls.UNAVAILABLE;
        } catch (javax.net.ssl.SSLPeerUnverifiedException | RuntimeException failure) {
            return ClientTls.UNAVAILABLE;
        }
    }

    @Override public void run(ApplicationArguments args) {
        Thread.ofVirtual().name("acceptance-connection-evidence").start(this::collect);
    }

    private void collect() {
        try (var connection = dataSource.getConnection()) {
            var evidence = inspect(connection, configuredUser);
            LOG.info("acceptance_connection_evidence postgresDriver={} verifyFullConfigured={} roleMatches={} postgresFacingTls={} primary={} clientTls={}",
                    evidence.postgresDriver(), evidence.verifyFullConfigured(), evidence.roleMatches(),
                    evidence.serverConnectionTls(), evidence.primary(), evidence.clientTls());
        } catch (SQLException | RuntimeException failure) {
            LOG.warn("acceptance_connection_evidence unavailable");
        }
    }
}
