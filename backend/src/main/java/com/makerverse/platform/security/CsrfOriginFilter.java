package com.makerverse.platform.security;

import com.makerverse.platform.api.RequestTraceFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;

/** Enforces same-origin and database-backed CSRF checks on unsafe API deliveries. */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class CsrfOriginFilter extends OncePerRequestFilter {
    private static final String CHECK_CSRF = """
            SELECT EXISTS (
                SELECT 1 FROM pre_auth_session
                 WHERE token_hash = ? AND csrf_token_hash = ? AND expires_at > CURRENT_TIMESTAMP
                UNION ALL
                SELECT 1 FROM auth_session s JOIN app_user u ON u.id = s.user_id
                 WHERE s.token_hash = ? AND s.csrf_token_hash = ? AND s.revoked_at IS NULL
                   AND s.idle_expires_at > CURRENT_TIMESTAMP AND s.absolute_expires_at > CURRENT_TIMESTAMP
                   AND s.credential_version = u.credential_version AND u.registration_status = 'ACTIVE'
                   AND u.email_verified_at IS NOT NULL AND u.disabled_at IS NULL
                   AND (u.guest_expires_at IS NULL OR u.guest_expires_at > CURRENT_TIMESTAMP)
            )
            """;
    private final JdbcTemplate jdbc;
    private final SameOriginPolicy originPolicy;

    public CsrfOriginFilter(JdbcTemplate jdbc, SameOriginPolicy originPolicy) {
        this.jdbc = jdbc;
        this.originPolicy = originPolicy;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        return method.equals("GET") || method.equals("HEAD") || method.equals("OPTIONS");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String origin = request.getHeader("Origin");
        if (origin == null) origin = originFromReferer(request.getHeader("Referer"));
        if (!originPolicy.allows(origin)) {
            reject(response, request, 403, "ORIGIN_REJECTED", "Request origin is not allowed.");
            return;
        }
        byte[] csrfHash = OpaqueTokenSupport.hashCookie(request.getHeader("X-CSRF-TOKEN"));
        byte[] sessionHash = cookieHash(request, JdbcOpaqueSessionSecurityContextRepository.SESSION_COOKIE);
        byte[] preAuthHash = cookieHash(request, "__Host-MAKERVERSE-PREAUTH");
        if (csrfHash == null || (sessionHash == null && preAuthHash == null)) {
            reject(response, request, 403, "CSRF_REJECTED", "Request verification failed.");
            return;
        }
        try {
            Boolean valid = jdbc.queryForObject(CHECK_CSRF, Boolean.class,
                    preAuthHash == null ? new byte[32] : preAuthHash, csrfHash,
                    sessionHash == null ? new byte[32] : sessionHash, csrfHash);
            if (!Boolean.TRUE.equals(valid)) {
                reject(response, request, 403, "CSRF_REJECTED", "Request verification failed.");
                return;
            }
        } catch (DataAccessException unavailable) {
            reject(response, request, 503, "SECURITY_CONTROL_UNAVAILABLE",
                    "Request verification is temporarily unavailable.");
            return;
        }
        chain.doFilter(request, response);
    }

    private static String originFromReferer(String referer) {
        if (referer == null) return null;
        try {
            URI uri = URI.create(referer);
            if (uri.getScheme() == null || uri.getHost() == null || uri.getRawUserInfo() != null) return null;
            return uri.getScheme() + "://" + uri.getRawAuthority();
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    private static byte[] cookieHash(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie cookie : cookies) if (name.equals(cookie.getName())) return OpaqueTokenSupport.hashCookie(cookie.getValue());
        return null;
    }

    private static void reject(HttpServletResponse response, HttpServletRequest request,
                               int status, String code, String detail) throws IOException {
        Object trace = request.getAttribute(RequestTraceFilter.TRACE_ID_ATTRIBUTE);
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Request rejected\",\"status\":"
                + status + ",\"detail\":\"" + detail + "\",\"code\":\"" + code
                + "\",\"traceId\":\"" + (trace instanceof String s ? s : "unavailable") + "\"}");
    }
}
