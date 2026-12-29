package com.makerverse.identity;

import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Purge expired local guest designs through the existing owner-scoped deletion contract.
 * Retain identity tombstones and mutation audit records required by the normal schema.
 */
@Component
@Profile("local-guest & !production")
@ConditionalOnProperty(name = "MAKERVERSE_GUEST_ENABLED", havingValue = "true")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class GuestDataCleanup {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    public GuestDataCleanup(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    @Scheduled(fixedDelay = 60000)
    public void clean() {
        transactions.executeWithoutResult(status -> {
            var guests = jdbc.query("""
                    SELECT id FROM app_user WHERE guest_expires_at<=CURRENT_TIMESTAMP AND disabled_at IS NULL
                    ORDER BY guest_expires_at,id LIMIT 25 FOR UPDATE SKIP LOCKED
                    """, (rs, row) -> rs.getObject(1, java.util.UUID.class));
            for (var guest : guests) {
                var projects = jdbc.query("SELECT id,metadata_version FROM project WHERE owner_user_id=?",
                        (rs, row) -> new Project(rs.getObject(1, java.util.UUID.class), rs.getLong(2)), guest);
                for (var project : projects) {
                    jdbc.queryForObject("SELECT outcome FROM permanently_delete_owned_project(?,?,?,true)",
                            String.class, guest, project.id(), project.version());
                }
                jdbc.update("UPDATE auth_session SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND revoked_at IS NULL", guest);
                jdbc.update("UPDATE app_user SET disabled_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP WHERE id=?", guest);
            }
        });
    }
    private record Project(java.util.UUID id, long version) { }
}
