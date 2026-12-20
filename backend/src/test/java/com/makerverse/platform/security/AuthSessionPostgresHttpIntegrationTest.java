package com.makerverse.platform.security;

import com.makerverse.platform.security.OpaqueTokenSupport;
import com.makerverse.identity.DeliverySecretCipher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real HTTP + real PostgreSQL lifecycle. Enable only against a disposable migrated test database. */
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DATABASE_URL", matches = ".+")
@SpringBootTest(properties = {
        "spring.datasource.url=${MAKERVERSE_TEST_DATABASE_URL}",
        "spring.datasource.username=${MAKERVERSE_TEST_DATABASE_USER}",
        "spring.datasource.password=${MAKERVERSE_TEST_DATABASE_PASSWORD}",
        "spring.flyway.enabled=false",
        "makerverse.security.allowed-origin=https://auth-test.makerverse.invalid",
        "makerverse.security.csrf.active-key-id=integration-v1",
        "makerverse.security.csrf.active-key=${MAKERVERSE_TEST_CSRF_KEY}",
        "makerverse.security.rate-limit.hmac-key=${MAKERVERSE_TEST_RATE_LIMIT_KEY}",
        "makerverse.email.outbox-key-id=integration-outbox-v1",
        "makerverse.email.outbox-key=${MAKERVERSE_TEST_OUTBOX_KEY}"
})
@AutoConfigureMockMvc
class AuthSessionPostgresHttpIntegrationTest {
    private String accountEmail;
    private static final String PASSWORD = "long-unique-test-password-8291";
    private static final String NEW_PASSWORD = "another-long-unique-password-8291";
    private static final String REGISTER_EMAIL = "step71-registration-integration@example.invalid";
    private final UUID userId = UUID.randomUUID();
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;

    @BeforeEach
    void insertActiveTestAccount() {
        accountEmail = "step71-" + UUID.randomUUID() + "@example.invalid";
        jdbc.update("""
                INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                    password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                """, userId, accountEmail, encoder.encode(PASSWORD));
    }

    @AfterEach
    void removeTestAccount() {
        jdbc.update("DELETE FROM app_user WHERE id=?", userId);
        jdbc.update("DELETE FROM app_user WHERE email_normalized=?", REGISTER_EMAIL);
    }

