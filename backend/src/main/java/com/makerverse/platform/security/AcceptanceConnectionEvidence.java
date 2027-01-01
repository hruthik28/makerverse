package com.makerverse.platform.security;

import java.net.Socket;
import java.net.URI;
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
    enum Endpoint { SUPABASE_SHARED_SESSION, SUPABASE_SHARED_TRANSACTION,
        SUPABASE_DIRECT, SUPABASE_DEDICATED_TRANSACTION, OTHER, UNAVAILABLE }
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

    /** Classify the configured endpoint without logging hostnames or connection strings.
     * Port classification does not establish actual session affinity.
     */
    static Endpoint classifyEndpoint(String jdbcUrl) {
        try {
            if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:postgresql://")) return Endpoint.UNAVAILABLE;
            var uri = URI.create(jdbcUrl.substring(5));
            String host = uri.getHost();
            if (host == null) return Endpoint.UNAVAILABLE;
            host = host.toLowerCase(java.util.Locale.ROOT);
            int port = uri.getPort() == -1 ? 5432 : uri.getPort();
            if (host.endsWith(".pooler.supabase.com")) {
                if (port == 5432) return Endpoint.SUPABASE_SHARED_SESSION;
                if (port == 6543) return Endpoint.SUPABASE_SHARED_TRANSACTION;
            }
            if (host.matches("db\\.[a-z0-9]+\\.supabase\\.co")) {
                if (port == 5432) return Endpoint.SUPABASE_DIRECT;
                if (port == 6543) return Endpoint.SUPABASE_DEDICATED_TRANSACTION;
            }
            return Endpoint.OTHER;
        } catch (IllegalArgumentException invalid) {
            return Endpoint.UNAVAILABLE;
        }
    }

    @Override public void run(ApplicationArguments args) {
        Thread.ofVirtual().name("acceptance-connection-evidence").start(this::collect);
    }

    private void collect() {
        try (var connection = dataSource.getConnection()) {
            var evidence = inspect(connection, configuredUser);
            LOG.info("acceptance_connection_evidence postgresDriver={} verifyFullConfigured={} roleMatches={} postgresFacingTls={} primary={} clientTls={} endpoint={}",
                    evidence.postgresDriver(), evidence.verifyFullConfigured(), evidence.roleMatches(),
                    evidence.serverConnectionTls(), evidence.primary(), evidence.clientTls(),
                    classifyEndpoint(connection.getMetaData().getURL()));
        } catch (SQLException | RuntimeException failure) {
            LOG.warn("acceptance_connection_evidence unavailable");
        }
    }
}
