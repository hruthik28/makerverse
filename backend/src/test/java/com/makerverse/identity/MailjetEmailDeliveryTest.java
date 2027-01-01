package com.makerverse.identity;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MailjetEmailDeliveryTest {
    private final HttpClient client = mock(HttpClient.class);
    private final MailjetEmailDelivery delivery = new MailjetEmailDelivery(client, "test-key", "test-secret");
    private final UUID id = UUID.randomUUID();

    private SimpleMailMessage message() {
        var mail = new SimpleMailMessage();
        mail.setFrom("sender@example.test");
        mail.setTo("recipient@example.test");
        mail.setSubject("Verification");
        mail.setText("Test content");
        return mail;
    }

    @SuppressWarnings("unchecked")
    private void response(int status, String body) throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        when(client.send(any(), any(HttpResponse.BodyHandler.class))).thenReturn(response);
    }

    @Test void acceptsOnlyConfirmedMatchingRecipient() throws Exception {
        response(200, """
            {"Messages":[{"Status":"success","To":[{"Email":"recipient@example.test","MessageUUID":"test-id"}]}]}
            """);
        assertDoesNotThrow(() -> delivery.send(id, message()));
        response(200, """
            {"Messages":[{"Status":"success","To":[{"Email":"other@example.test","MessageUUID":"test-id"}]}]}
            """);
        assertThrows(EmailDelivery.Failure.class, () -> delivery.send(id, message()));
    }

    @Test void rejectsAuthenticationQuotaOutageAndMalformedSuccess() throws Exception {
        for (var entry : java.util.Map.of(401, "MAILJET_AUTH_OR_SENDER", 403, "MAILJET_AUTH_OR_SENDER",
                429, "MAILJET_RATE_OR_QUOTA", 503, "MAILJET_UNAVAILABLE").entrySet()) {
            response(entry.getKey(), "{}");
            assertEquals(entry.getValue(), assertThrows(EmailDelivery.Failure.class,
                    () -> delivery.send(id, message())).getMessage());
        }
        response(200, "not-json");
        assertEquals("MAILJET_INVALID_RESPONSE", assertThrows(EmailDelivery.Failure.class,
                () -> delivery.send(id, message())).getMessage());
        response(400, "{\"ErrorCode\":\"mj-0013\",\"StatusCode\":400}");
        assertEquals("MAILJET_RECIPIENT_REJECTED", assertThrows(EmailDelivery.Failure.class,
                () -> delivery.send(id, message())).getMessage());
    }

    @Test void rejectsMissingCredentialsAndMultipleRecipients() {
        assertThrows(IllegalStateException.class, () -> new MailjetEmailDelivery(client, "", "secret"));
        var mail = message();
        mail.setTo("one@example.test", "two@example.test");
        assertThrows(EmailDelivery.Failure.class, () -> delivery.send(id, mail));
        verifyNoInteractions(client);
    }
}