    @Test
    void csrfBootstrapLoginSessionRestoreAndLogoutUsePostgresqlState() throws Exception {
        var bootstrap = mvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse();
        String bootstrapBody = bootstrap.getContentAsString();
        String preAuthCookie = bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH").getValue();
        String anonymousCsrf = com.jayway.jsonpath.JsonPath.read(bootstrapBody, "$.csrfToken");

        var login = mvc.perform(post("/api/v1/auth/login")
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", anonymousCsrf)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + accountEmail + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.user.email").value(accountEmail))
                .andReturn().getResponse();
        var firstSessionCookie = login.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        String firstSessionToken = firstSessionCookie.getValue();
        String authenticatedCsrf = com.jayway.jsonpath.JsonPath.read(login.getContentAsString(), "$.csrfToken");
        assertNotEquals(preAuthCookie, firstSessionToken);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM pre_auth_session WHERE token_hash=?",
                Integer.class, OpaqueTokenSupport.hashToken(preAuthCookie)));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM auth_session WHERE token_hash=?",
                Integer.class, OpaqueTokenSupport.hashToken(firstSessionToken)));

        var rotated = mvc.perform(post("/api/v1/auth/login")
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", authenticatedCsrf)
                        .cookie(firstSessionCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + accountEmail + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse();
        var rotatedCookie = rotated.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        String sessionCookie = rotatedCookie.getValue();
        assertNotEquals(firstSessionToken, sessionCookie);
        String rotatedCsrf = com.jayway.jsonpath.JsonPath.read(rotated.getContentAsString(), "$.csrfToken");
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM auth_session WHERE token_hash=? AND revoked_at IS NOT NULL",
                Integer.class, OpaqueTokenSupport.hashToken(firstSessionToken)));

        mvc.perform(get("/api/v1/auth/session").cookie(rotatedCookie))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(userId.toString()));

        mvc.perform(post("/api/v1/auth/logout")
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", rotatedCsrf)
                        .cookie(rotatedCookie))
                .andExpect(status().isNoContent());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM auth_session WHERE token_hash=? AND revoked_at IS NOT NULL",
                Integer.class, OpaqueTokenSupport.hashToken(sessionCookie)));
        mvc.perform(get("/api/v1/auth/session")
                        .cookie(rotatedCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordAndUnknownIdentityHaveEquivalentAuthenticationFailures() throws Exception {
        var wrong = loginAttempt(accountEmail, "another-valid-length-password-128");
        var unknown = loginAttempt("absent-auth-integration@example.invalid", PASSWORD);
        assertEquals(401, wrong.getStatus());
        assertEquals(401, unknown.getStatus());
        String wrongBody = wrong.getContentAsString();
        String unknownBody = unknown.getContentAsString();
        Object wrongCode = com.jayway.jsonpath.JsonPath.read(wrongBody, "$.code");
        Object unknownCode = com.jayway.jsonpath.JsonPath.read(unknownBody, "$.code");
        Object wrongDetail = com.jayway.jsonpath.JsonPath.read(wrongBody, "$.detail");
        Object unknownDetail = com.jayway.jsonpath.JsonPath.read(unknownBody, "$.detail");
        assertEquals(wrongCode, unknownCode);
        assertEquals(wrongDetail, unknownDetail);
    }

    @Test
    void resetRequestAcknowledgementDoesNotRevealWhetherAccountExists() throws Exception {
        var bootstrap = mvc.perform(get("/api/v1/auth/csrf").with(uniqueSource()))
                .andExpect(status().isOk()).andReturn().getResponse();
        String anonymousCsrf = com.jayway.jsonpath.JsonPath.read(bootstrap.getContentAsString(), "$.csrfToken");
        var login = mvc.perform(post("/api/v1/auth/login").with(uniqueSource())
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", anonymousCsrf)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + accountEmail + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse();
        String csrf = com.jayway.jsonpath.JsonPath.read(login.getContentAsString(), "$.csrfToken");
        var session = login.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);

        var known = mvc.perform(post("/api/v1/auth/password/reset-requests").with(uniqueSource())
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", csrf).cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + accountEmail + "\"}"))
                .andReturn().getResponse();
        var unknown = mvc.perform(post("/api/v1/auth/password/reset-requests").with(uniqueSource())
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", csrf).cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"absent-reset-integration@example.invalid\"}"))
                .andReturn().getResponse();

        assertEquals(202, known.getStatus());
        assertEquals(known.getStatus(), unknown.getStatus());
        assertEquals(known.getContentAsString(), unknown.getContentAsString());
        assertEquals("no-store", known.getHeader("Cache-Control"));
        assertEquals(known.getHeader("Cache-Control"), unknown.getHeader("Cache-Control"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM password_reset_token t JOIN app_user u ON u.id=t.user_id WHERE u.email_normalized=? AND t.used_at IS NULL AND t.revoked_at IS NULL", Integer.class, accountEmail));
                assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM auth_email_outbox o JOIN app_user u ON u.id=o.user_id WHERE u.email_normalized=? AND o.message_kind='PASSWORD_RESET' AND o.status='PENDING' AND o.encrypted_delivery_secret IS NOT NULL", Integer.class, accountEmail));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email_normalized=?", Integer.class, "absent-reset-integration@example.invalid"));
    }

    @Test
    void registrationVerificationPasswordChangeAndResetPersistAtomically() throws Exception {
        var bootstrap=mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String anonymousCsrf=com.jayway.jsonpath.JsonPath.read(bootstrap.getContentAsString(),"$.csrfToken");
        var registration=mvc.perform(post("/api/v1/auth/registrations")
                        .header("Origin","https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN",anonymousCsrf)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\""+REGISTER_EMAIL+"\",\"password\":\""+PASSWORD+"\"}"))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("ACCEPTED")).andReturn().getResponse();
        assertEquals("{\"status\":\"ACCEPTED\",\"message\":\"If this address can be registered, verification instructions will be sent.\"}",registration.getContentAsString());
        assertFalse(registration.getContentAsString().contains(PASSWORD));
        var duplicate=mvc.perform(post("/api/v1/auth/registrations")
                        .header("Origin","https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN",anonymousCsrf)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\""+REGISTER_EMAIL+"\",\"password\":\""+PASSWORD+"\"}"))
                .andExpect(status().isAccepted()).andReturn().getResponse();
        assertEquals(registration.getContentAsString(),duplicate.getContentAsString());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email_normalized=?",Integer.class,REGISTER_EMAIL));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM auth_session s JOIN app_user u ON u.id=s.user_id WHERE u.email_normalized=?",Integer.class,REGISTER_EMAIL));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM email_verification_token t JOIN app_user u ON u.id=t.user_id WHERE u.email_normalized=? AND t.used_at IS NULL",Integer.class,REGISTER_EMAIL));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM auth_email_outbox o JOIN app_user u ON u.id=o.user_id WHERE u.email_normalized=? AND o.status='PENDING' AND o.encrypted_delivery_secret IS NOT NULL",Integer.class,REGISTER_EMAIL));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM auth_email_outbox o JOIN email_verification_token t ON t.id=o.verification_token_id WHERE o.expires_at=t.expires_at AND t.user_id=(SELECT id FROM app_user WHERE email_normalized=?)",Integer.class,REGISTER_EMAIL));
        byte[] verificationCiphertext=jdbc.queryForObject("SELECT encrypted_delivery_secret FROM auth_email_outbox o JOIN app_user u ON u.id=o.user_id WHERE u.email_normalized=?",byte[].class,REGISTER_EMAIL);
        String outboxKey=System.getenv("MAKERVERSE_TEST_OUTBOX_KEY");
        String verificationToken=new DeliverySecretCipher("integration-outbox-v1",outboxKey)
                .decrypt("integration-outbox-v1",verificationCiphertext);
        assertFalse(java.util.Arrays.equals(verificationCiphertext,verificationToken.getBytes(java.nio.charset.StandardCharsets.US_ASCII)));

        var verified=mvc.perform(post("/api/v1/auth/registrations/verify")
                        .header("Origin","https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN",anonymousCsrf)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\""+verificationToken+"\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.email").value(REGISTER_EMAIL)).andReturn().getResponse();
        assertEquals("ACTIVE",jdbc.queryForObject("SELECT registration_status FROM app_user WHERE email_normalized=?",String.class,REGISTER_EMAIL));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM auth_email_outbox o JOIN app_user u ON u.id=o.user_id WHERE u.email_normalized=? AND o.message_kind='VERIFY_EMAIL' AND o.status='PENDING' AND o.encrypted_delivery_secret IS NOT NULL",Integer.class,REGISTER_EMAIL));
        var firstSession=verified.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        String csrf=com.jayway.jsonpath.JsonPath.read(verified.getContentAsString(),"$.csrfToken");

        var changed=mvc.perform(post("/api/v1/auth/password/change")
                        .header("Origin","https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN",csrf).cookie(firstSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\""+PASSWORD+"\",\"newPassword\":\""+NEW_PASSWORD+"\"}"))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertEquals(2,jdbc.queryForObject("SELECT credential_version FROM app_user WHERE email_normalized=?",Integer.class,REGISTER_EMAIL));
        var changedSession=changed.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        String changedCsrf=com.jayway.jsonpath.JsonPath.read(changed.getContentAsString(),"$.csrfToken");

        mvc.perform(post("/api/v1/auth/password/reset-requests")
                        .header("Origin","https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN",changedCsrf).cookie(changedSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\""+REGISTER_EMAIL+"\"}"))
                .andExpect(status().isAccepted());
        byte[] resetCiphertext=jdbc.queryForObject("SELECT encrypted_delivery_secret FROM auth_email_outbox o JOIN app_user u ON u.id=o.user_id WHERE u.email_normalized=? AND o.message_kind='PASSWORD_RESET' AND o.status='PENDING' ORDER BY o.created_at DESC LIMIT 1",byte[].class,REGISTER_EMAIL);
        String resetToken=new DeliverySecretCipher("integration-outbox-v1",outboxKey)
                .decrypt("integration-outbox-v1",resetCiphertext);
        mvc.perform(post("/api/v1/auth/password/resets")
                        .header("Origin","https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN",changedCsrf).cookie(changedSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\""+resetToken+"\",\"newPassword\":\""+PASSWORD+"\"}"))
                .andExpect(status().isNoContent());
        assertEquals(3,jdbc.queryForObject("SELECT credential_version FROM app_user WHERE email_normalized=?",Integer.class,REGISTER_EMAIL));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM auth_session s JOIN app_user u ON u.id=s.user_id WHERE u.email_normalized=? AND s.revoked_at IS NULL",Integer.class,REGISTER_EMAIL));
        assertEquals(401,loginAttempt(REGISTER_EMAIL,NEW_PASSWORD).getStatus());
        assertEquals(200,loginAttempt(REGISTER_EMAIL,PASSWORD).getStatus());
        var replayBootstrap=mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String replayCsrf=com.jayway.jsonpath.JsonPath.read(replayBootstrap.getContentAsString(),"$.csrfToken");
        mvc.perform(post("/api/v1/auth/password/resets")
                        .header("Origin","https://auth-test.makerverse.invalid").header("X-CSRF-TOKEN",replayCsrf)
                        .cookie(replayBootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\""+resetToken+"\",\"newPassword\":\""+PASSWORD+"\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("RESET_TOKEN_INVALID"));
    }

    @Test
    void concurrentResetTokenRedemptionHasExactlyOneWinner() throws Exception {
        RequestPostProcessor source = source("198.51.100.212");
        var login = loginAttempt(accountEmail, PASSWORD, source);
        assertEquals(200, login.getStatus());
        String csrf = com.jayway.jsonpath.JsonPath.read(login.getContentAsString(), "$.csrfToken");
        var session = login.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        mvc.perform(post("/api/v1/auth/password/reset-requests").with(source)
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", csrf).cookie(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + accountEmail + "\"}"))
                .andExpect(status().isAccepted());

        byte[] ciphertext = jdbc.queryForObject("""
                SELECT o.encrypted_delivery_secret FROM auth_email_outbox o
                JOIN app_user u ON u.id=o.user_id
                WHERE u.email_normalized=? AND o.message_kind='PASSWORD_RESET'
                  AND o.status='PENDING' AND o.encrypted_delivery_secret IS NOT NULL
                ORDER BY o.created_at DESC LIMIT 1
                """, byte[].class, accountEmail);
        String token = new DeliverySecretCipher("integration-outbox-v1", System.getenv("MAKERVERSE_TEST_OUTBOX_KEY"))
                .decrypt("integration-outbox-v1", ciphertext);

        var firstBootstrap = mvc.perform(get("/api/v1/auth/csrf").with(source))
                .andExpect(status().isOk()).andReturn().getResponse();
        var secondBootstrap = mvc.perform(get("/api/v1/auth/csrf").with(source))
                .andExpect(status().isOk()).andReturn().getResponse();
        String firstCsrf = com.jayway.jsonpath.JsonPath.read(firstBootstrap.getContentAsString(), "$.csrfToken");
        String secondCsrf = com.jayway.jsonpath.JsonPath.read(secondBootstrap.getContentAsString(), "$.csrfToken");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> redeemResetAtBarrier(ready, start, firstCsrf,
                    firstBootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"), token, "first-concurrent-password-8291"));
            var second = executor.submit(() -> redeemResetAtBarrier(ready, start, secondCsrf,
                    secondBootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"), token, "second-concurrent-password-8291"));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int firstStatus = first.get(15, TimeUnit.SECONDS);
            int secondStatus = second.get(15, TimeUnit.SECONDS);

            assertEquals(204, (firstStatus == 204 || secondStatus == 204) ? 204 : -1);
            assertEquals(400, (firstStatus == 400 || secondStatus == 400) ? 400 : -1);
        }

        assertEquals(2, jdbc.queryForObject("SELECT credential_version FROM app_user WHERE id=?", Integer.class, userId));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM password_reset_token WHERE token_hash=? AND used_at IS NOT NULL",
                Integer.class, OpaqueTokenSupport.hashToken(token)));
        int firstPassword = loginAttempt(accountEmail, "first-concurrent-password-8291").getStatus();
        int secondPassword = loginAttempt(accountEmail, "second-concurrent-password-8291").getStatus();
        assertTrue((firstPassword == 200 && secondPassword == 401)
                || (firstPassword == 401 && secondPassword == 200));
    }

    private int redeemResetAtBarrier(CountDownLatch ready, CountDownLatch start, String csrf,
                                     jakarta.servlet.http.Cookie preAuthCookie, String token,
                                     String newPassword) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Concurrent reset barrier timed out");
        return mvc.perform(post("/api/v1/auth/password/resets").with(source("198.51.100.212"))
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", csrf).cookie(preAuthCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"newPassword\":\"" + newPassword + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    private org.springframework.mock.web.MockHttpServletResponse loginAttempt(String email, String password)
            throws Exception {
        return loginAttempt(email, password, request -> request);
    }

    private org.springframework.mock.web.MockHttpServletResponse loginAttempt(String email, String password,
                                                                                RequestPostProcessor source)
            throws Exception {
        var bootstrap = mvc.perform(get("/api/v1/auth/csrf").with(source))
                .andExpect(status().isOk()).andReturn().getResponse();
        String token = com.jayway.jsonpath.JsonPath.read(bootstrap.getContentAsString(), "$.csrfToken");
        return mvc.perform(post("/api/v1/auth/login").with(source)
                        .header("Origin", "https://auth-test.makerverse.invalid")
                        .header("X-CSRF-TOKEN", token)
                        .cookie(bootstrap.getCookie("__Host-MAKERVERSE-PREAUTH"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andReturn().getResponse();
    }

    private static RequestPostProcessor uniqueSource() {
        return source("198.51.100.211");
    }

    private static RequestPostProcessor source(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }
}
