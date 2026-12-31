package com.makerverse.identity;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Read-only sender check. Never sends mail or logs provider responses or credentials. */
@Component
@Profile("acceptance & !makerverse-disposable-e2e")
@ConditionalOnProperty(name = "makerverse.email.transport", havingValue = "mailjet")
final class MailjetSenderEvidence implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(MailjetSenderEvidence.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int PAGE = 100;
    private static final int MAX_BYTES = 262144;
    enum Result { ACTIVE, INACTIVE, NOT_FOUND, AUTH_REJECTED, UNAVAILABLE, INCOMPLETE, CONFIG_MISSING }
    record Response(int status, String body) { }
    @FunctionalInterface interface Fetch { Response get(int offset) throws IOException, InterruptedException; }

    private final String key;
    private final String secret;
    private final String sender;

    MailjetSenderEvidence(@Value("${makerverse.email.mailjet.api-key:}") String key,
            @Value("${makerverse.email.mailjet.api-secret:}") String secret,
            @Value("${makerverse.email.from:}") String sender) {
        this.key = key;
        this.secret = secret;
        this.sender = sender;
    }

    static Result inspect(String sender, Fetch fetch) {
        if (sender == null || sender.isBlank()) return Result.CONFIG_MISSING;
        try {
            for (int offset = 0; offset < 500; offset += PAGE) {
                Response response = fetch.get(offset);
                if (response.status() == 401 || response.status() == 403) return Result.AUTH_REJECTED;
                if (response.status() != 200) return Result.UNAVAILABLE;
                var root = JSON.readTree(response.body());
                var data = root.path("Data");
                if (!data.isArray()) return Result.UNAVAILABLE;
                for (var entry : data) {
                    if (sender.equalsIgnoreCase(entry.path("Email").asString())) {
                        return "Active".equalsIgnoreCase(entry.path("Status").asString()) ? Result.ACTIVE : Result.INACTIVE;
                    }
                }
                if (data.size() < PAGE) return Result.NOT_FOUND;
            }
            return Result.INCOMPLETE;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return Result.UNAVAILABLE;
        } catch (IOException | RuntimeException failure) {
            return Result.UNAVAILABLE;
        }
    }

    @Override public void run(ApplicationArguments args) {
        Thread.ofVirtual().name("acceptance-mailjet-sender-evidence").start(this::collect);
    }

    private void collect() {
        if (key == null || secret == null || !key.matches("[!-~]+") || key.contains(":")
                || !secret.matches("[!-~]+")) {
            LOG.warn("acceptance_mailjet_sender_evidence result={}", Result.CONFIG_MISSING);
            return;
        }
        String auth = "Basic " + Base64.getEncoder().encodeToString((key + ":" + secret).getBytes(StandardCharsets.US_ASCII));
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        Result result = inspect(sender, offset -> {
            var request = HttpRequest.newBuilder(URI.create("https://api.mailjet.com/v3/REST/sender?Limit=" + PAGE + "&Offset=" + offset))
                    .timeout(Duration.ofSeconds(5)).header("Authorization", auth).header("Accept", "application/json").GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var body = response.body()) {
                byte[] bytes = body.readNBytes(MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES) throw new IOException("Response too large");
                return new Response(response.statusCode(), new String(bytes, StandardCharsets.UTF_8));
            }
        });
        LOG.info("acceptance_mailjet_sender_evidence result={}", result);
    }
}
