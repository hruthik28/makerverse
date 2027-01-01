package com.makerverse.platform.security;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HttpsCursorKeyStatusAuthorityTest {
    private final HttpClient client = mock(HttpClient.class);
    private final HttpsCursorKeyStatusAuthority authority = new HttpsCursorKeyStatusAuthority(
            "https://authority.example.test/status", "test-credential", client);

    @Test void checksCurrentStatusOnEveryRequest() throws Exception {
        respond(200, Map.of("X-Makerverse-Key-Id", List.of("key_1"), "X-Makerverse-Key-Status", List.of("ACTIVE"),
                "Cache-Control", List.of("no-store")));
        assertEquals(CursorKeyStatusAuthority.Status.ACTIVE, authority.status("key_1"));
        respond(200, Map.of("X-Makerverse-Key-Id", List.of("key_1"), "X-Makerverse-Key-Status", List.of("REVOKED"),
                "Cache-Control", List.of("no-store")));
        assertEquals(CursorKeyStatusAuthority.Status.REVOKED, authority.status("key_1"));
        var request = ArgumentCaptor.forClass(HttpRequest.class);
        verify(client, times(2)).send(request.capture(), any());
        assertEquals("key_1", request.getValue().headers().firstValue("X-Makerverse-Key-Id").orElseThrow());
        assertEquals("GET", request.getValue().method());
        assertEquals("no-cache, no-store", request.getValue().headers().firstValue("Cache-Control").orElseThrow());
    }

    @Test void rejectsUntrustedOrAmbiguousResponses() throws Exception {
        for (var headers : List.of(
                Map.of("X-Makerverse-Key-Id", List.of("other"), "X-Makerverse-Key-Status", List.of("ACTIVE"), "Cache-Control", List.of("no-store")),
                Map.of("X-Makerverse-Key-Id", List.of("key_1"), "X-Makerverse-Key-Status", List.of("ACTIVE", "REVOKED"), "Cache-Control", List.of("no-store")),
                Map.of("X-Makerverse-Key-Id", List.of("key_1"), "X-Makerverse-Key-Status", List.of("UNKNOWN"), "Cache-Control", List.of("no-store")),
                Map.of("X-Makerverse-Key-Id", List.of("key_1"), "X-Makerverse-Key-Status", List.of("ACTIVE")))) {
            respond(200, headers);
            assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> authority.status("key_1"));
        }
        respond(302, Map.of());
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> authority.status("key_1"));
        doThrow(new IOException()).when(client).send(any(), any());
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> authority.status("key_1"));
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> authority.status("../key"));
    }

    @Test void rejectsReplayedStatusForAnEarlierRequest() throws Exception {
        var headers = Map.of("X-Makerverse-Key-Id", List.of("key_1"), "X-Makerverse-Key-Status", List.of("ACTIVE"),
                "Cache-Control", List.of("no-store"));
        respond(200, headers);
        assertEquals(CursorKeyStatusAuthority.Status.ACTIVE, authority.status("key_1"));
        var requests = ArgumentCaptor.forClass(HttpRequest.class);
        verify(client).send(requests.capture(), any());
        String previous = requests.getValue().headers().firstValue("X-Makerverse-Status-Challenge").orElseThrow();
        var replay = new java.util.HashMap<>(headers);
        replay.put("X-Makerverse-Status-Challenge", List.of(previous));
        respond(200, replay);
        assertThrows(CursorTokenCipher.KeyUnavailable.class, () -> authority.status("key_1"));
        verify(client, times(2)).send(requests.capture(), any());
        String current = requests.getAllValues().getLast().headers().firstValue("X-Makerverse-Status-Challenge").orElseThrow();
        assertNotEquals(previous, current);
    }

    @Test void requiresVerifiedHttpsEndpointAndCredential() {
        for (String url : List.of("http://authority.example.test", "https://user@authority.example.test", "https://authority.example.test/?x=y"))
            assertThrows(IllegalArgumentException.class, () -> new HttpsCursorKeyStatusAuthority(url, "test-credential", client));
        assertThrows(IllegalArgumentException.class, () -> new HttpsCursorKeyStatusAuthority("https://authority.example.test", "", client));
    }

    @SuppressWarnings("unchecked")
    private void respond(int code, Map<String, List<String>> headers) throws Exception {
        HttpResponse<InputStream> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(code);

        when(response.body()).thenReturn(new ByteArrayInputStream(new byte[0]));
        doAnswer(invocation -> {
            HttpRequest request = invocation.getArgument(0);
            var values = new java.util.HashMap<>(headers);
            values.putIfAbsent("X-Makerverse-Status-Challenge",
                    request.headers().allValues("X-Makerverse-Status-Challenge"));
            when(response.headers()).thenReturn(HttpHeaders.of(values, (a, b) -> true));
            return response;
        }).when(client).send(any(), any());
    }
}
