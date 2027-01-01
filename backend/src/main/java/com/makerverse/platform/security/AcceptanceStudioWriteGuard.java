package com.makerverse.platform.security;

import jakarta.annotation.PostConstruct;
import java.util.UUID;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Rejects incomplete acceptance write configuration. An approval reference is not itself an approval. */
@Component
@Profile("makerverse-authorized-studio-writes")
public final class AcceptanceStudioWriteGuard {
    private final Environment environment;
    private final JdbcTemplate jdbc;
    private final DataSource dataSource;
    private final String approval, lineage, epoch;

    public AcceptanceStudioWriteGuard(Environment environment, JdbcTemplate jdbc, DataSource dataSource,
            @Value("${MAKERVERSE_STUDIO_WRITE_APPROVAL_REF:}") String approval,
            @Value("${makerverse.database-clock.lineage-id:}") String lineage,
            @Value("${makerverse.database-clock.authority-epoch:}") String epoch) {
        this.environment = environment;
        this.jdbc = jdbc;
        this.dataSource = dataSource;
        this.approval = approval;
        this.lineage = lineage;
        this.epoch = epoch;
    }

    @PostConstruct
    public void verify() {
        if (!environment.matchesProfiles("production & acceptance")
                || environment.matchesProfiles("makerverse-disposable-e2e")
                || approval == null || !approval.matches("[A-Za-z0-9][A-Za-z0-9._:/-]{7,159}")) {
            throw new IllegalStateException("Acceptance studio write authorization is incomplete.");
        }
        final UUID expectedLineage, expectedEpoch;
        try {
            expectedLineage = canonicalId(lineage);
            expectedEpoch = canonicalId(epoch);
            if (expectedLineage.equals(expectedEpoch)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException | NullPointerException invalid) {
            throw new IllegalStateException("Acceptance studio clock identity is invalid.");
        }
        Boolean active = jdbc.queryForObject("""
                SELECT NOT pg_is_in_recovery() AND lifecycle_state='ACTIVE'
                  AND lineage_id=? AND authority_epoch=?
                  FROM public.database_clock_watermark WHERE singleton
                """, Boolean.class, expectedLineage, expectedEpoch);
        if (!Boolean.TRUE.equals(active))
            throw new IllegalStateException("Acceptance studio clock authority is not active.");
        try (var connection = dataSource.getConnection()) {
            var endpoint = AcceptanceConnectionEvidence.classifyEndpoint(connection.getMetaData().getURL());
            if (!allowsSessionFence(endpoint))
                throw new IllegalStateException("Acceptance studio writes require a session-capable database endpoint.");
            if (!secureForWrites(AcceptanceConnectionEvidence.inspect(connection,
                    environment.getProperty("MAKERVERSE_DATABASE_USER", ""))))
                throw new IllegalStateException("Acceptance studio database TLS or role evidence is incomplete.");
        } catch (SQLException failure) {
            throw new IllegalStateException("Acceptance studio database TLS evidence is unavailable.");
        }
    }

    // Endpoint mode is only a prerequisite. The custodian must still demonstrate
    // session affinity and lock contention before provisioning the clock.
    static boolean allowsSessionFence(AcceptanceConnectionEvidence.Endpoint endpoint) {
        return endpoint == AcceptanceConnectionEvidence.Endpoint.SUPABASE_SHARED_SESSION
                || endpoint == AcceptanceConnectionEvidence.Endpoint.SUPABASE_DIRECT;
    }

    static boolean secureForWrites(AcceptanceConnectionEvidence.Observation observation) {
        return observation.postgresDriver() && observation.verifyFullConfigured()
                && observation.roleMatches() && observation.primary()
                && Boolean.TRUE.equals(observation.serverConnectionTls())
                && observation.clientTls() == AcceptanceConnectionEvidence.ClientTls.PEER_CERT_PRESENT;
    }

    private static UUID canonicalId(String value) {
        UUID id = UUID.fromString(value);
        if (!id.toString().equalsIgnoreCase(value) || id.equals(new UUID(0, 0)))
            throw new IllegalArgumentException();
        return id;
    }
}
