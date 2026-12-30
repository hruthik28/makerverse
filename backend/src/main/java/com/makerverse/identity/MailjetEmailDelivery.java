package com.makerverse.identity;

import org.springframework.mail.SimpleMailMessage;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class MailjetEmailDelivery implements EmailDelivery {
    private static final URI SEND_EMAIL = URI.create("https://api.mailjet.com/v3.1/send");
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient client;
    private final String authorization;

    MailjetEmailDelivery(String apiKey, String apiSecret) {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build(), apiKey, apiSecret);
    }

    MailjetEmailDelivery(HttpClient client, String apiKey, String apiSecret) {
        if (apiKey == null || !apiKey.matches("[!-~]+") || apiKey.contains(":")
                || apiSecret == null || !apiSecret.matches("[!-~]+")) {
            throw new IllegalStateException("Mailjet sending credentials are not configured");
        }
        this.client = client;
        this.authorization = "Basic " + Base64.getEncoder()
                .encodeToString((apiKey + ":" + apiSecret).getBytes(StandardCharsets.US_ASCII));
    }

    @Override
    public void send(UUID outboxId, SimpleMailMessage message) {
        String[] recipients = message.getTo();
        if (recipients == null || recipients.length != 1 || recipients[0] == null || recipients[0].isBlank()) {
            throw new Failure("MAILJET_RECIPIENT_REJECTED");
        }
        String recipient = recipients[0];
        String deliveryId = outboxId.toString();
        var payload = Map.of(
                "From", Map.of("Email", message.getFrom(), "Name", "MAKERVERSE"),
                "To", List.of(Map.of("Email", recipient)),
                "Subject", message.getSubject(),
                "TextPart", message.getText(),
                "CustomID", deliveryId,
                "CustomCampaign", "makerverse-auth-" + deliveryId,
                "DeduplicateCampaign", true,
                "TrackClicks", "disabled",
                "TrackOpens", "disabled");
        HttpRequest request = HttpRequest.newBuilder(SEND_EMAIL)
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", authorization)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(
                        Map.of("Messages", List.of(payload)))))
                .build();
        try {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            verifyAccepted(response.statusCode(), response.body(), recipient);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new Failure("MAILJET_INTERRUPTED");
        } catch (IOException unavailable) {
            throw new Failure("MAILJET_TRANSPORT");
        }
    }

    private static void verifyAccepted(int status, String body, String recipient) {
        if (status != 200 && status != 400) {
            throw new Failure(errorCategory(status));
        }
        JsonNode result;
        try {
            result = JSON.readTree(body);
        } catch (JacksonException invalid) {
            throw new Failure("MAILJET_INVALID_RESPONSE");
        }
        JsonNode messages = result.path("Messages");
        JsonNode message = messages.path(0);
        JsonNode to = message.path("To");
        JsonNode accepted = to.path(0);
        // Both the message status and the provider-issued recipient ID are required.
        // Sandbox successes and ambiguous duplicate responses do not confirm a send.
        if (status == 200 && messages.isArray() && messages.size() == 1
                && "success".equals(message.path("Status").asString())
                && to.isArray() && to.size() == 1
                && recipient.equalsIgnoreCase(accepted.path("Email").asString())
                && !accepted.path("MessageUUID").asString("").isBlank()) {
            return;
        }
        JsonNode error = message.path("Errors").path(0);
        if (error.isMissingNode()) error = result;
        if ("mj-0013".equals(error.path("ErrorCode").asString())) {
            throw new Failure("MAILJET_RECIPIENT_REJECTED");
        }
        throw new Failure(errorCategory(error.path("StatusCode").asInt(status)));
    }

    private static String errorCategory(int status) {
        return switch (status) {
            case 401, 403 -> "MAILJET_AUTH_OR_SENDER";
            case 402, 429 -> "MAILJET_RATE_OR_QUOTA";
            default -> status >= 500 ? "MAILJET_UNAVAILABLE" : "MAILJET_REJECTED";
        };
    }
}
