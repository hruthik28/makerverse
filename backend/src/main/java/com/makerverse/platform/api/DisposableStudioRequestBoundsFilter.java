package com.makerverse.platform.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Bounds existing disposable Book and Brick JSON routes before MVC deserialization. */
@Component
@Profile("makerverse-disposable-e2e | acceptance")
public final class DisposableStudioRequestBoundsFilter extends OncePerRequestFilter {
    static final int BODY_BYTES = 2 * 1024 * 1024;
    static final int CONFIG_BYTES = 1024 * 1024;
    private final ObjectMapper mapper = new ObjectMapper();

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !"POST".equals(request.getMethod()) || !(path.startsWith("/api/v1/book/calculations")
                || path.startsWith("/api/v1/brick/calculations")
                || path.startsWith("/api/v1/book/saved-configurations")
                || path.startsWith("/api/v1/brick/saved-configurations"));
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        byte[] bytes = request.getInputStream().readNBytes(BODY_BYTES + 1);
        if (bytes.length > BODY_BYTES) { reject(response); return; }
        try {
            var root = mapper.readTree(bytes);
            var config = root != null && root.has("configuration") ? root.get("configuration") : root;
            if (config != null && config.toString().getBytes(StandardCharsets.UTF_8).length > CONFIG_BYTES) {
                reject(response); return;
            }
        } catch (RuntimeException malformed) {
            // Let the existing MVC validation produce its standard malformed JSON response.
        }
        chain.doFilter(new BufferedRequest(request, bytes), response);
    }

    private static void reject(HttpServletResponse response) {
        response.setStatus(413);
        response.setHeader("Cache-Control", "no-store");
    }

    private static final class BufferedRequest extends HttpServletRequestWrapper {
        private final byte[] bytes;
        BufferedRequest(HttpServletRequest request, byte[] bytes) { super(request); this.bytes = bytes; }
        @Override public ServletInputStream getInputStream() {
            var input = new ByteArrayInputStream(bytes);
            return new ServletInputStream() {
                @Override public int read() { return input.read(); }
                @Override public int read(byte[] b, int off, int len) { return input.read(b, off, len); }
                @Override public boolean isFinished() { return input.available() == 0; }
                @Override public boolean isReady() { return true; }
                @Override public void setReadListener(ReadListener listener) { throw new UnsupportedOperationException(); }
            };
        }
        @Override public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
