package com.makerverse.platform.brick;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.shared.ProjectCollaborationStore;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Local/disposable Brick-only immutable revision-history metadata read. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = {"makerverse.brick.persistence.enabled", "makerverse.brick.history.enabled"},
        havingValue = "true")
@RequestMapping("/api/v1/brick/saved-configurations")
public final class BrickRevisionHistoryController {
    public record RevisionSummary(UUID revisionId, long version, java.time.Instant createdAt,
                                  String catalogueReleaseId, int catalogueVersion,
                                  String catalogueDigest, boolean current) { }
    public record RevisionHistoryResponse(UUID projectId, long currentVersion, List<RevisionSummary> revisions) { }

    private final BrickProjectPersistence persistence;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;
    private final ProjectCollaborationStore collaboration;

    public BrickRevisionHistoryController(BrickProjectPersistence persistence, PersistentRateLimiter limits,
                                          ClientAddressResolver addresses, ProjectCollaborationStore collaboration) {
        this.persistence = persistence;
        this.limits = limits;
        this.addresses = addresses;
        this.collaboration = collaboration;
    }

    @GetMapping("/{projectId}/revisions")
    public ResponseEntity<RevisionHistoryResponse> history(@PathVariable UUID projectId,
                                                            HttpServletRequest request) {
        OwnerPrincipal owner = owner();
        limits.admit("studio:brick:read", addresses.resolve(request), owner.userId().toString());
        if (request.getParameterMap().size() != 0) throw new BrickRevisionHistoryRequestInvalidException();
        var history = collaboration.withStudioRead(owner.userId(), projectId, projectOwner -> persistence.history(projectOwner, projectId));
        List<RevisionSummary> revisions = history.revisions().stream().map(revision -> new RevisionSummary(
                revision.revisionId(), revision.version(), revision.createdAt(), revision.catalogueReleaseId(),
                revision.catalogueVersion(), revision.catalogueDigest(), revision.current())).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new RevisionHistoryResponse(history.projectId(), history.currentVersion(), revisions));
    }

    private static OwnerPrincipal owner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal principal))
            throw new IllegalStateException("authenticated owner required");
        return principal;
    }

    public static final class BrickRevisionHistoryRequestInvalidException extends RuntimeException { }
}
