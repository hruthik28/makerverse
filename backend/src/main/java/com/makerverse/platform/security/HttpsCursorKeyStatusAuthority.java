package com.makerverse.platform.security;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.Semaphore;

/** Read-only adapter to a separately operated key-status authority. No status is cached. */
final class HttpsCursorKeyStatusAuthority implements CursorKeyStatusAuthority {
    private final URI endpoint;
    private final String credential;
    private final HttpClient client;
    private final Semaphore requests = new Semaphore(16);
    private final SecureRandom random = new SecureRandom();

    HttpsCursorKeyStatusAuthority(String endpoint, String credential) {
        this(endpoint, credential, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER).build());
    }

    HttpsCursorKeyStatusAuthority(String endpoint, String credential, HttpClient client) {
        try {
            this.endpoint = URI.create(endpoint);
            if (!"https".equalsIgnoreCase(this.endpoint.getScheme()) || this.endpoint.getHost() == null
                    || this.endpoint.getRawUserInfo() != null || this.endpoint.getRawQuery() != null
                    || this.endpoint.getRawFragment() != null || credential == null
                    || !credential.matches("[A-Za-z0-9._~+/-]+=*")) throw new IllegalArgumentException();
        } catch (RuntimeException invalid) {
            throw new IllegalArgumentException("Invalid cursor status authority configuration");
        }
        this.credential = credential;
        this.client = client;
    }

    @Override public Status status(String keyId) {
        if (keyId == null || !keyId.matches("[A-Za-z0-9_-]{1,64}") || !requests.tryAcquire())
            throw unavailable();
        try {
            byte[] challengeBytes = new byte[32];
            random.nextBytes(challengeBytes);
            String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(challengeBytes);
            var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(3))
                    .header("Authorization", "Bearer " + credential)
                    .header("Cache-Control", "no-cache, no-store")
                    .header("X-Makerverse-Key-Id", keyId)
                    .header("X-Makerverse-Status-Challenge", challenge).GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var body = response.body()) {
                var headers = response.headers();
                if (response.statusCode() != 200
                        || !headers.allValues("X-Makerverse-Key-Id").equals(java.util.List.of(keyId))
                        || !headers.allValues("X-Makerverse-Status-Challenge").equals(java.util.List.of(challenge))
                        || headers.allValues("Cache-Control").stream().noneMatch(value ->
                            java.util.Arrays.stream(value.split(",")).anyMatch(v -> v.trim().equalsIgnoreCase("no-store"))))
                    throw unavailable();
                var statuses = headers.allValues("X-Makerverse-Key-Status");
                if (statuses.size() != 1) throw unavailable();
                try { return Status.valueOf(statuses.getFirst()); }
                catch (IllegalArgumentException invalid) { throw unavailable(); }
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (IOException | RuntimeException failure) {
            throw unavailable();
        } finally {
            requests.release();
        }
    }

    private static CursorTokenCipher.KeyUnavailable unavailable() { return new CursorTokenCipher.KeyUnavailable(); }
}
