package com.makerverse.identity;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Minimal authenticated owner identity; credentials never enter the request security context. */
public record OwnerPrincipal(UUID userId, String email, boolean guest) implements UserDetails {
    public OwnerPrincipal(UUID userId, String email) { this(userId, email, false); }
    private static final List<GrantedAuthority> AUTHORITIES =
            List.of(new SimpleGrantedAuthority("APP_USER"));

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return guest ? List.of(new SimpleGrantedAuthority("APP_GUEST")) : AUTHORITIES;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public String getUsername() {
        return email;
    }
}
