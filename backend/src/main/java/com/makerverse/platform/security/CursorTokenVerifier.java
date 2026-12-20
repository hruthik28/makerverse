package com.makerverse.platform.security;

import java.time.Instant;
import java.util.Objects;

/** Route-independent cursor codec, crypto and trusted-time verification; deliberately not wired to routes. */
public final class CursorTokenVerifier {
    private final CursorTokenCipher cipher;
    private final CursorClaimsCodec claimsCodec;
    private final TrustedClock clock;

    public CursorTokenVerifier(CursorTokenCipher cipher, CursorClaimsCodec claimsCodec, TrustedClock clock) {
        this.cipher = Objects.requireNonNull(cipher, "cursor cipher");
        this.claimsCodec = Objects.requireNonNull(claimsCodec, "claims codec");
        this.clock = Objects.requireNonNull(clock, "trusted database clock");
    }

    public String issue(CursorClaimsCodec.Claims claims) {
        Objects.requireNonNull(claims, "cursor claims");
        Instant issuedAt = trustedBoundary();
        CursorClaimsCodec.Claims issued = new CursorClaimsCodec.Claims(claims.route(), claims.resource(),
                claims.ownerId(), claims.query(), claims.sort(), claims.limit(), claims.last(),
                claims.consistency(), issuedAt, issuedAt.plus(CursorClaimsCodec.MAX_LIFETIME));
        byte[] canonical = claimsCodec.encode(issued);
        try { return cipher.seal(canonical); }
        finally { java.util.Arrays.fill(canonical, (byte) 0); }
    }

    /** Caller must authenticate and authorize the request resource before invoking this method. */
    public CursorClaimsCodec.Claims verify(String token, CursorClaimsCodec.Expected expected) {
        byte[] canonical;
        try { canonical = cipher.open(token); }
        catch (CursorTokenCipher.InvalidCursor invalid) { throw new CursorClaimsCodec.InvalidClaims(); }
        CursorClaimsCodec.Claims claims;
        try { claims = claimsCodec.decode(canonical); }
        finally { java.util.Arrays.fill(canonical, (byte) 0); }
        claimsCodec.requireBinding(claims, expected);
        Instant eligibilityBoundary = trustedBoundary();
        if (eligibilityBoundary.isBefore(claims.issuedAt()) || !eligibilityBoundary.isBefore(claims.expiresAt())) {
            throw new CursorClaimsCodec.InvalidClaims();
        }
        return claims;
    }

    private Instant trustedBoundary() {
        try {
            Instant boundary = clock.eligibilityBoundary();
            if (boundary == null || boundary.getNano() % 1_000 != 0) throw new ClockUnavailable();
            return boundary;
        } catch (RuntimeException unavailable) {
            if (unavailable instanceof ClockUnavailable clockUnavailable) throw clockUnavailable;
            throw new ClockUnavailable();
        }
    }

    /** Must be backed by the approved non-regressing database eligibility boundary, never app time. */
    @FunctionalInterface
    public interface TrustedClock {
        Instant eligibilityBoundary();
    }

    public static final class ClockUnavailable extends IllegalStateException {
        public ClockUnavailable() { super("Trusted cursor time is unavailable."); }
    }
}
