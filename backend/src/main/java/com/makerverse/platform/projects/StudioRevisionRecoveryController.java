package com.makerverse.platform.projects;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import com.makerverse.platform.assistance.StudioTemplateCatalogue.Studio;
import com.makerverse.platform.assistance.TemplateApplicationAudit;
import com.makerverse.platform.book.BookProjectPersistence;
import com.makerverse.platform.brick.BrickProjectPersistence;
import com.makerverse.platform.projects.PaperProjectIntegrationConfiguration.PaperMutationAuthority;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

/** Restores a retained configuration by appending a revision through the normal write protocol. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = {"makerverse.paper.integration.enabled", "makerverse.book.persistence.enabled",
        "makerverse.brick.persistence.enabled"}, havingValue = "true")
public final class StudioRevisionRecoveryController {
    public record Restore(UUID operationId, Long expectedVersion, Long sourceVersion, Boolean confirmed) { }
    private final BookProjectPersistence books;
    private final BrickProjectPersistence bricks;
    private final PaperProjectPersistence paper;
    private final PaperMutationAuthority authority;
    private final BookMutationCoordinator mutations;
    private final ObjectMapper mapper;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;

    public StudioRevisionRecoveryController(BookProjectPersistence books, BrickProjectPersistence bricks,
            PaperProjectPersistence paper, PaperMutationAuthority authority, BookMutationCoordinator mutations, ObjectMapper mapper,
            PersistentRateLimiter limits, ClientAddressResolver addresses) {
        this.books = books; this.bricks = bricks; this.paper = paper; this.authority = authority;
        this.mutations = mutations; this.mapper = mapper; this.limits = limits; this.addresses = addresses;
    }

    @PostMapping("/api/v1/studio-workflow/{studio}/projects/{projectId}/restore")
    public ResponseEntity<?> restore(@PathVariable Studio studio, @PathVariable UUID projectId,
            @RequestBody Restore request, @RequestHeader(value = "Mutation-Not-After", required = false) String deadline,
            HttpServletRequest servletRequest) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal owner))
            throw new IllegalStateException("authenticated owner required");
        limits.admit("studio:restore", addresses.resolve(servletRequest), owner.userId().toString());
        if (request == null || request.operationId() == null || request.expectedVersion() == null
                || request.expectedVersion() < 1 || request.sourceVersion() == null || request.sourceVersion() < 1
                || !Boolean.TRUE.equals(request.confirmed()))
            return ResponseEntity.badRequest().body(Map.of("code", "CONFIRMED_RESTORE_REQUIRED"));
        UUID user = owner.userId();
        long expected = request.expectedVersion(), source = request.sourceVersion();
        BookMutationCoordinator.Result result;
        if (studio == Studio.PAPER) {
            var historical = paper.getRevisionVersion(user, projectId, source)
                    .orElseThrow(PaperProjectPersistence.ProjectNotFoundException::new);
            var envelope = mapper.createObjectNode();
            envelope.put("requestId", request.operationId().toString()); envelope.put("expectedVersion", expected);
            envelope.put("studioSchemaVersion", 1); envelope.put("derivationVersion", PaperProjectPersistence.DERIVATION_VERSION);
            envelope.set("configuration", historical.configuration());
            var saved = paper.restore(user, projectId, envelope, deadline, authority.lineageId(), authority.authorityEpoch(), source);
            result = new BookMutationCoordinator.Result(projectId, saved.revisionId(), saved.version());
        } else {
            byte[] identity = mapper.writeValueAsBytes(Map.of("operation", "RESTORE", "studio", studio.name(),
                    "expectedVersion", expected, "sourceVersion", source));
            if (studio == Studio.BOOK) {
                var historical = books.reopen(user, projectId, source);
                result = mutations.execute(user, projectId, request.operationId(), deadline, identity, (connection, boundary) -> {
                    var saved = books.writeSave(connection, user, projectId, expected, historical.configuration());
                    TemplateApplicationAudit.appendRestore(connection, user, request.operationId(), projectId, source,
                            saved.revisionId(), saved.version(), studio.name(), boundary);
                    return saved;
                });
            } else {
                var historical = bricks.reopen(user, projectId, source);
                result = mutations.execute(user, projectId, request.operationId(), deadline, identity, (connection, boundary) -> {
                    var saved = bricks.writeSave(connection, user, projectId, expected, historical.design(), historical.catalogueVersion());
                    TemplateApplicationAudit.appendRestore(connection, user, request.operationId(), projectId, source,
                            saved.revisionId(), saved.version(), studio.name(), boundary);
                    return saved;
                });
            }
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }
}
