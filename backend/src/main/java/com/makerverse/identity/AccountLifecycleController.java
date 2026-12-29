package com.makerverse.identity;

import com.makerverse.platform.security.JdbcOpaqueSessionSecurityContextRepository;
import com.makerverse.platform.security.OpaqueTokenSupport;
import com.makerverse.platform.security.ClientAddressResolver;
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
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/** Account enrollment and credential recovery. Secret-bearing values never enter response bodies or logs. */
@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class AccountLifecycleController {
    public record RegistrationRequest(@NotNull @Email @Size(max = 254) String email,
                                     @NotNull @Size(max = 1024) String password) { }
    public record EmailRequest(@NotNull @Email @Size(max = 254) String email) { }
    public record VerifyRequest(@NotNull @Size(max = 43) String token) { }
    public record ResetRequest(@NotNull @Size(max = 43) String token,
                               @NotNull @Size(max = 1024) String newPassword) { }
    public record PasswordChangeRequest(@NotNull @Size(max = 1024) String currentPassword,
                                        @NotNull @Size(max = 1024) String newPassword) { }
    public record Acknowledgement(String status, String message) { }
    private record User(UUID id, String email, String passwordHash, String registrationStatus,
                        boolean verified, boolean disabled, long credentialVersion) { }
    private record SessionResult(AuthLifecycleController.LoginView view, String sessionToken) { }

    private static final String REGISTRATION_ACK = "If this address can be registered, verification instructions will be sent.";
    private static final String RESET_ACK = "If this address is associated with an account, reset instructions will be sent.";
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final PasswordEncoder passwords;
    private final PasswordPolicy policy = new PasswordPolicy();
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver clientAddresses;
    private final DeliverySecretCipher deliveryCipher;
    private final CsrfTokenCipher csrfCipher;

    public AccountLifecycleController(JdbcTemplate jdbc, TransactionTemplate transactions, PasswordEncoder passwords,
                                      PersistentRateLimiter limits, ClientAddressResolver clientAddresses,
                                      DeliverySecretCipher deliveryCipher,
                                      @Value("${makerverse.security.csrf.active-key-id:}") String csrfKeyId,
                                      @Value("${makerverse.security.csrf.active-key:}") String csrfKey,
                                      @Value("${makerverse.security.csrf.decryption-keys:}") String csrfPreviousKeys) {
        this.jdbc = jdbc;
        this.transactions = transactions;
        this.passwords = passwords;
        this.limits = limits;
        this.clientAddresses = clientAddresses;
        this.deliveryCipher = deliveryCipher;
        this.csrfCipher = new CsrfTokenCipher(csrfKeyId, csrfKey, csrfPreviousKeys);
    }

    @PostMapping("/api/v1/auth/registrations")
    public ResponseEntity<Acknowledgement> register(@Valid @RequestBody RegistrationRequest body,
                                                    HttpServletRequest request) {
        String email = normalize(body.email());
        limits.admit("auth:register", clientAddresses.resolve(request), email);
        validatePassword(body.password(), "/password");
        deliveryCipher.requireConfigured();
        String passwordHash = passwords.encode(body.password());
        String rawToken = OpaqueTokenSupport.generate();
        transactions.executeWithoutResult(tx -> {
            UUID userId = UUID.randomUUID();
            int inserted = jdbc.update("""
                    INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,registration_expires_at,
                        password_hash,credential_version,created_at,updated_at,password_changed_at,disabled_at)
                    VALUES (?,?,'PENDING_VERIFICATION',NULL,CURRENT_TIMESTAMP + INTERVAL '7 days',?,1,
                        CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,NULL)
                    ON CONFLICT (email_normalized) DO NOTHING
                    """, userId, email, passwordHash);
            if (inserted == 1) issueVerification(userId, rawToken);
        });
        return accepted(REGISTRATION_ACK);
    }

    @PostMapping("/api/v1/auth/registrations/resend")
    public ResponseEntity<Acknowledgement> resend(@Valid @RequestBody EmailRequest body, HttpServletRequest request) {
        String email = normalize(body.email());
        limits.admit("auth:verification-resend", clientAddresses.resolve(request), email);
        deliveryCipher.requireConfigured();
        String token = OpaqueTokenSupport.generate();
        transactions.executeWithoutResult(tx -> {
            User user = findByEmail(email, true);
            if (user == null || !"PENDING_VERIFICATION".equals(user.registrationStatus())
                    || user.disabled()) return;
            jdbc.update("UPDATE email_verification_token SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND used_at IS NULL AND revoked_at IS NULL",
                    user.id());
            jdbc.update("UPDATE auth_email_outbox SET status='EXPIRED',encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code='TOKEN_REPLACED' WHERE user_id=? AND message_kind='VERIFY_EMAIL' AND status IN ('PENDING','SENDING')",
                    user.id());
            issueVerification(user.id(), token);
        });
        return accepted(REGISTRATION_ACK);
    }

    @PostMapping("/api/v1/auth/registrations/verify")
    public ResponseEntity<AuthLifecycleController.LoginView> verify(@Valid @RequestBody VerifyRequest body,
                                                                     HttpServletRequest request,
                                                                     HttpServletResponse response) {
        limits.admit("auth:verification-complete", clientAddresses.resolve(request), null);
        byte[] preAuthHash = cookieHash(request, "__Host-MAKERVERSE-PREAUTH");
        if (preAuthHash == null) throw new InvalidVerificationToken();
        SessionResult session = transactions.execute(tx -> {
            var token = jdbc.query("""
                    SELECT t.id,t.user_id FROM email_verification_token t
                    JOIN app_user u ON u.id=t.user_id
                    WHERE t.token_hash=? AND t.used_at IS NULL AND t.revoked_at IS NULL
                      AND t.expires_at>CURRENT_TIMESTAMP AND u.registration_expires_at>CURRENT_TIMESTAMP
                      AND u.registration_status='PENDING_VERIFICATION' AND u.disabled_at IS NULL
                    FOR UPDATE OF t,u
                    """, (rs, row) -> new UUID[]{rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)},
                    OpaqueTokenSupport.hashToken(body.token()));
            if (token.isEmpty()) throw new InvalidVerificationToken();
            UUID tokenId = token.getFirst()[0], userId = token.getFirst()[1];
            User user = findById(userId, false);
            if (jdbc.update("UPDATE pre_auth_session SET expires_at=CURRENT_TIMESTAMP WHERE token_hash=? AND expires_at>CURRENT_TIMESTAMP",
                    preAuthHash) != 1) throw new InvalidVerificationToken();
            if (jdbc.update("UPDATE email_verification_token SET used_at=CURRENT_TIMESTAMP WHERE id=? AND used_at IS NULL AND revoked_at IS NULL",
                    tokenId) != 1) throw new InvalidVerificationToken();
            jdbc.update("UPDATE app_user SET registration_status='ACTIVE',email_verified_at=CURRENT_TIMESTAMP,registration_expires_at=NULL,updated_at=CURRENT_TIMESTAMP WHERE id=? AND registration_status='PENDING_VERIFICATION'",
                    userId);
            jdbc.update("UPDATE email_verification_token SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND id<>? AND used_at IS NULL AND revoked_at IS NULL",
                    userId, tokenId);
            jdbc.update("UPDATE auth_email_outbox SET status='EXPIRED',encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code='TOKEN_CONSUMED' WHERE verification_token_id=? AND status IN ('PENDING','SENDING')",
                    tokenId);
            jdbc.update("DELETE FROM pre_auth_session WHERE token_hash=?", preAuthHash);
            return createSession(user, request, response, preAuthHash);
        });
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(session.view());
    }

    @PostMapping("/api/v1/auth/password/reset-requests")
    public ResponseEntity<Acknowledgement> requestReset(@Valid @RequestBody EmailRequest body,
                                                        HttpServletRequest request) {
        String email = normalize(body.email());
        limits.admit("auth:reset-request", clientAddresses.resolve(request), email);
        deliveryCipher.requireConfigured();
        String token = OpaqueTokenSupport.generate();
        transactions.executeWithoutResult(tx -> {
            User user = findByEmail(email, true);
            if (user == null || !"ACTIVE".equals(user.registrationStatus()) || !user.verified() || user.disabled()) return;
            jdbc.update("UPDATE password_reset_token SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND used_at IS NULL AND revoked_at IS NULL",
                    user.id());
            jdbc.update("UPDATE auth_email_outbox SET status='EXPIRED',encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code='TOKEN_REPLACED' WHERE user_id=? AND message_kind='PASSWORD_RESET' AND status IN ('PENDING','SENDING')",
                    user.id());
            UUID tokenId = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO password_reset_token(id,user_id,token_hash,credential_version,created_at,expires_at)
                    VALUES (?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '30 minutes')
                    """, tokenId, user.id(), OpaqueTokenSupport.hashToken(token), user.credentialVersion());
            enqueue(user.id(), "PASSWORD_RESET", null, tokenId, token, 30);
        });
        return accepted(RESET_ACK);
    }

    @PostMapping("/api/v1/auth/password/resets")
    public ResponseEntity<Void> completeReset(@Valid @RequestBody ResetRequest body, HttpServletRequest request) {
        limits.admit("auth:reset-complete", clientAddresses.resolve(request), null);
        validatePassword(body.newPassword(), "/newPassword");
        byte[] tokenHash = OpaqueTokenSupport.hashToken(body.token());
        var ownerRows=jdbc.query("""
                SELECT t.user_id FROM password_reset_token t JOIN app_user u ON u.id=t.user_id
                 WHERE t.token_hash=? AND t.used_at IS NULL AND t.revoked_at IS NULL
                   AND t.expires_at>CURRENT_TIMESTAMP AND t.credential_version=u.credential_version
                   AND u.registration_status='ACTIVE' AND u.email_verified_at IS NOT NULL AND u.disabled_at IS NULL
                """,(rs,row)->rs.getObject(1,UUID.class),tokenHash);
        if(ownerRows.isEmpty()) throw new InvalidResetToken();
        limits.admit("auth:reset-complete-account",clientAddresses.resolve(request),ownerRows.getFirst().toString());
        String newHash = passwords.encode(body.newPassword());
        transactions.executeWithoutResult(tx -> {
            var rows = jdbc.query("""
                    SELECT t.id,t.user_id,t.credential_version FROM password_reset_token t
                    JOIN app_user u ON u.id=t.user_id
                    WHERE t.token_hash=? AND t.used_at IS NULL AND t.revoked_at IS NULL
                      AND t.expires_at>CURRENT_TIMESTAMP AND t.credential_version=u.credential_version
                      AND u.registration_status='ACTIVE' AND u.email_verified_at IS NOT NULL AND u.disabled_at IS NULL
                    FOR UPDATE OF t,u
                    """, (rs, row) -> new Object[]{rs.getObject(1, UUID.class),rs.getObject(2, UUID.class),rs.getLong(3)}, tokenHash);
            if (rows.isEmpty()) throw new InvalidResetToken();
            UUID tokenId=(UUID) rows.getFirst()[0], userId=(UUID) rows.getFirst()[1];
            jdbc.update("UPDATE app_user SET password_hash=?,credential_version=credential_version+1,password_changed_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                    newHash, userId);
            jdbc.update("UPDATE password_reset_token SET used_at=CURRENT_TIMESTAMP WHERE id=?", tokenId);
            jdbc.update("UPDATE password_reset_token SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND id<>? AND used_at IS NULL AND revoked_at IS NULL",
                    userId, tokenId);
            jdbc.update("UPDATE auth_email_outbox SET status='EXPIRED',encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code='TOKEN_CONSUMED' WHERE user_id=? AND message_kind='PASSWORD_RESET' AND status IN ('PENDING','SENDING')",
                    userId);
            jdbc.update("UPDATE auth_session SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND revoked_at IS NULL", userId);
        });
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/api/v1/auth/password/change")
    public ResponseEntity<AuthLifecycleController.LoginView> changePassword(@Valid @RequestBody PasswordChangeRequest body,
                                                                            HttpServletRequest request,
                                                                            HttpServletResponse response) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal owner))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        limits.admit("auth:password-change", clientAddresses.resolve(request), owner.userId().toString());
        validatePassword(body.newPassword(), "/newPassword");
        String newHash = passwords.encode(body.newPassword());
        byte[] sessionHash = cookieHash(request, JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        if (sessionHash == null) throw new AuthLifecycleController.BadCredentials();
        SessionResult result = transactions.execute(tx -> {
            User user = findById(owner.userId(), true);
            if (user == null || user.disabled() || !"ACTIVE".equals(user.registrationStatus())
                    || !user.verified() || !passwords.matches(body.currentPassword(), user.passwordHash()))
                throw new AuthLifecycleController.BadCredentials();
            jdbc.update("UPDATE app_user SET password_hash=?,credential_version=credential_version+1,password_changed_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                    newHash, user.id());
            jdbc.update("UPDATE password_reset_token SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND used_at IS NULL AND revoked_at IS NULL",
                    user.id());
            jdbc.update("UPDATE auth_email_outbox SET status='EXPIRED',encrypted_delivery_secret=NULL,lease_until=NULL,last_failure_code='TOKEN_REVOKED' WHERE user_id=? AND message_kind='PASSWORD_RESET' AND status IN ('PENDING','SENDING')",
                    user.id());
            jdbc.update("UPDATE auth_session SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND token_hash<>? AND revoked_at IS NULL",
                    user.id(), sessionHash);
            jdbc.update("UPDATE auth_session SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND token_hash=? AND revoked_at IS NULL",
                    user.id(), sessionHash);
            User updated = new User(user.id(),user.email(),newHash,"ACTIVE",true,false,user.credentialVersion()+1);
            return createSession(updated, request, response, null);
        });
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result.view());
    }

    private void issueVerification(UUID userId, String token) {
        UUID tokenId = UUID.randomUUID();
        jdbc.update("INSERT INTO email_verification_token(id,user_id,token_hash,created_at,expires_at) VALUES (?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '24 hours')",
                tokenId,userId,OpaqueTokenSupport.hashToken(token));
        enqueue(userId,"VERIFY_EMAIL",tokenId,null,token,24*60);
    }

    private void enqueue(UUID userId, String kind, UUID verificationId, UUID resetId, String token, int lifetimeMinutes) {
        jdbc.update("""
                INSERT INTO auth_email_outbox(id,user_id,message_kind,verification_token_id,password_reset_token_id,
                    encrypted_delivery_secret,encryption_key_id,payload_format_version,status,created_at,available_at,expires_at)
                VALUES (?,?,?,?,?,?,?,?, 'PENDING',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP + (? * INTERVAL '1 minute'))
                """,UUID.randomUUID(),userId,kind,verificationId,resetId,deliveryCipher.encrypt(token),deliveryCipher.keyId(),1,lifetimeMinutes);
    }

    private void validatePassword(String password, String pointer) {
        try { policy.validate(password); }
        catch (PasswordPolicy.Violation invalid) { throw new InvalidPasswordInput(pointer); }
    }

    private SessionResult createSession(User user, HttpServletRequest request, HttpServletResponse response, byte[] oldPreAuthHash) {
        if (oldPreAuthHash != null) jdbc.update("DELETE FROM pre_auth_session WHERE token_hash=?", oldPreAuthHash);
        String sessionToken=OpaqueTokenSupport.generate(), csrfToken=OpaqueTokenSupport.generate();
        jdbc.update("""
                INSERT INTO auth_session(id,user_id,token_hash,csrf_token_hash,csrf_token_ciphertext,csrf_encryption_key_id,
                    credential_version,created_at,last_seen_at,idle_expires_at,absolute_expires_at)
                VALUES (?,?,?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '60 minutes',CURRENT_TIMESTAMP + INTERVAL '24 hours')
                """,UUID.randomUUID(),user.id(),OpaqueTokenSupport.hashToken(sessionToken),OpaqueTokenSupport.hashToken(csrfToken),
                csrfCipher.encrypt(csrfToken.getBytes(StandardCharsets.US_ASCII)),csrfCipher.activeKeyId(),user.credentialVersion());
        setSessionCookie(response,sessionToken);
        expireCookie(response,"__Host-MAKERVERSE-PREAUTH");
        return new SessionResult(new AuthLifecycleController.LoginView(new AuthLifecycleController.UserView(user.id(),user.email()),csrfToken),sessionToken);
    }

    private User findByEmail(String email, boolean lock) {
        String sql="SELECT id,email_normalized,password_hash,registration_status,email_verified_at,disabled_at,credential_version FROM app_user WHERE guest_expires_at IS NULL AND email_normalized=?"+(lock?" FOR UPDATE":"");
        var rows=jdbc.query(sql,(rs,n)->mapUser(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getString(4),rs.getTimestamp(5)!=null,rs.getTimestamp(6)!=null,rs.getLong(7)),email);
        return rows.isEmpty()?null:rows.getFirst();
    }
    private User findById(UUID id, boolean lock) {
        String sql="SELECT id,email_normalized,password_hash,registration_status,email_verified_at,disabled_at,credential_version FROM app_user WHERE id=?"+(lock?" FOR UPDATE":"");
        return jdbc.queryForObject(sql,(rs,n)->mapUser(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getString(4),rs.getTimestamp(5)!=null,rs.getTimestamp(6)!=null,rs.getLong(7)),id);
    }
    private static User mapUser(UUID id,String email,String hash,String status,boolean verified,boolean disabled,long version){return new User(id,email,hash,status,verified,disabled,version);}
    private static String normalize(String email){return email.strip().toLowerCase(Locale.ROOT);}
    private static byte[] cookieHash(HttpServletRequest request,String name){Cookie[] cookies=request.getCookies();if(cookies!=null)for(Cookie cookie:cookies)if(name.equals(cookie.getName()))return OpaqueTokenSupport.hashCookie(cookie.getValue());return null;}
    private static ResponseEntity<Acknowledgement> accepted(String message){return ResponseEntity.status(HttpStatus.ACCEPTED).cacheControl(CacheControl.noStore()).body(new Acknowledgement("ACCEPTED",message));}
    private static void setSessionCookie(HttpServletResponse response,String value){response.addHeader("Set-Cookie",JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE+"="+value+"; Path=/; Secure; HttpOnly; SameSite=Lax");}
    private static void expireCookie(HttpServletResponse response,String name){response.addHeader("Set-Cookie",name+"=; Path=/; Max-Age=0; Secure; HttpOnly; SameSite=Lax");}
    public static final class InvalidVerificationToken extends RuntimeException { }
    public static final class InvalidResetToken extends RuntimeException { }
    public static final class InvalidPasswordInput extends RuntimeException {
        private final String pointer;
        public InvalidPasswordInput(String pointer) { this.pointer = pointer; }
        public String pointer() { return pointer; }
    }
}
