package com.makerverse.platform.brick;

import com.makerverse.brick.BrickAssessment;
import com.makerverse.brick.BrickCatalogueRelease;
import com.makerverse.brick.BrickDesign;
import com.makerverse.brick.BrickDesignAnalyzer;
import com.makerverse.brick.BrickInventoryRequirement;
import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.platform.shared.ProjectCollaborationStore;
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

/** Authenticated, Brick-only saved configuration boundary, enabled solely in disposable E2E. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = "makerverse.brick.persistence.enabled", havingValue = "true")
@RequestMapping("/api/v1/brick/saved-configurations")
public final class BrickSavedConfigurationController {
    public record CreateRequest(BrickCalculationController.Configuration configuration) { }
    public record SaveRevisionRequest(Long expectedVersion, BrickCalculationController.Configuration configuration) { }
    public record ConfigurationView(String studio, int catalogueVersion, String catalogueRelease,
                                    String gridUnit, List<BrickCalculationController.PlacementInput> placements,
                                    List<BrickCalculationController.InventoryInput> inventory) { }
    public record SavedConfigurationResponse(UUID projectId, String name, long currentVersion, long revisionVersion,
                                             UUID revisionId, java.time.Instant createdAt, boolean current,
                                             String catalogueDigest, ConfigurationView configuration,
                                             BrickCalculationController.CalculationResponse calculation) { }

    private final BrickProjectPersistence persistence;
    private final BrickCatalogueResolver catalogues;
    private final BrickDesignAnalyzer analyzer = new BrickDesignAnalyzer();
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;
    private final ProjectCollaborationStore collaboration;

    public BrickSavedConfigurationController(BrickProjectPersistence persistence, BrickCatalogueResolver catalogues,
                                             PersistentRateLimiter limits, ClientAddressResolver addresses,
                                             ProjectCollaborationStore collaboration) {
        this.persistence = persistence; this.catalogues = catalogues;
        this.limits = limits; this.addresses = addresses;
        this.collaboration = collaboration;
    }

    @PostMapping
    public ResponseEntity<SavedConfigurationResponse> create(@RequestBody CreateRequest request,
                                                              HttpServletRequest servletRequest) {
        admit(servletRequest, "studio:brick:save");
        BrickCalculationController.Configuration config = requiredConfiguration(request == null ? null : request.configuration());
        BrickDesign design = parse(config);
        var saved = persistence.create(owner().userId(), design, config.catalogueVersion());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(response(saved));
    }

    @PostMapping("/{projectId}/revisions")
    public ResponseEntity<SavedConfigurationResponse> saveRevision(@PathVariable UUID projectId,
            @RequestBody SaveRevisionRequest request, HttpServletRequest servletRequest) {
        admit(servletRequest, "studio:brick:save");
        if (request == null || request.expectedVersion() == null || request.expectedVersion() < 1)
            throw new com.makerverse.brick.BrickInputException("EXPECTED_VERSION_REQUIRED", "/expectedVersion");
        BrickCalculationController.Configuration config = requiredConfiguration(request.configuration());
        var saved = persistence.save(owner().userId(), projectId, request.expectedVersion(), parse(config), config.catalogueVersion());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response(saved));
    }

    @GetMapping("/{projectId}/revisions/{version}")
    public ResponseEntity<SavedConfigurationResponse> reopen(@PathVariable UUID projectId,
            @PathVariable long version, HttpServletRequest servletRequest) {
        admit(servletRequest, "studio:brick:read");
        return collaboration.withStudioRead(owner().userId(), projectId, projectOwner ->
                ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(response(persistence.reopen(projectOwner, projectId, version))));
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
