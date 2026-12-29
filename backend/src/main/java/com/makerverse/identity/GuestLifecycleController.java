package com.makerverse.identity;

import com.makerverse.platform.security.ClientAddressResolver;
import com.makerverse.platform.security.JdbcOpaqueSessionSecurityContextRepository;
import com.makerverse.platform.security.OpaqueTokenSupport;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.util.UUID;

/** Explicitly enabled local demonstration identities. No credential can authenticate a guest. */
@RestController
@Profile("local-guest & !production")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(name = "MAKERVERSE_GUEST_ENABLED", havingValue = "true")
public final class GuestLifecycleController {
    public record GuestView(AuthLifecycleController.UserView user, String csrfToken, boolean guest) { }
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final CsrfTokenCipher cipher;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;

    public GuestLifecycleController(JdbcTemplate jdbc, TransactionTemplate transactions,
            PersistentRateLimiter limits, ClientAddressResolver addresses,
            @Value("${makerverse.security.allowed-origin:}") String origin,
            @Value("${makerverse.security.csrf.active-key-id:}") String keyId,
            @Value("${makerverse.security.csrf.active-key:}") String key,
            @Value("${makerverse.security.csrf.decryption-keys:}") String previous) {
        URI uri = URI.create(origin);
        if (!("localhost".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost()))
                || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))) {
            throw new IllegalStateException("Guest mode requires a local origin.");
        }
        this.jdbc = jdbc;
        this.transactions = transactions;
        this.limits = limits;
        this.addresses = addresses;
        this.cipher = new CsrfTokenCipher(keyId, key, previous);
    }

    @PostMapping("/api/v1/auth/guest")
    public ResponseEntity<GuestView> enter(HttpServletRequest request, HttpServletResponse response) {
        limits.admit("auth:guest", addresses.resolve(request), null);
        byte[] preAuth = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("__Host-MAKERVERSE-PREAUTH".equals(cookie.getName())) {
                    preAuth = OpaqueTokenSupport.hashCookie(cookie.getValue());
                }
            }
        }
        if (preAuth == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        byte[] tokenHash = preAuth;
        GuestView view = transactions.execute(status -> {
            if (jdbc.update("DELETE FROM pre_auth_session WHERE token_hash=? AND expires_at>CURRENT_TIMESTAMP",
                    (Object) tokenHash) != 1) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            UUID id = UUID.randomUUID();
            String email = "guest-" + id + "@guest.invalid";
            jdbc.update("""
                    INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,
                        registration_expires_at,password_hash,credential_version,created_at,updated_at,
                        password_changed_at,guest_expires_at)
                    VALUES (?,?,'ACTIVE',CURRENT_TIMESTAMP,NULL,'!guest',1,CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '2 hours')
                    """, id, email);
            String session = OpaqueTokenSupport.generate();
            String csrf = OpaqueTokenSupport.generate();
            jdbc.update("""
                    INSERT INTO auth_session(id,user_id,token_hash,csrf_token_hash,csrf_token_ciphertext,
                        csrf_encryption_key_id,credential_version,created_at,last_seen_at,idle_expires_at,absolute_expires_at)
                    VALUES (?,?,?,?,?,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP + INTERVAL '60 minutes',CURRENT_TIMESTAMP + INTERVAL '2 hours')
                    """, UUID.randomUUID(), id, OpaqueTokenSupport.hashToken(session),
                    OpaqueTokenSupport.hashToken(csrf), cipher.encrypt(csrf.getBytes(StandardCharsets.US_ASCII)),
                    cipher.activeKeyId());
            response.addHeader("Set-Cookie", JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE
                    + "=" + session + "; Path=/; Secure; HttpOnly; SameSite=Lax");
            response.addHeader("Set-Cookie", "__Host-MAKERVERSE-PREAUTH=; Path=/; Max-Age=0; Secure; HttpOnly; SameSite=Lax");
            return new GuestView(new AuthLifecycleController.UserView(id, email, true), csrf, true);
        });
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(view);
    }
}
