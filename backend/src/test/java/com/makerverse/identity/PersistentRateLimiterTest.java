package com.makerverse.identity;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.ArgumentCaptor;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PersistentRateLimiterTest {
    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void incrementsGlobalSourceAndIdentityBucketsInPostgresql() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(contains("RETURNING attempt_count"), eq(Integer.class), any(Object[].class)))
                .thenReturn(1);
        new PersistentRateLimiter(jdbc, KEY, 30, 6).admit("auth:login", "127.0.0.1", "a@example.test");
        verify(jdbc, times(3)).queryForObject(contains("RETURNING attempt_count"), eq(Integer.class), any(Object[].class));
    }

    @Test
    void missingHmacKeyAndExceededPersistentBucketFailClosed() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        assertThrows(PersistentRateLimiter.ControlUnavailable.class,
                () -> new PersistentRateLimiter(jdbc, "", 30, 6).admit("auth:login", "127.0.0.1", null));
        when(jdbc.queryForObject(contains("RETURNING attempt_count"), eq(Integer.class), any(Object[].class)))
                .thenReturn(1, 31);
        assertThrows(PersistentRateLimiter.Limited.class,
                () -> new PersistentRateLimiter(jdbc, KEY, 30, 6).admit("auth:login", "127.0.0.1", null));
    }

    @Test
    void hashesResolvedSourceAddressIntoThePersistentSourceBucket() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(contains("RETURNING attempt_count"), eq(Integer.class), any(Object[].class)))
                .thenReturn(1);
        new PersistentRateLimiter(jdbc, KEY, 30, 6).admit("auth:login", "198.51.100.44", null);

        ArgumentCaptor<Object[]> arguments = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc, times(2)).queryForObject(contains("RETURNING attempt_count"), eq(Integer.class), arguments.capture());
        Object[] sourceBucket = arguments.getAllValues().stream()
                .filter(values -> "auth:login:source".equals(values[0])).findFirst().orElseThrow();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(new byte[32], "HmacSHA256"));
        byte[] expected = mac.doFinal("source:198.51.100.44".getBytes(StandardCharsets.UTF_8));
        org.junit.jupiter.api.Assertions.assertArrayEquals(expected, (byte[]) sourceBucket[1]);
    }

    @Test
    void distinctRegistrationIdentitiesStillShareTheSourceLimit() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        Map<String, Integer> buckets = new HashMap<>();
        when(jdbc.queryForObject(contains("RETURNING attempt_count"), eq(Integer.class), any(Object[].class)))
                .thenAnswer(call -> {
                    Object[] values = (Object[]) call.getRawArguments()[2];
                    String bucket = values[0] + ":" + Base64.getEncoder().encodeToString((byte[]) values[1]);
                    return buckets.merge(bucket, 1, Integer::sum);
                });
        var limiter = new PersistentRateLimiter(jdbc, KEY, 30, 6);
        for (int i = 0; i < 30; i++) {
            final int identity = i;
            assertDoesNotThrow(() -> limiter.admit("auth:register", "192.0.2.1", "user" + identity + "@example.test"));
        }
        assertThrows(PersistentRateLimiter.Limited.class,
                () -> limiter.admit("auth:register", "192.0.2.1", "other@example.test"));
        assertDoesNotThrow(() -> limiter.admit("auth:register", "192.0.2.2", "fresh@example.test"));
    }
}
