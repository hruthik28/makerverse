package com.makerverse.identity;

import org.springframework.mail.SimpleMailMessage;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class ResendEmailDelivery implements EmailDelivery {
    private static final URI SEND_EMAIL = URI.create("https://api.resend.com/emails");
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient client;
    private final String apiKey;

    ResendEmailDelivery(String apiKey) {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build(), apiKey);
    }

    ResendEmailDelivery(HttpClient client, String apiKey) {
        if (apiKey == null || apiKey.isBlank() || !apiKey.matches("[!-~]+")) {
            throw new IllegalStateException("Resend sending credential is not configured");
        }
        this.client = client;
        this.apiKey = apiKey;
    }

    @Override
    public void send(UUID outboxId, SimpleMailMessage message) {
        String body = JSON.writeValueAsString(Map.of(
                "from", message.getFrom(), "to", List.of(message.getTo()),
                "subject", message.getSubject(), "text", message.getText()));
        HttpRequest request = HttpRequest.newBuilder(SEND_EMAIL)
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("User-Agent", "MAKERVERSE")
                .header("Idempotency-Key", "makerverse-auth/" + outboxId)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            // The outbox only needs API acceptance. Discard responses, which can contain user data.
            int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status == 200) return;
            throw new Failure(switch (status) {
                case 401, 403 -> "RESEND_AUTH_OR_SENDER";
                case 429 -> "RESEND_RATE_LIMIT";
                default -> status >= 500 ? "RESEND_UNAVAILABLE" : "RESEND_REJECTED";
            });
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new Failure("RESEND_INTERRUPTED");
        } catch (IOException unavailable) {
            throw new Failure("RESEND_TRANSPORT");
        }
    }
}
