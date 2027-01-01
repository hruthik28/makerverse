package com.makerverse.platform.book;

import com.makerverse.book.BookDesignDeriver;
import com.makerverse.book.BookSheetFitAssessor;
import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.projects.BookMutationCoordinator;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

@RestController
@Profile("makerverse-disposable-e2e | (production & acceptance & makerverse-authorized-studio-writes)")
@ConditionalOnProperty(name = "makerverse.book.persistence.enabled", havingValue = "true")
@RequestMapping("/api/v1/book/saved-configurations")
public final class BookSavedConfigurationController {
    public record CreateRequest(UUID operationId, BookCalculationController.CalculationRequest configuration) { }
    public record SaveRequest(UUID requestId, Long expectedVersion, BookCalculationController.CalculationRequest configuration) { }
    public record SavedResponse(UUID projectId, String name, long currentVersion, long revisionVersion,
                                UUID revisionId, Instant createdAt, boolean current,
                                BookCalculationController.CalculationRequest configuration,
                                BookCalculationController.CalculationResponse calculation) { }

    private final BookProjectPersistence persistence;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;
    private final BookMutationCoordinator mutations;
    private final BookDesignDeriver deriver = new BookDesignDeriver();
    private final BookSheetFitAssessor fit = new BookSheetFitAssessor();

    public BookSavedConfigurationController(BookProjectPersistence persistence, PersistentRateLimiter limits,
                                            ClientAddressResolver addresses, BookMutationCoordinator mutations) {
        this.persistence = persistence;
        this.limits = limits;
        this.addresses = addresses;
        this.mutations = mutations;
    }

    @PostMapping
    public ResponseEntity<SavedResponse> create(@RequestBody CreateRequest input,
            @RequestHeader(value = "Mutation-Not-After", required = false) String deadline, HttpServletRequest request) {
        UUID owner = admit(request, "studio:book:save");
        if (input == null) throw new BookMutationCoordinator.InvalidIdentity();
        var config = input.configuration();
        var result = mutations.execute(owner, null, input.operationId(), deadline, persistence.requestIdentity(config, null),
                (connection, boundary) -> persistence.writeCreate(connection, owner, config));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(response(persistence.reopen(owner, result.projectId(), result.version())));
    }

    @PostMapping("/{projectId}/revisions")
    public ResponseEntity<SavedResponse> save(@PathVariable UUID projectId, @RequestBody SaveRequest input,
            @RequestHeader(value = "Mutation-Not-After", required = false) String deadline,
                                              HttpServletRequest request) {
        UUID owner = admit(request, "studio:book:save");
        if (input == null || input.expectedVersion() == null || input.expectedVersion() < 1)
            throw new com.makerverse.book.BookValidationException("EXPECTED_VERSION_REQUIRED", "/expectedVersion");
        persistence.requireOwned(owner, projectId);
        var config = input.configuration();
        var result = mutations.execute(owner, projectId, input.requestId(), deadline,
                persistence.requestIdentity(config, input.expectedVersion()),
                (connection, boundary) -> persistence.writeSave(connection, owner, projectId, input.expectedVersion(), config));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(response(persistence.reopen(owner, result.projectId(), result.version())));
    }

    @GetMapping("/{projectId}/revisions")
    public ResponseEntity<BookProjectPersistence.RevisionHistory> history(@PathVariable UUID projectId,
                                                                          HttpServletRequest request) {
        UUID owner = admit(request, "studio:book:read");
        if (!request.getParameterMap().isEmpty())
            throw new com.makerverse.book.BookValidationException("UNEXPECTED_QUERY", "/");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(persistence.history(owner, projectId));
    }

    @GetMapping("/{projectId}/revisions/{version}")
    public ResponseEntity<SavedResponse> reopen(@PathVariable UUID projectId, @PathVariable long version,
                                                HttpServletRequest request) {
        UUID owner = admit(request, "studio:book:read");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response(persistence.reopen(owner, projectId, version)));
    }

    private SavedResponse response(BookProjectPersistence.Saved saved) {
        var config = saved.configuration();
        var design = BookCalculationController.design(config);
        var assessment = fit.assess(design.imposition(), BookCalculationController.margins(config.margins()));
        return new SavedResponse(saved.projectId(), saved.name(), saved.currentVersion(), saved.revisionVersion(),
                saved.revisionId(), saved.createdAt(), saved.currentVersion() == saved.revisionVersion(), config,
                new BookCalculationController.CalculationResponse(design, assessment));
    }

    UUID admit(HttpServletRequest request, String scope) {
        UUID owner = owner();
        limits.admit(scope, addresses.resolve(request), owner.toString());
        return owner;
    }

    static UUID owner() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal owner))
            throw new IllegalStateException("authenticated owner required");
        return owner.userId();
    }

    @ExceptionHandler(BookProjectPersistence.NotFound.class)
    public ProblemDetail notFound() {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Book project or revision not found.");
        p.setProperty("code", "BOOK_NOT_FOUND");
        return p;
    }

    @ExceptionHandler(BookProjectPersistence.Conflict.class)
    public ProblemDetail conflict(BookProjectPersistence.Conflict conflict) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "The saved revision has changed.");
        p.setProperty("code", "BOOK_REVISION_CONFLICT");
        p.setProperty("currentVersion", conflict.currentVersion);
        return p;
    }
}
