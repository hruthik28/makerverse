package com.makerverse.identity;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** PostgreSQL-backed fixed-window admission control. Missing key or database state fails closed. */
@Service
public final class PersistentRateLimiter {
    private static final String ADMIT = """
            WITH expired AS (
                SELECT ctid FROM rate_limit_bucket
                 WHERE expires_at < CURRENT_TIMESTAMP
                 ORDER BY expires_at
                 LIMIT 32 FOR UPDATE SKIP LOCKED
            ), removed AS (
                DELETE FROM rate_limit_bucket b USING expired e WHERE b.ctid=e.ctid
            )
            INSERT INTO rate_limit_bucket(scope,key_digest,key_version,window_start,attempt_count,expires_at)
            VALUES (?, ?, 1, date_trunc('minute', CURRENT_TIMESTAMP), 1,
                    date_trunc('minute', CURRENT_TIMESTAMP) + INTERVAL '2 minutes')
            ON CONFLICT (scope,key_digest,key_version,window_start)
            DO UPDATE SET attempt_count = rate_limit_bucket.attempt_count + 1
            RETURNING attempt_count
            """;
    private final JdbcTemplate jdbc;
    private final byte[] key;
    private final int sourcePerMinute;
    private final int identityPerMinute;

    public PersistentRateLimiter(JdbcTemplate jdbc,
                                 @Value("${makerverse.security.rate-limit.hmac-key:}") String encodedKey,
                                 @Value("${makerverse.security.rate-limit.source-per-minute:30}") int sourcePerMinute,
                                 @Value("${makerverse.security.rate-limit.identity-per-minute:6}") int identityPerMinute) {
        this.jdbc = jdbc;
        this.key = decodeKey(encodedKey);
        this.sourcePerMinute = sourcePerMinute;
        this.identityPerMinute = identityPerMinute;
    }

    public void admit(String scope, String sourceAddress, String identity) {
        if (sourcePerMinute < 1 || identityPerMinute < 1) throw new ControlUnavailable();
        int globalCount = increment(scope + ":global", "global:" + scope);
        int sourceCount = increment(scope + ":source", "source:" + sourceAddress);
        int identityCount = identity == null ? 0 : increment(scope + ":identity", "identity:" + identity);
        if (globalCount > sourcePerMinute * 100 || sourceCount > sourcePerMinute || identityCount > identityPerMinute)
            throw new Limited();
    }

    private int increment(String scope, String input) {
        try {
            byte[] digest = hmac(input);
            Integer count = jdbc.queryForObject(ADMIT, Integer.class, scope, digest);
            if (count == null) throw new ControlUnavailable();
            return count;
        } catch (DataAccessException failure) {
            throw new ControlUnavailable();
        }
    }

    private byte[] hmac(String value) {
        if (key == null) throw new ControlUnavailable();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException failure) {
            throw new ControlUnavailable();
        }
    }

    private static byte[] decodeKey(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            return decoded.length >= 32 ? decoded : null;
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    public static class ControlUnavailable extends RuntimeException { }
    public static final class Limited extends RuntimeException { }
}
