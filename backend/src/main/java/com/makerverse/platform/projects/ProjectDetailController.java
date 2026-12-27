package com.makerverse.platform.projects;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Disposable-only owner-scoped project metadata read; exposes no revision or studio content. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = "makerverse.projects.detail-enabled", havingValue = "true")
public final class ProjectDetailController {
    private final ProjectListingPersistence persistence;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;

    public ProjectDetailController(ProjectListingPersistence persistence, PersistentRateLimiter limits,
                                   ClientAddressResolver addresses) {
        this.persistence = persistence;
        this.limits = limits;
        this.addresses = addresses;
    }

    @GetMapping("/api/v1/projects/{projectId}")
    public ResponseEntity<ProjectListingPersistence.ProjectDetail> get(@PathVariable UUID projectId,
                                                                        HttpServletRequest request) {
        OwnerPrincipal owner = owner();
        limits.admit("projects:detail", addresses.resolve(request), owner.userId().toString());
        if (request.getParameterMap().size() != 0) throw new DetailRequestInvalidException();
        ProjectListingPersistence.ProjectDetail detail = persistence.findOwned(owner.userId(), projectId)
                .orElseThrow(ProjectNotFoundException::new);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(detail);
    }

    private static OwnerPrincipal owner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal principal))
            throw new IllegalStateException("authenticated owner required");
        return principal;
    }

    public static final class ProjectNotFoundException extends RuntimeException { }
    public static final class DetailRequestInvalidException extends RuntimeException { }
}
