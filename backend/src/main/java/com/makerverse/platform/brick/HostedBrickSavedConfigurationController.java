package com.makerverse.platform.brick;

import com.makerverse.brick.BrickAssessment;
import com.makerverse.brick.BrickCatalogueRelease;
import com.makerverse.brick.BrickDesign;
import com.makerverse.brick.BrickDesignAnalyzer;
import com.makerverse.brick.BrickInventoryRequirement;
import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Authenticated, Brick-only saved configuration boundary, requires the separately authorized acceptance profile. */
@RestController
@Profile("production & acceptance & makerverse-authorized-studio-writes")
@ConditionalOnProperty(name = "makerverse.brick.persistence.enabled", havingValue = "true")
@RequestMapping("/api/v1/brick/saved-configurations")
public final class HostedBrickSavedConfigurationController {
    public record CreateRequest(UUID operationId, BrickCalculationController.Configuration configuration) { }
    public record SaveRevisionRequest(UUID requestId, Long expectedVersion, BrickCalculationController.Configuration configuration) { }
    public record ConfigurationView(String studio, int catalogueVersion, String catalogueRelease,
                                    String gridUnit, List<BrickCalculationController.PlacementInput> placements,
                                    List<BrickCalculationController.InventoryInput> inventory) { }
    public record SavedConfigurationResponse(UUID projectId, String name, long currentVersion, long revisionVersion,
                                             UUID revisionId, java.time.Instant createdAt, boolean current,
                                             String catalogueDigest, ConfigurationView configuration,
                                             BrickCalculationController.CalculationResponse calculation) { }

    private final BrickProjectPersistence persistence;
    private final FencedBrickMutations mutations;
    private final BrickCatalogueResolver catalogues;
    private final BrickDesignAnalyzer analyzer = new BrickDesignAnalyzer();
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;

    public HostedBrickSavedConfigurationController(BrickProjectPersistence persistence, BrickCatalogueResolver catalogues,
                                             PersistentRateLimiter limits, ClientAddressResolver addresses,
                                             com.makerverse.platform.projects.BookMutationCoordinator coordinator, tools.jackson.databind.ObjectMapper mapper) {
        this.persistence = persistence; this.catalogues = catalogues;
        this.limits = limits; this.addresses = addresses;
        this.mutations = new FencedBrickMutations(coordinator, persistence, mapper);
    }

    @PostMapping
    public ResponseEntity<SavedConfigurationResponse> create(@RequestBody CreateRequest request,
                                                              @org.springframework.web.bind.annotation.RequestHeader(value="Mutation-Not-After", required=false) String deadline,
                                                              HttpServletRequest servletRequest) {
        admit(servletRequest, "studio:brick:save");
        BrickCalculationController.Configuration config = requiredConfiguration(request == null ? null : request.configuration());
        BrickDesign design = parse(config);
        UUID owner = owner().userId();
        var result = mutations.execute(owner, null, request.operationId(), deadline, null, design, config.catalogueVersion());
        var saved = persistence.reopen(owner, result.projectId(), result.version());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(response(saved));
    }

    @PostMapping("/{projectId}/revisions")
    public ResponseEntity<SavedConfigurationResponse> saveRevision(@PathVariable UUID projectId,
            @RequestBody SaveRevisionRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(value="Mutation-Not-After", required=false) String deadline, HttpServletRequest servletRequest) {
        admit(servletRequest, "studio:brick:save");
        if (request == null || request.expectedVersion() == null || request.expectedVersion() < 1)
            throw new com.makerverse.brick.BrickInputException("EXPECTED_VERSION_REQUIRED", "/expectedVersion");
        BrickCalculationController.Configuration config = requiredConfiguration(request.configuration());
        UUID owner = owner().userId();
        var result = mutations.execute(owner, projectId, request.requestId(), deadline, request.expectedVersion(), parse(config), config.catalogueVersion());
        var saved = persistence.reopen(owner, result.projectId(), result.version());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response(saved));
    }

    @GetMapping("/{projectId}/revisions/{version}")
    public ResponseEntity<SavedConfigurationResponse> reopen(@PathVariable UUID projectId,
            @PathVariable long version, HttpServletRequest servletRequest) {
        admit(servletRequest, "studio:brick:read");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(response(persistence.reopen(owner().userId(), projectId, version)));
    }

    private SavedConfigurationResponse response(BrickProjectPersistence.SavedBrickRevision saved) {
        BrickCatalogueRelease release = catalogues.resolve(saved.catalogueReleaseId(), saved.catalogueVersion());
        BrickAssessment assessment = analyzer.assess(saved.design(), release);
        var placements = saved.design().placements().stream().map(p -> new BrickCalculationController.PlacementInput(
                p.placementId(), p.partCode(), p.color(), p.x(), p.y(), p.z(), Integer.toString(p.rotationDegrees()))).toList();
        var inventory = saved.design().inventory().entrySet().stream().map(entry -> new BrickCalculationController.InventoryInput(
                entry.getKey().partCode(), entry.getKey().color(), entry.getValue().availableQuantity())).toList();
        var config = new ConfigurationView("BRICK", saved.catalogueVersion(), saved.catalogueReleaseId(), null, placements, inventory);
        var calculation = BrickCalculationController.response(saved.design(), release, assessment);
        return new SavedConfigurationResponse(saved.projectId(), saved.projectName(), saved.currentVersion(),
                saved.version(), saved.revisionId(), saved.createdAt(), saved.version() == saved.currentVersion(),
                saved.catalogueDigest(), config, calculation);
    }

    private static BrickCalculationController.Configuration requiredConfiguration(BrickCalculationController.Configuration c) {
        if (c == null) throw new com.makerverse.brick.BrickInputException("CONFIGURATION_REQUIRED", "/configuration");
        return c;
    }

    private static BrickDesign parse(BrickCalculationController.Configuration configuration) {
        return BrickCalculationController.parse(new BrickCalculationController.CalculationRequest(configuration));
    }

    private void admit(HttpServletRequest request, String scope) {
        limits.admit(scope, addresses.resolve(request), owner().userId().toString());
    }

    private static OwnerPrincipal owner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal owner))
            throw new IllegalStateException("authenticated owner required");
        return owner;
    }
}
