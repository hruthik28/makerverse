package com.makerverse.platform.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;
import java.util.regex.Pattern;

/** Allow only audited read, export and session operations in recovery mode. */
public final class ForwardRecoveryFilter extends OncePerRequestFilter {
    private static final String ID = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";
    private static final Pattern READ = Pattern.compile(
            "/api/v1/(?:projects/" + ID
            + "|(?:book|brick)/saved-configurations/" + ID + "/revisions/[1-9][0-9]{0,18}"
            + "|brick/saved-configurations/" + ID + "/revisions)");
    private static final Pattern EXPORT = Pattern.compile("/api/v1/projects/" + ID + "/exports");
    private static final Pattern ASSET = Pattern.compile("/assets/[a-zA-Z0-9_./-]+");
    private static final Set<String> READS = Set.of("/", "/index.html", "/favicon.svg", "/landing.html",
            "/landing.css", "/og-makerverse.png", "/paper-workspace.png", "/robots.txt", "/sitemap.xml",
            "/api/v1/health", "/api/v1/health/live", "/api/v1/health/ready", "/api/v1/auth/csrf",
            "/api/v1/auth/session", "/api/v1/projects", "/api/v1/brick/catalogue");
    private final ForwardRecoveryMode mode;

    public ForwardRecoveryFilter(ForwardRecoveryMode mode) { this.mode = mode; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!mode.enabled() || allowed(request.getMethod(), request.getRequestURI(), request.getContextPath())) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(503);
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":503,\"code\":\"RECOVERY_READ_ONLY\","
                + "\"title\":\"Read-only recovery\",\"detail\":\"This operation is unavailable during recovery.\"}");
    }

    static boolean allowed(String method, String uri, String contextPath) {
        if (uri == null || contextPath == null || !uri.startsWith(contextPath)) return false;
        String path = uri.substring(contextPath.length());
        // Reject ambiguous encodings and path parameters before matching the allowlist.
        if (path.contains("%") || path.contains(";") || path.contains("\\") || path.contains("..")
                || path.contains("//")) return false;
        if ("GET".equals(method) || "HEAD".equals(method)) {
            return READS.contains(path) || READ.matcher(path).matches() || ASSET.matcher(path).matches();
        }
        return "POST".equals(method) && ("/api/v1/auth/login".equals(path)
                || "/api/v1/auth/logout".equals(path) || EXPORT.matcher(path).matches());
    }
}
