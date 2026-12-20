package com.makerverse.platform.security;

import com.makerverse.identity.EmailOutboxDispatcher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.SimpleMailMessage;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end email dispatch against only the sanctioned disposable PostgreSQL and Mailpit services. */
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DATABASE_URL", matches = ".+")
@SpringBootTest(properties = {
        "spring.datasource.url=${MAKERVERSE_TEST_DATABASE_URL}",
        "spring.datasource.username=${MAKERVERSE_TEST_DATABASE_USER}",
        "spring.datasource.password=${MAKERVERSE_TEST_DATABASE_PASSWORD}",
        "spring.flyway.enabled=false",
        "spring.mail.host=${MAKERVERSE_TEST_SMTP_HOST:mailpit}",
        "spring.mail.port=${MAKERVERSE_TEST_SMTP_PORT:1025}",
        "makerverse.security.allowed-origin=https://auth-mailpit-test.makerverse.invalid",
        "makerverse.security.csrf.active-key-id=integration-v1",
        "makerverse.security.csrf.active-key=${MAKERVERSE_TEST_CSRF_KEY}",
        "makerverse.security.rate-limit.hmac-key=${MAKERVERSE_TEST_RATE_LIMIT_KEY}",
        "makerverse.email.outbox-key-id=integration-outbox-v1",
        "makerverse.email.outbox-key=${MAKERVERSE_TEST_OUTBOX_KEY}",
        "makerverse.email.dispatch.enabled=true",
        "makerverse.email.dispatch.poll-ms=3600000",
        "makerverse.email.public-origin=https://mailpit-test.makerverse.invalid",
        "makerverse.email.from=no-reply@makerverse.invalid"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class EmailOutboxMailpitPostgresIntegrationTest {
    private static final String ORIGIN = "https://auth-mailpit-test.makerverse.invalid";
    private static final String PASSWORD = "Mailpit-integration-password-6027";
    private static final String RESET_PASSWORD = "Mailpit-reset-password-6027";
    private static final String VERIFY_SUBJECT = "Verify your MAKERVERSE account";
    private static final String RESET_SUBJECT = "Reset your MAKERVERSE password";
    private static final Pattern VERIFY_LINK = Pattern.compile(
            "https://mailpit-test\\.makerverse\\.invalid/#/verify-email\\?token=([A-Za-z0-9_-]{43})");
    private static final Pattern RESET_LINK = Pattern.compile(
            "https://mailpit-test\\.makerverse\\.invalid/#/reset-password\\?token=([A-Za-z0-9_-]{43})");

    private final String email = "mailpit-" + UUID.randomUUID() + "@example.invalid";
    private final HttpClient mailpitClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @Autowired EmailOutboxDispatcher dispatcher;
    @MockitoSpyBean JavaMailSender mailSender;

    @BeforeEach
    void requireDisposableMailpit() throws Exception {
        assertTrue(System.getenv("MAKERVERSE_TEST_MAILPIT_API") != null
                        && !System.getenv("MAKERVERSE_TEST_MAILPIT_API").isBlank(),
                "Mailpit integration requires the sanctioned disposable test profile");
        JsonNode mailbox = mailpitGet("/api/v1/messages?start=0&limit=1");
        assertNotNull(mailbox.path("messages"), "Mailpit API did not return a message list");
    }

    @AfterEach
    void deleteOnlyMessagesCreatedForThisTestAndRemoveAccount() throws Exception {
        try {
            List<String> ids = messageIdsFor(email);
            if (!ids.isEmpty()) {
                var requestBody = mapper.createObjectNode();
                var messageIds = requestBody.putArray("IDs");
                ids.forEach(messageIds::add);
                HttpRequest request = HttpRequest.newBuilder(mailpitUri("/api/v1/messages"))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .method("DELETE", HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                        .build();
                HttpResponse<String> response = mailpitClient.send(request, HttpResponse.BodyHandlers.ofString());
                assertEquals(200, response.statusCode(), "Mailpit test message cleanup failed");
            }
        } finally {
            jdbc.update("DELETE FROM app_user WHERE email_normalized=?", email);
        }
    }

    @Test
    void verificationAndPasswordResetMessagesAreDispatchedAndSecretsErased() throws Exception {
        var bootstrap = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String anonymousCsrf = com.jayway.jsonpath.JsonPath.read(bootstrap.getContentAsString(), "$.csrfToken");
        var registration = mvc.perform(post("/api/v1/auth/registrations")
                        .header("Origin", ORIGIN).header("X-CSRF-TOKEN", anonymousCsrf)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(mapper.createObjectNode().put("email", email).put("password", PASSWORD))))
                .andExpect(status().isAccepted()).andReturn().getResponse();
        assertFalse(registration.getContentAsString().contains(PASSWORD), "registration response exposed a credential");

        UUID verificationOutboxId = pendingOutboxId("VERIFY_EMAIL");
        assertNotNull(verificationOutboxId, "verification flow did not queue an outbox row");
        assertNotNull(ciphertext(verificationOutboxId), "verification token was not encrypted in the outbox");
        dispatcher.dispatchOne();

        String verificationMessageId = awaitMailpitMessageId(VERIFY_SUBJECT);
        String verificationRaw = mailpitGetText("/api/v1/message/" + verificationMessageId + "/raw");
        assertTrue(verificationRaw.contains("To: " + email), "verification message recipient did not match");
        assertTrue(verificationRaw.contains("Subject: " + VERIFY_SUBJECT), "verification message subject did not match");
        assertTrue(verificationRaw.contains("Use this one-time link to verify your account. It expires in 24 hours:"),
                "verification message instructions did not match");
        String verificationToken = extractToken(VERIFY_LINK, verificationRaw, "verification link structure was invalid");
        assertEquals("DELIVERED", outboxStatus(verificationOutboxId), "verification message was not marked delivered");
        assertNull(ciphertext(verificationOutboxId), "delivered verification ciphertext was not erased");

        var verified = mvc.perform(post("/api/v1/auth/registrations/verify")
                        .header("Origin", ORIGIN).header("X-CSRF-TOKEN", anonymousCsrf)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(mapper.createObjectNode().put("token", verificationToken))))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertEquals("ACTIVE", jdbc.queryForObject(
                "SELECT registration_status FROM app_user WHERE email_normalized=?", String.class, email));
        var sessionCookie = verified.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        String authenticatedCsrf = com.jayway.jsonpath.JsonPath.read(verified.getContentAsString(), "$.csrfToken");

        mvc.perform(post("/api/v1/auth/password/reset-requests")
                        .header("Origin", ORIGIN).header("X-CSRF-TOKEN", authenticatedCsrf).cookie(sessionCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(mapper.createObjectNode().put("email", email))))
                .andExpect(status().isAccepted());
        UUID resetOutboxId = pendingOutboxId("PASSWORD_RESET");
        assertNotNull(resetOutboxId, "password-reset flow did not queue an outbox row");
        assertNotNull(ciphertext(resetOutboxId), "reset token was not encrypted in the outbox");
        dispatcher.dispatchOne();

        String resetMessageId = awaitMailpitMessageId(RESET_SUBJECT);
        String resetRaw = mailpitGetText("/api/v1/message/" + resetMessageId + "/raw");
        assertTrue(resetRaw.contains("To: " + email), "password-reset message recipient did not match");
        assertTrue(resetRaw.contains("Subject: " + RESET_SUBJECT), "password-reset message subject did not match");
        assertTrue(resetRaw.contains("Use this one-time link to reset your password. It expires in 30 minutes:"),
                "password-reset message instructions did not match");
        String resetToken = extractToken(RESET_LINK, resetRaw, "password-reset link structure was invalid");
        assertEquals("DELIVERED", outboxStatus(resetOutboxId), "password-reset message was not marked delivered");
        assertNull(ciphertext(resetOutboxId), "delivered password-reset ciphertext was not erased");

        mvc.perform(post("/api/v1/auth/password/resets")
                        .header("Origin", ORIGIN).header("X-CSRF-TOKEN", authenticatedCsrf).cookie(sessionCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(mapper.createObjectNode()
                                .put("token", resetToken).put("newPassword", RESET_PASSWORD))))
                .andExpect(status().isNoContent());
        assertEquals(0, jdbc.queryForObject(
                "SELECT count(*) FROM auth_session s JOIN app_user u ON u.id=s.user_id WHERE u.email_normalized=? AND s.revoked_at IS NULL",
                Integer.class, email));
    }

    @Test
    void transientSmtpFailureRetriesOnceThenDeliversWithoutDuplicateMessage() throws Exception {
        var bootstrap = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String anonymousCsrf = com.jayway.jsonpath.JsonPath.read(bootstrap.getContentAsString(), "$.csrfToken");
        mvc.perform(post("/api/v1/auth/registrations")
                        .header("Origin", ORIGIN).header("X-CSRF-TOKEN", anonymousCsrf)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(mapper.createObjectNode().put("email", email).put("password", PASSWORD))))
                .andExpect(status().isAccepted());

        UUID outboxId = pendingOutboxId("VERIFY_EMAIL");
        assertNotNull(ciphertext(outboxId), "queued verification token must remain encrypted before delivery");
        doThrow(new MailSendException("transient SMTP failure"))
                .doCallRealMethod().when(mailSender).send(any(SimpleMailMessage.class));

        dispatcher.dispatchOne();
        assertEquals(1, attemptCount(outboxId), "first SMTP failure must consume one attempt");
        assertEquals("PENDING", outboxStatus(outboxId), "transient SMTP failure must return the row to PENDING");
        assertEquals("DELIVERY_RETRY", lastFailureCode(outboxId));
        assertTrue(hasFutureRetryTime(outboxId), "retry must observe configured backoff before becoming eligible");
        assertNotNull(ciphertext(outboxId), "retryable message ciphertext must remain available for retry");

        dispatcher.dispatchOne();
        assertEquals(1, attemptCount(outboxId), "dispatcher must not claim a message before retry eligibility");
        verify(mailSender, times(1)).send(any(SimpleMailMessage.class));

        jdbc.update("UPDATE auth_email_outbox SET available_at=CURRENT_TIMESTAMP WHERE id=? AND status='PENDING'", outboxId);
        dispatcher.dispatchOne();
        assertEquals(2, attemptCount(outboxId), "eligible retry must consume exactly one additional attempt");
        assertEquals("DELIVERED", outboxStatus(outboxId), "successful retry must mark the message delivered");
        assertNull(ciphertext(outboxId), "successful delivery must erase the encrypted token");
        verify(mailSender, times(2)).send(any(SimpleMailMessage.class));
        awaitMailpitMessageId(VERIFY_SUBJECT);
        assertEquals(1, messageIdsFor(email).size(), "only the successful SMTP attempt must appear in Mailpit");
    }

    private UUID pendingOutboxId(String kind) {
        return jdbc.queryForObject("""
                SELECT o.id FROM auth_email_outbox o JOIN app_user u ON u.id=o.user_id
                 WHERE u.email_normalized=? AND o.message_kind=? AND o.status='PENDING'
                """, UUID.class, email, kind);
    }

    private byte[] ciphertext(UUID id) {
        return jdbc.queryForObject("SELECT encrypted_delivery_secret FROM auth_email_outbox WHERE id=?", byte[].class, id);
    }

    private String outboxStatus(UUID id) {
        return jdbc.queryForObject("SELECT status FROM auth_email_outbox WHERE id=?", String.class, id);
    }

    private int attemptCount(UUID id) {
        return jdbc.queryForObject("SELECT attempt_count FROM auth_email_outbox WHERE id=?", Integer.class, id);
    }

    private String lastFailureCode(UUID id) {
        return jdbc.queryForObject("SELECT last_failure_code FROM auth_email_outbox WHERE id=?", String.class, id);
    }

    private boolean hasFutureRetryTime(UUID id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT available_at>CURRENT_TIMESTAMP FROM auth_email_outbox WHERE id=?", Boolean.class, id));
    }

    private String awaitMailpitMessageId(String subject) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < deadline) {
            for (JsonNode message : mailpitGet("/api/v1/messages?start=0&limit=100").path("messages")) {
                if (!subject.equals(message.path("Subject").asText())) continue;
                for (JsonNode recipient : message.path("To")) {
                    if (email.equalsIgnoreCase(recipient.path("Address").asText())) return message.path("ID").asText();
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Expected account message was not received by the disposable Mailpit service");
    }

    private List<String> messageIdsFor(String recipient) throws Exception {
        List<String> ids = new ArrayList<>();
        for (JsonNode message : mailpitGet("/api/v1/messages?start=0&limit=100").path("messages")) {
            for (JsonNode address : message.path("To")) {
                if (recipient.equalsIgnoreCase(address.path("Address").asText())) ids.add(message.path("ID").asText());
            }
        }
        return ids;
    }

    private JsonNode mailpitGet(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(mailpitUri(path)).timeout(Duration.ofSeconds(5)).GET().build();
        HttpResponse<String> response = mailpitClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), "Mailpit API request failed");
        return mapper.readTree(response.body());
    }

    private String mailpitGetText(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(mailpitUri(path)).timeout(Duration.ofSeconds(5)).GET().build();
        HttpResponse<String> response = mailpitClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), "Mailpit message retrieval failed");
        return response.body();
    }

    private URI mailpitUri(String path) {
        String base = System.getenv("MAKERVERSE_TEST_MAILPIT_API");
        return URI.create(base + path);
    }

    private static String extractToken(Pattern linkPattern, String rawMessage, String failureMessage) {
        Matcher matcher = linkPattern.matcher(rawMessage);
        assertTrue(matcher.find(), failureMessage);
        return matcher.group(1);
    }
}
