package com.makerverse.platform.security;

import com.makerverse.identity.OwnerPrincipal;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.DeferredSecurityContext;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;


@Component
public final class JdbcOpaqueSessionSecurityContextRepository implements SecurityContextRepository {
    public static final String SESSION_COOKIE = "__Host-MAKERSESSION";

    private static final String LOAD_SESSION = """
            SELECT u.id, u.email_normalized, u.guest_expires_at
              FROM auth_session s
              JOIN app_user u ON u.id = s.user_id
             WHERE s.token_hash = ?
               AND s.revoked_at IS NULL
               AND s.idle_expires_at > CURRENT_TIMESTAMP
               AND s.absolute_expires_at > CURRENT_TIMESTAMP
               AND s.credential_version = u.credential_version
               AND u.registration_status = 'ACTIVE'
               AND u.email_verified_at IS NOT NULL
               AND u.disabled_at IS NULL
               AND (u.guest_expires_at IS NULL OR u.guest_expires_at > CURRENT_TIMESTAMP)
            """;
    private static final String TOUCH_SESSION = """
            UPDATE auth_session s
               SET last_seen_at = CURRENT_TIMESTAMP,
                   idle_expires_at = LEAST(CURRENT_TIMESTAMP + INTERVAL '60 minutes', s.absolute_expires_at)
              FROM app_user u
             WHERE s.token_hash = ?
               AND s.user_id = u.id
               AND s.revoked_at IS NULL
               AND s.idle_expires_at > CURRENT_TIMESTAMP
               AND s.absolute_expires_at > CURRENT_TIMESTAMP
               AND s.credential_version = u.credential_version
               AND u.registration_status = 'ACTIVE'
               AND u.email_verified_at IS NOT NULL
               AND u.disabled_at IS NULL
               AND (u.guest_expires_at IS NULL OR u.guest_expires_at > CURRENT_TIMESTAMP)
            """;
    private static final RowMapper<OwnerPrincipal> PRINCIPAL_MAPPER = (row, ignored) ->
            new OwnerPrincipal(row.getObject("id", java.util.UUID.class), row.getString("email_normalized"), row.getTimestamp("guest_expires_at") != null);

    private final JdbcTemplate jdbc;
    private final boolean guestEnabled;

    @org.springframework.beans.factory.annotation.Autowired
    public JdbcOpaqueSessionSecurityContextRepository(JdbcTemplate jdbc, org.springframework.core.env.Environment environment) {
        this.jdbc = jdbc;
        this.guestEnabled = environment.acceptsProfiles(org.springframework.core.env.Profiles.of("local-guest & !production"))
                && environment.getProperty("MAKERVERSE_GUEST_ENABLED", Boolean.class, false);
    }

    public JdbcOpaqueSessionSecurityContextRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.guestEnabled = false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public SecurityContext loadContext(HttpRequestResponseHolder requestResponseHolder) {
        return loadFor(requestResponseHolder.getRequest());
    }

    @Override
    public DeferredSecurityContext loadDeferredContext(HttpServletRequest request) {
        return new DeferredSecurityContext() {
            private SecurityContext context;
            private boolean generated;

            @Override
            public SecurityContext get() {
                if (context == null) {
                    context = loadFor(request);
                    generated = context.getAuthentication() == null;
                }
                return context;
            }

            @Override
            public boolean isGenerated() {
                if (context == null) {
                    get();
                }
                return generated;
            }
        };
    }

    private SecurityContext loadFor(HttpServletRequest request) {
        byte[] tokenHash = readTokenHash(request);
        if (tokenHash == null) {
            return SecurityContextHolder.createEmptyContext();
        }
        try {
            OwnerPrincipal principal = jdbc.queryForObject(LOAD_SESSION, PRINCIPAL_MAPPER, (Object) tokenHash);
            if (principal == null || (principal.guest() && !guestEnabled) || jdbc.update(TOUCH_SESSION, (Object) tokenHash) != 1) {
                return SecurityContextHolder.createEmptyContext();
            }
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    principal, null, principal.getAuthorities()));
            return context;
        } catch (EmptyResultDataAccessException invalidOrExpired) {
            return SecurityContextHolder.createEmptyContext();
        } catch (DataAccessException unavailable) {
            throw new AuthenticationServiceException("Session validation is temporarily unavailable.", unavailable);
        }
    }

    @Override
    public void saveContext(SecurityContext context, HttpServletRequest request, HttpServletResponse response) {
        // Login and rotation persist the session row before setting its opaque cookie.
    }

    @Override
    public boolean containsContext(HttpServletRequest request) {
        return readTokenHash(request) != null;
    }

    private static byte[] readTokenHash(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (SESSION_COOKIE.equals(cookie.getName())) {
                return OpaqueTokenSupport.hashCookie(cookie.getValue());
            }
        }
        return null;
    }

}
