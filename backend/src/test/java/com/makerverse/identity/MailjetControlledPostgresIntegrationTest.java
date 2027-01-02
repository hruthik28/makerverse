package com.makerverse.identity;

import com.makerverse.platform.security.JdbcOpaqueSessionSecurityContextRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Disposable PostgreSQL only. The Mailjet HTTP client is mocked and cannot send mail. */
@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DATABASE_URL", matches = ".+")
@SpringBootTest(properties = {
        "spring.datasource.url=${MAKERVERSE_TEST_DATABASE_URL}",
        "spring.datasource.username=${MAKERVERSE_TEST_DATABASE_USER}",
        "spring.datasource.password=${MAKERVERSE_TEST_DATABASE_PASSWORD}",
        "spring.flyway.enabled=false",
        "makerverse.security.allowed-origin=https://mailjet-test.makerverse.invalid",
        "makerverse.security.csrf.active-key-id=integration-v1",
        "makerverse.security.csrf.active-key=${MAKERVERSE_TEST_CSRF_KEY}",
        "makerverse.security.rate-limit.hmac-key=${MAKERVERSE_TEST_RATE_LIMIT_KEY}",
        "makerverse.email.outbox-key-id=integration-outbox-v1",
        "makerverse.email.outbox-key=${MAKERVERSE_TEST_OUTBOX_KEY}",
        "makerverse.email.dispatch.enabled=true",
        "makerverse.email.dispatch.poll-ms=3600000",
        "makerverse.email.public-origin=https://mailjet-test.makerverse.invalid",
        "makerverse.email.from=sender@example.invalid"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import(MailjetControlledPostgresIntegrationTest.FakeProvider.class)
class MailjetControlledPostgresIntegrationTest {
    private static final String ORIGIN = "https://mailjet-test.makerverse.invalid";
    private static final String EMAIL = "mailjet-" + UUID.randomUUID() + "@example.invalid";
    private static final String PASSWORD = "Mailjet-local-original-6027";
    private static final String RESET_PASSWORD = "Mailjet-local-replacement-6027";
    private static final Pattern TOKEN = Pattern.compile("[?]token=([A-Za-z0-9_-]{43})");

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeProvider {
        @Bean @Primary
        EmailDelivery controlledDelivery() throws Exception {
            HttpClient client = mock(HttpClient.class);
            @SuppressWarnings("unchecked") HttpResponse<String> response = mock(HttpResponse.class);
            when(response.statusCode()).thenReturn(200);
            when(response.body()).thenReturn("{\"Messages\":[{\"Status\":\"success\",\"To\":[{\"Email\":\""
                    + EMAIL + "\",\"MessageUUID\":\"disposable-id\"}]}]}");
            when(client.send(any(), any(HttpResponse.BodyHandler.class))).thenReturn(response);
            var adapter = new MailjetEmailDelivery(client, "test-key", "test-secret");
            return (id, message) -> {
                adapter.send(id, message);
                if (EMAIL.equals(message.getTo()[0])) MESSAGES.add(message.getText());
            };
        }
    }

    private static final ConcurrentLinkedQueue<String> MESSAGES = new ConcurrentLinkedQueue<>();
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired EmailOutboxDispatcher dispatcher;

    @AfterEach void cleanup() {
        MESSAGES.clear();
        jdbc.update("DELETE FROM app_user WHERE email_normalized=?", EMAIL);
    }

    private String takeToken() {
        String body = MESSAGES.poll();
        assertNotNull(body, "Expected simulated Mailjet acceptance");
        var matcher = TOKEN.matcher(body);
        assertTrue(matcher.find(), "Expected token link in simulated message");
        return matcher.group(1);
    }

    private MockHttpServletResponse bootstrap() throws Exception {
        return mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
    }

    private String csrf(MockHttpServletResponse response) throws Exception {
        return com.jayway.jsonpath.JsonPath.read(response.getContentAsString(), "$.csrfToken");
    }

    @Test void simulatedMailjetDeliveryAllowsSingleUseRedemptionAndRevokesSessions() throws Exception {
        var pre = bootstrap();
        mvc.perform(post("/api/v1/auth/registrations").header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", csrf(pre)).cookie(pre.getCookie("__Host-MAKERVERSE-PREAUTH"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(json.createObjectNode().put("email", EMAIL).put("password", PASSWORD))))
                .andExpect(status().isAccepted());
        dispatcher.dispatchOne();
        String verifyToken = takeToken();
        var verified = mvc.perform(post("/api/v1/auth/registrations/verify").header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", csrf(pre)).cookie(pre.getCookie("__Host-MAKERVERSE-PREAUTH"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(json.createObjectNode().put("token", verifyToken))))
                .andExpect(status().isOk()).andReturn().getResponse();
        var session = verified.getCookie(JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        assertNotNull(session);
        mvc.perform(post("/api/v1/auth/password/reset-requests").header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", csrf(verified)).cookie(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(json.createObjectNode().put("email", EMAIL))))
                .andExpect(status().isAccepted());
        dispatcher.dispatchOne();
        String resetToken = takeToken();
        mvc.perform(post("/api/v1/auth/password/resets").header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", csrf(verified)).cookie(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(json.createObjectNode().put("token", resetToken).put("newPassword", RESET_PASSWORD))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/auth/session").cookie(session)).andExpect(status().isUnauthorized());
        var fresh = bootstrap();
        mvc.perform(post("/api/v1/auth/password/resets").header("Origin", ORIGIN)
                .header("X-CSRF-TOKEN", csrf(fresh)).cookie(fresh.getCookie("__Host-MAKERVERSE-PREAUTH"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(json.createObjectNode().put("token", resetToken).put("newPassword", RESET_PASSWORD))))
                .andExpect(status().is4xxClientError());
        assertEquals(2, jdbc.queryForObject("""
                SELECT count(*) FROM auth_email_outbox o JOIN app_user u ON u.id=o.user_id
                 WHERE u.email_normalized=? AND o.status='DELIVERED' AND o.encrypted_delivery_secret IS NULL
                """, Integer.class, EMAIL));
    }
}
