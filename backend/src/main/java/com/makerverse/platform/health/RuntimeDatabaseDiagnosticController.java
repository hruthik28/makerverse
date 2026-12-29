package com.makerverse.platform.health;

import com.makerverse.identity.OwnerPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@RestController
public class RuntimeDatabaseDiagnosticController {
    private final RuntimeDatabaseIdentity identity;
    private final byte[] tokenHash;

    public RuntimeDatabaseDiagnosticController(RuntimeDatabaseIdentity identity,
            @Value("${MAKERVERSE_DIAGNOSTIC_TOKEN:}") String token) {
        this.identity = identity;
        this.tokenHash = token.length() >= 32 && token.length() <= 256 ? hash(token) : null;
    }

    // The application security chain also requires an authenticated session.
    @GetMapping("/api/v1/ops/database-identity")
    public ResponseEntity<RuntimeDatabaseIdentity.Identity> inspect(
            @RequestHeader(value = "X-Makerverse-Diagnostic-Token", required = false) String token) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof OwnerPrincipal owner && owner.guest()) {
            return ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
        }
        if (tokenHash == null || token == null || token.length() > 256
                || !MessageDigest.isEqual(tokenHash, hash(token))) {
            return ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(identity.inspect());
    }

    private static byte[] hash(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
    }
}
