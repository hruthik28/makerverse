package com.makerverse.identity;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;

/** Bounded cleanup for expired pending accounts and terminal mail envelopes. */
@Component
@Profile("!forward-recovery")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class AccountDataCleanup {
    private record RetentionBatch(int sessions, int preAuthSessions, int verificationTokens, int resetTokens) { }
    private final JdbcTemplate jdbc;
    public AccountDataCleanup(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Scheduled(fixedDelayString = "${makerverse.account.cleanup-delay-ms:3600000}")
    public void clean() {
        jdbc.queryForObject("SELECT * FROM cleanup_terminal_identity_records(?)", (rs, row) ->
                new RetentionBatch(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4)), 100);
        jdbc.update("""
                WITH expired AS (
                    SELECT id FROM app_user
                     WHERE registration_status='PENDING_VERIFICATION' AND registration_expires_at<=CURRENT_TIMESTAMP
                       AND NOT EXISTS (
                           SELECT 1 FROM email_verification_token t
                            WHERE t.user_id=app_user.id
                              AND LEAST(t.expires_at,COALESCE(t.used_at,'infinity'::TIMESTAMPTZ),
                                        COALESCE(t.revoked_at,'infinity'::TIMESTAMPTZ))
                                  > CURRENT_TIMESTAMP - INTERVAL '30 days'
                       )
                       AND NOT EXISTS (
                           SELECT 1 FROM password_reset_token t
                            WHERE t.user_id=app_user.id
                              AND LEAST(t.expires_at,COALESCE(t.used_at,'infinity'::TIMESTAMPTZ),
                                        COALESCE(t.revoked_at,'infinity'::TIMESTAMPTZ))
                                  > CURRENT_TIMESTAMP - INTERVAL '30 days'
                       )
                       AND NOT EXISTS (
                           SELECT 1 FROM auth_session s
                            WHERE s.user_id=app_user.id
                              AND LEAST(COALESCE(s.revoked_at,'infinity'::TIMESTAMPTZ),
                                        s.idle_expires_at,s.absolute_expires_at)
                                  > CURRENT_TIMESTAMP - INTERVAL '30 days'
                       )
                     ORDER BY registration_expires_at,id LIMIT 100 FOR UPDATE SKIP LOCKED
                )
                DELETE FROM app_user u USING expired e WHERE u.id=e.id
                """);
        jdbc.update("""
                UPDATE auth_email_outbox SET status='EXPIRED',encrypted_delivery_secret=NULL,lease_until=NULL,
                    last_failure_code='EXPIRED'
                 WHERE id IN (SELECT id FROM auth_email_outbox WHERE expires_at<=CURRENT_TIMESTAMP
                               AND status IN ('PENDING','SENDING') ORDER BY expires_at,id LIMIT 100)
                """);
        jdbc.update("""
                DELETE FROM auth_email_outbox WHERE id IN (
                    SELECT id FROM auth_email_outbox
                     WHERE status IN ('DELIVERED','FAILED','EXPIRED')
                       AND expires_at<CURRENT_TIMESTAMP - INTERVAL '7 days'
                     ORDER BY expires_at,id LIMIT 100
                )
                """);
    }
}
