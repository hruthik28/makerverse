package com.makerverse.identity;

import org.springframework.mail.SimpleMailMessage;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

final class BrevoEmailDelivery implements EmailDelivery {
    private static final URI SEND_EMAIL = URI.create("https://api.brevo.com/v3/smtp/email");
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient client;
    private final String apiKey;

    BrevoEmailDelivery(String apiKey) {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build(), apiKey);
    }

    BrevoEmailDelivery(HttpClient client, String apiKey) {
        if (apiKey == null || !apiKey.matches("[!-~]+")) {
            throw new IllegalStateException("Brevo sending credential is not configured");
        }
        this.client = client;
        this.apiKey = apiKey;
    }

    @Override
    public void send(UUID outboxId, SimpleMailMessage message) {
        var recipients = Arrays.stream(message.getTo())
                .map(address -> Map.of("email", address))
                .toList();
        String body = JSON.writeValueAsString(Map.of(
                "sender", Map.of("name", "MAKERVERSE", "email", message.getFrom()),
                "to", recipients,
                "subject", message.getSubject(),
                "textContent", message.getText(),
                "headers", Map.of("IdempotencyKey", outboxId.toString())));
        HttpRequest request = HttpRequest.newBuilder(SEND_EMAIL)
                .timeout(Duration.ofSeconds(10))
                .header("api-key", apiKey)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status == 201) return;
            throw new Failure(switch (status) {
                case 401, 403 -> "BREVO_AUTH_OR_SENDER";
                case 402 -> "BREVO_ACTIVATION_OR_QUOTA";
                case 429 -> "BREVO_RATE_LIMIT";
                default -> status >= 500 ? "BREVO_UNAVAILABLE" : "BREVO_REJECTED";
            });
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new Failure("BREVO_INTERRUPTED");
        } catch (IOException unavailable) {
            throw new Failure("BREVO_TRANSPORT");
        }
    }
}
