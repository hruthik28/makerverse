package com.makerverse.platform.security;

import java.net.URI;
import java.util.Locale;

/** Exact browser-origin allowlist comparison. Empty configuration denies all unsafe requests. */
public final class SameOriginPolicy {
    private final String configuredOrigin;

    public SameOriginPolicy(String configuredOrigin) {
        this.configuredOrigin = canonicalOrigin(configuredOrigin);
    }

    public boolean allows(String candidate) {
        String normalized = canonicalOrigin(candidate);
        return !configuredOrigin.isEmpty() && configuredOrigin.equals(normalized);
    }

    private static String canonicalOrigin(String value) {
        if (value == null || value.isBlank() || value.equals("null")) return "";
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || uri.getRawUserInfo() != null
                    || uri.getRawQuery() != null || uri.getRawFragment() != null
                    || !(uri.getRawPath() == null || uri.getRawPath().isEmpty())) return "";
            scheme = scheme.toLowerCase(Locale.ROOT);
            if (!scheme.equals("https") && !scheme.equals("http")) return "";
            int port = uri.getPort();
            if ((scheme.equals("https") && port == 443) || (scheme.equals("http") && port == 80)) port = -1;
            return scheme + "://" + host.toLowerCase(Locale.ROOT) + (port < 0 ? "" : ":" + port);
        } catch (IllegalArgumentException malformed) {
            return "";
        }
    }
}
