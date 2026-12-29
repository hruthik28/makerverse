package com.makerverse.identity;

import com.makerverse.platform.security.JdbcOpaqueSessionSecurityContextRepository;
import com.makerverse.platform.security.OpaqueTokenSupport;
import com.makerverse.platform.security.ClientAddressResolver;
import com.makerverse.identity.OwnerPrincipal;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Login/session/logout HTTP lifecycle; every write is guarded by CsrfOriginFilter. */
@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class AuthLifecycleController {
    public record LoginRequest(@NotNull @Email @Size(max = 254) String email,
                               @NotNull @Size(max = 1024) String password) { }
    public record UserView(UUID id, String email, boolean guest) {
        public UserView(UUID id, String email) { this(id, email, false); }
    }
    public record LoginView(UserView user, String csrfToken) { }
    private record Account(UUID id, String email, String hash, String status, boolean verified,
                           boolean disabled, long credentialVersion) { }

    private static final RowMapper<Account> ACCOUNT = (row, n) -> new Account(
            row.getObject("id", UUID.class), row.getString("email_normalized"), row.getString("password_hash"),
            row.getString("registration_status"), row.getTimestamp("email_verified_at") != null,
            row.getTimestamp("disabled_at") != null, row.getLong("credential_version"));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final PasswordEncoder passwords;
    private final PasswordPolicy policy;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver clientAddresses;
    private final CsrfTokenCipher csrfCipher;
    private final String dummyPasswordHash;

    public AuthLifecycleController(JdbcTemplate jdbc, TransactionTemplate transactions, PasswordEncoder passwords,
                                   PersistentRateLimiter limits, ClientAddressResolver clientAddresses,
                                   @Value("${makerverse.security.csrf.active-key-id:}") String keyId,
                                   @Value("${makerverse.security.csrf.active-key:}") String key,
                                   @Value("${makerverse.security.csrf.decryption-keys:}") String previousKeys) {
        this.jdbc = jdbc;
        this.transactions = transactions;
        this.passwords = passwords;
        this.policy = new PasswordPolicy();
        this.limits = limits;
        this.clientAddresses = clientAddresses;
        this.csrfCipher = new CsrfTokenCipher(keyId, key, previousKeys);
        this.dummyPasswordHash = passwords.encode(UUID.randomUUID().toString() + "-dummy-authentication-value");
    }

    @PostMapping("/api/v1/auth/login")
    public ResponseEntity<LoginView> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
                                           HttpServletResponse response) {
        String email = normalizeEmail(body.email());
        limits.admit("auth:login", clientAddresses.resolve(request), email);
        boolean policyValid;
        try { policy.validate(body.password()); policyValid = true; }
        catch (PasswordPolicy.Violation invalid) { policyValid = false; }
        final boolean validPasswordShape = policyValid;

        LoginView result = transactions.execute(status -> {
            Account account = null;
            try {
                account = jdbc.queryForObject("""
                        SELECT id,email_normalized,password_hash,registration_status,email_verified_at,disabled_at,credential_version
                          FROM app_user WHERE email_normalized=? AND guest_expires_at IS NULL FOR UPDATE
                        """, ACCOUNT, email);
            } catch (org.springframework.dao.EmptyResultDataAccessException absent) {
                // Continue through the same Argon2 verification path for unknown identities.
            }
            boolean matches = passwords.matches(body.password() == null ? "" : body.password(),
                    account == null ? dummyPasswordHash : account.hash());
            if (!validPasswordShape || account == null || !matches || !"ACTIVE".equals(account.status())
                    || !account.verified() || account.disabled()) throw new BadCredentials();

            byte[] oldSessionHash = cookieHash(request, JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
            boolean authenticatedReauthentication = SecurityContextHolder.getContext().getAuthentication() != null
                    && SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof OwnerPrincipal;
            byte[] preAuthHash = cookieHash(request, "__Host-MAKERVERSE-PREAUTH");
            if (preAuthHash != null) {
                if (jdbc.update("DELETE FROM pre_auth_session WHERE token_hash=? AND expires_at>CURRENT_TIMESTAMP",
                        (Object) preAuthHash) != 1) throw new BadCredentials();
            } else if (!authenticatedReauthentication) {
                throw new BadCredentials();
            }

            if (oldSessionHash != null) jdbc.update("UPDATE auth_session SET revoked_at=CURRENT_TIMESTAMP WHERE token_hash=? AND revoked_at IS NULL",
                    (Object) oldSessionHash);

            String sessionToken = OpaqueTokenSupport.generate();
            String csrfToken = OpaqueTokenSupport.generate();
            byte[] csrfBytes = csrfToken.getBytes(StandardCharsets.US_ASCII);
            jdbc.update("""
                    INSERT INTO auth_session(id,user_id,token_hash,csrf_token_hash,csrf_token_ciphertext,
                        csrf_encryption_key_id,credential_version,created_at,last_seen_at,idle_expires_at,absolute_expires_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP + INTERVAL '60 minutes', CURRENT_TIMESTAMP + INTERVAL '24 hours')
                    """, UUID.randomUUID(), account.id(), OpaqueTokenSupport.hashToken(sessionToken),
                    OpaqueTokenSupport.hashToken(csrfToken), csrfCipher.encrypt(csrfBytes), csrfCipher.activeKeyId(),
                    account.credentialVersion());
            setSessionCookie(response, sessionToken, -1);
            expireCookie(response, "__Host-MAKERVERSE-PREAUTH");
            return new LoginView(new UserView(account.id(), account.email()), csrfToken);
        });
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping("/api/v1/auth/session")
    public ResponseEntity<UserView> session() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal principal))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new UserView(principal.userId(), principal.email(), principal.guest()));
    }

    @PostMapping("/api/v1/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal principal))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        byte[] tokenHash = cookieHash(request, JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        if (principal.guest()) jdbc.update("UPDATE app_user SET guest_expires_at=CURRENT_TIMESTAMP WHERE id=? AND guest_expires_at IS NOT NULL", principal.userId());
        if (tokenHash != null) jdbc.update("""
                UPDATE auth_session SET revoked_at=CURRENT_TIMESTAMP
                 WHERE token_hash=? AND user_id=? AND revoked_at IS NULL
                """, tokenHash, principal.userId());
        expireCookie(response, JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    private static String normalizeEmail(String email) { return email.strip().toLowerCase(Locale.ROOT); }
    private static byte[] cookieHash(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) for (Cookie cookie : cookies) if (name.equals(cookie.getName())) return OpaqueTokenSupport.hashCookie(cookie.getValue());
        return null;
    }
    private static void setSessionCookie(HttpServletResponse response, String value, int maxAge) {
        response.addHeader("Set-Cookie", JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE + "=" + value
                + "; Path=/; Secure; HttpOnly; SameSite=Lax" + (maxAge < 0 ? "" : "; Max-Age=" + maxAge));
    }
    private static void expireCookie(HttpServletResponse response, String name) {
        response.addHeader("Set-Cookie", name + "=; Path=/; Max-Age=0; Secure; HttpOnly; SameSite=Lax");
    }
    public static final class BadCredentials extends RuntimeException { }
}
