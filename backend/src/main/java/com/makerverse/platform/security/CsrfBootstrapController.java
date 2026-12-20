package com.makerverse.platform.security;

import com.makerverse.identity.CsrfTokenCipher;
import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class CsrfBootstrapController {
    private record TokenRecord(byte[] hash, byte[] ciphertext, String keyId) { }

    private final JdbcTemplate jdbc;
    private final String keyId;
    private final String key;
    private final String previousKeys;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver clientAddresses;

    public CsrfBootstrapController(JdbcTemplate jdbc,
                                   @Value("${makerverse.security.csrf.active-key-id:}") String keyId,
                                   @Value("${makerverse.security.csrf.active-key:}") String key,
                                   @Value("${makerverse.security.csrf.decryption-keys:}") String previousKeys,
                                   PersistentRateLimiter limits, ClientAddressResolver clientAddresses) {
        this.jdbc = jdbc;
        this.keyId = keyId;
        this.key = key;
        this.previousKeys = previousKeys;
        this.limits = limits;
        this.clientAddresses = clientAddresses;
    }

    @GetMapping("/api/v1/auth/csrf")
    public ResponseEntity<Map<String, String>> bootstrap(HttpServletRequest request, HttpServletResponse response) {
        limits.admit("auth:csrf-bootstrap", clientAddresses.resolve(request), null);
        CsrfTokenCipher cipher = new CsrfTokenCipher(keyId, key, previousKeys);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String cookieName;
        String cookieValue;
        TokenRecord record;

        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof OwnerPrincipal owner) {
            cookieName = JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE;
            cookieValue = cookie(request, cookieName);
            byte[] sessionHash = OpaqueTokenSupport.hashCookie(cookieValue);
            if (sessionHash == null) throw new org.springframework.security.authentication.AuthenticationServiceException("Session unavailable");
            record = jdbc.queryForObject("""
                    SELECT csrf_token_hash, csrf_token_ciphertext, csrf_encryption_key_id
                      FROM auth_session WHERE token_hash = ? AND user_id = ? AND revoked_at IS NULL
                        AND idle_expires_at > CURRENT_TIMESTAMP AND absolute_expires_at > CURRENT_TIMESTAMP
                    """, (rs, row) -> new TokenRecord(rs.getBytes(1), rs.getBytes(2), rs.getString(3)),
                    sessionHash, owner.userId());
        } else {
            cookieName = "__Host-MAKERVERSE-PREAUTH";
            cookieValue = cookie(request, cookieName);
            byte[] preAuthHash = OpaqueTokenSupport.hashCookie(cookieValue);
            record = null;
            if (preAuthHash != null) {
                try {
                    record = jdbc.queryForObject("""
                            SELECT csrf_token_hash, csrf_token_ciphertext, csrf_encryption_key_id
                              FROM pre_auth_session WHERE token_hash = ? AND expires_at > CURRENT_TIMESTAMP
                            """, (rs, row) -> new TokenRecord(rs.getBytes(1), rs.getBytes(2), rs.getString(3)), preAuthHash);
                } catch (org.springframework.dao.EmptyResultDataAccessException expiredOrUnknown) {
                    // Replace stale anonymous bootstrap state with a new database-bounded token.
                }
            }
            if (record == null) {
                cookieValue = OpaqueTokenSupport.generate();
                String csrfToken = OpaqueTokenSupport.generate();
                byte[] csrfBytes = csrfToken.getBytes(StandardCharsets.US_ASCII);
                record = new TokenRecord(OpaqueTokenSupport.hashToken(csrfToken), cipher.encrypt(csrfBytes), cipher.activeKeyId());
                jdbc.update("""
                        INSERT INTO pre_auth_session (id, token_hash, csrf_token_hash, csrf_token_ciphertext,
                                                      csrf_encryption_key_id, created_at, expires_at)
                        VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '30 minutes')
                        """, UUID.randomUUID(), OpaqueTokenSupport.hashToken(cookieValue), record.hash(),
                        record.ciphertext(), record.keyId());
                setCookie(response, cookieName, cookieValue, 1800);
                return response(cipher, record);
            }
        }
        return response(cipher, record);
    }

    private static ResponseEntity<Map<String, String>> response(CsrfTokenCipher cipher, TokenRecord record) {
        String token = new String(cipher.decrypt(record.keyId(), record.ciphertext()), StandardCharsets.US_ASCII);
        if (!java.security.MessageDigest.isEqual(record.hash(), OpaqueTokenSupport.hashToken(token)))
            throw new CsrfTokenCipher.InvalidCiphertext();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("csrfToken", token));
    }

    private static String cookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) for (Cookie cookie : cookies) if (name.equals(cookie.getName())) return cookie.getValue();
        return null;
    }

    private static void setCookie(HttpServletResponse response, String name, String value, int maxAge) {
        response.addHeader("Set-Cookie", name + "=" + value + "; Path=/; Max-Age=" + maxAge
                + "; Secure; HttpOnly; SameSite=Lax");
    }
}
