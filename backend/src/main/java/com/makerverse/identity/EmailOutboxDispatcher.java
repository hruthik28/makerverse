package com.makerverse.identity;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.support.TransactionTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** At-least-once SMTP dispatcher. It is disabled unless explicitly configured for a trusted SMTP service. */
@Component
@Profile("!forward-recovery")
@ConditionalOnProperty(name = "makerverse.email.dispatch.enabled", havingValue = "true")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class EmailOutboxDispatcher {
    private static final Logger log = LoggerFactory.getLogger(EmailOutboxDispatcher.class);
    private record Message(UUID id, UUID userId, String email, String kind, byte[] ciphertext,
                           String keyId, int attempt) { }
    private static final int MAX_ATTEMPTS = 8;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final JavaMailSender mailSender;
    private final DeliverySecretCipher cipher;
    private final String origin;
    private final String from;

    public EmailOutboxDispatcher(JdbcTemplate jdbc, TransactionTemplate transactions, JavaMailSender mailSender,
                                 DeliverySecretCipher cipher,
                                 @Value("${makerverse.email.public-origin:}") String origin,
                                 @Value("${makerverse.email.from:}") String from,
                                 org.springframework.core.env.Environment environment) {
        this.jdbc = jdbc;
        this.transactions = transactions;
        this.mailSender = mailSender;
        this.cipher = cipher;
        this.origin = validateOrigin(origin, environment.acceptsProfiles(
                org.springframework.core.env.Profiles.of("local-guest & !production")));
        if (from == null || from.isBlank() || from.length() > 254) throw new IllegalStateException("Email sender address is not configured");
        this.from = from;
    }

    @Scheduled(fixedDelayString = "${makerverse.email.dispatch.poll-ms:5000}")
    public void dispatchOne() {
        expireRows();
        Message message = transactions.execute(status -> claimOne());
        if (message == null) return;
        try {
            String token = cipher.decrypt(message.keyId(), message.ciphertext());
            String route = "VERIFY_EMAIL".equals(message.kind()) ? "/#/verify-email?token=" : "/#/reset-password?token=";
            String url = origin + route + token;
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(from);
            mail.setTo(message.email());
            mail.setSubject("VERIFY_EMAIL".equals(message.kind()) ? "Verify your MAKERVERSE account" : "Reset your MAKERVERSE password");
            mail.setText("VERIFY_EMAIL".equals(message.kind())
                    ? "Use this one-time link to verify your account. It expires in 24 hours:\n\n" + url
                    : "Use this one-time link to reset your password. It expires in 30 minutes:\n\n" + url);
            mailSender.send(mail);
            jdbc.update("""
                    UPDATE auth_email_outbox SET status='DELIVERED',delivered_at=CURRENT_TIMESTAMP,
                        encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code=NULL
                    WHERE id=? AND status='SENDING' AND attempt_count=?
                    """, message.id(), message.attempt());
        } catch (RuntimeException failure) {
            // Never log exception messages, addresses, tokens, or SMTP credentials.
            String category = failure instanceof org.springframework.mail.MailAuthenticationException ? "SMTP_AUTH"
                    : failure instanceof org.springframework.mail.MailSendException ? "SMTP_SEND"
                    : "DISPATCH_PROCESSING";
            log.warn("Email dispatch failed outboxId={} kind={} category={} attempt={}",
                    message.id(), message.kind(), category, message.attempt());
            retryOrFail(message);
        }
    }

    private Message claimOne() {
        List<Message> claimed = jdbc.query("""
                WITH candidate AS (
                    SELECT o.id FROM auth_email_outbox o
                     WHERE o.expires_at>CURRENT_TIMESTAMP AND
                       ((o.status='PENDING' AND o.available_at<=CURRENT_TIMESTAMP)
                        OR (o.status='SENDING' AND o.lease_until<=CURRENT_TIMESTAMP))
                       AND o.attempt_count<8
                    ORDER BY o.available_at,o.created_at,o.id
                     LIMIT 1 FOR UPDATE SKIP LOCKED
                )
                UPDATE auth_email_outbox o SET status='SENDING',attempt_count=o.attempt_count+1,
                    lease_until=CURRENT_TIMESTAMP + INTERVAL '2 minutes'
                  FROM candidate c, app_user u
                 WHERE o.id=c.id AND u.id=o.user_id AND u.disabled_at IS NULL
                RETURNING o.id,o.user_id,u.email_normalized,o.message_kind,o.encrypted_delivery_secret,
                          o.encryption_key_id,o.attempt_count
                """, (rs, row) -> new Message(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),
                rs.getString(3),rs.getString(4),rs.getBytes(5),rs.getString(6),rs.getInt(7)));
        return claimed.isEmpty()?null:claimed.getFirst();
    }

    private void expireRows() {
        jdbc.update("UPDATE auth_email_outbox o SET status='FAILED',encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code='ACCOUNT_DISABLED' FROM app_user u WHERE o.user_id=u.id AND u.disabled_at IS NOT NULL AND o.status IN ('PENDING','SENDING')");
        jdbc.update("UPDATE auth_email_outbox SET status='EXPIRED',encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code='EXPIRED' WHERE expires_at<=CURRENT_TIMESTAMP AND status IN ('PENDING','SENDING')");
        jdbc.update("UPDATE auth_email_outbox SET status='FAILED',encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code='DELIVERY_FAILED' WHERE status='SENDING' AND lease_until<=CURRENT_TIMESTAMP AND attempt_count>=8");
        jdbc.update("DELETE FROM auth_email_outbox WHERE expires_at<CURRENT_TIMESTAMP - INTERVAL '7 days' AND status IN ('DELIVERED','FAILED','EXPIRED')");
    }

    private void retryOrFail(Message message) {
        if (message.attempt() >= MAX_ATTEMPTS) {
            jdbc.update("UPDATE auth_email_outbox SET status='FAILED',encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code='DELIVERY_FAILED' WHERE id=? AND status='SENDING' AND attempt_count=?",
                    message.id(),message.attempt());
            log.error("Email delivery exhausted retries outboxId={} kind={}", message.id(), message.kind());
            return;
        }
        long delaySeconds=Math.min(900L,30L << Math.min(5,message.attempt()-1));
        jdbc.update("UPDATE auth_email_outbox SET status='PENDING',available_at=LEAST(expires_at,CURRENT_TIMESTAMP + (? * INTERVAL '1 second')),lease_until=NULL,last_failure_code='DELIVERY_RETRY' WHERE id=? AND status='SENDING' AND attempt_count=?",
                delaySeconds,message.id(),message.attempt());
    }

    static String validateOrigin(String value, boolean localDemo) {
        try {
            URI uri=URI.create(value);
            boolean loopback = localDemo && "http".equals(uri.getScheme()) && uri.getPort() > 0
                    && ("127.0.0.1".equals(uri.getHost()) || "localhost".equals(uri.getHost()));
            if ((!("https".equals(uri.getScheme()) || loopback)) || uri.getHost()==null || uri.getRawUserInfo()!=null
                    || uri.getRawQuery()!=null || uri.getRawFragment()!=null || !uri.getRawPath().isEmpty())
                throw new IllegalArgumentException();
            return uri.toASCIIString();
        } catch (RuntimeException invalid) { throw new IllegalStateException("A configured HTTPS email origin is required"); }
    }
}
