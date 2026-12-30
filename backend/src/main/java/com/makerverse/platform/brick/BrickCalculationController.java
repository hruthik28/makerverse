package com.makerverse.platform.brick;

import com.makerverse.brick.*;
import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import com.makerverse.platform.exports.DisposableExports;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Opt-in authenticated disposable calculation/export boundary with no persistence dependency. */
@RestController
@Profile("makerverse-disposable-e2e | acceptance")
@ConditionalOnProperty(name = "makerverse.brick.calculation.enabled", havingValue = "true")
public final class BrickCalculationController {
    private static final int LOCAL_CANDIDATE_MAX_PLACEMENTS = 2_000;

    public record PlacementInput(String placementId, String partCode, String color,
                                 Integer x, Integer y, Integer z, String rotationCode) { }
    public record InventoryInput(String partCode, String color, Integer availableQuantity) { }
    public record Configuration(String studio, Integer catalogueVersion, String gridUnit,
                                List<PlacementInput> placements, List<InventoryInput> inventory) { }
    public record CalculationRequest(Configuration configuration) { }
    public record CatalogueResponse(String releaseId, int version, List<BrickPart> parts) { }
    public record PlacementBounds(String placementId, BrickBounds bounds) { }
    public record InventoryLine(String partCode, String color, int requiredQuantity,
                                Integer availableQuantity, Integer missingQuantity, BrickInventoryState state) {
        static InventoryLine from(BrickInventoryKey key, BrickInventoryRequirement requirement) {
            Integer available = requirement.availableQuantity();
            Integer missing = available == null ? null : Math.max(0, requirement.requiredQuantity() - available);
            return new InventoryLine(key.partCode(), key.color(), requirement.requiredQuantity(),
                    available, missing, requirement.state());
        }
    }
    public record CalculationResponse(String catalogueRelease, BrickValidationStatus status, boolean connected,
                                      List<PlacementBounds> bounds, List<InventoryLine> inventory,
                                      List<BrickStage> stages, List<BrickFinding> findings,
                                      BrickInstructionSequence instructions) { }

    private final BrickCatalogueRelease catalogue = BrickCatalogueRelease.t10Candidate();
    private final BrickCatalogueRelease workbenchCatalogue = BrickCatalogueRelease.workbenchV2();
    private final BrickDesignAnalyzer analyzer = new BrickDesignAnalyzer();
    private final BrickPartsCsvExporter csvExporter = new BrickPartsCsvExporter();
    private final BrickStagedPdfExporter pdfExporter = new BrickStagedPdfExporter();
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;

    public BrickCalculationController(PersistentRateLimiter limits, ClientAddressResolver addresses) {
        this.limits = limits;
        this.addresses = addresses;
    }

    /** The exact synthetic release used by calculations and exports. */
    @GetMapping("/api/v1/brick/catalogue")
    public ResponseEntity<CatalogueResponse> catalogue(HttpServletRequest request) {
        admit(request, "studio:brick:calculation");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CatalogueResponse(catalogue.releaseId(), catalogue.version(),
                        List.copyOf(catalogue.parts().values())));
    }

    @GetMapping("/api/v1/brick/catalogue/workbench")
    public ResponseEntity<CatalogueResponse> workbenchCatalogue(HttpServletRequest request) {
        admit(request, "studio:brick:calculation");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CatalogueResponse(workbenchCatalogue.releaseId(), workbenchCatalogue.version(),
                        List.copyOf(workbenchCatalogue.parts().values())));
    }

    private BrickCatalogueRelease release(CalculationRequest request) {
        return request != null && request.configuration() != null
                && Integer.valueOf(2).equals(request.configuration().catalogueVersion()) ? workbenchCatalogue : catalogue;
    }

    @PostMapping("/api/v1/brick/calculations")
    public ResponseEntity<CalculationResponse> calculate(@RequestBody CalculationRequest request,
                                                          HttpServletRequest servletRequest) {
        admit(servletRequest, "studio:brick:calculation");
        BrickDesign design = parse(request);
        BrickCatalogueRelease catalogue = release(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(response(design, catalogue, analyzer.assess(design, catalogue)));
    }

    @PostMapping(value = "/api/v1/brick/calculations/csv", produces = "text/csv")
    public ResponseEntity<String> csv(@RequestBody CalculationRequest request, HttpServletRequest servletRequest) {
        admit(servletRequest, "studio:brick:export");
        BrickDesign design = parse(request);
        BrickCatalogueRelease catalogue = release(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=brick-parts.csv")
                .body(DisposableExports.run(() -> {
                    String csv = csvExporter.export(design, catalogue);
                    DisposableExports.bounded(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8), 10 * 1024 * 1024);
                    return csv;
                }));
    }

    @PostMapping(value = "/api/v1/brick/calculations/pdf", produces = "application/pdf")
    public ResponseEntity<byte[]> pdf(@RequestBody CalculationRequest request, HttpServletRequest servletRequest) {
        admit(servletRequest, "studio:brick:export");
        BrickDesign design = parse(request);
        BrickCatalogueRelease catalogue = release(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=brick-stages.pdf")
                .body(DisposableExports.run(() -> DisposableExports.bounded(pdfExporter.export(design, catalogue), 10 * 1024 * 1024)));
    }

    private void admit(HttpServletRequest request, String scope) {
        OwnerPrincipal owner = owner();
        limits.admit(scope, addresses.resolve(request), owner.userId().toString());
    }

    static CalculationResponse response(BrickDesign design, BrickCatalogueRelease catalogue, BrickAssessment assessment) {
        List<PlacementBounds> bounds = assessment.bounds().entrySet().stream()
                .map(entry -> new PlacementBounds(entry.getKey(), entry.getValue())).toList();
        List<InventoryLine> inventory = assessment.inventory().entrySet().stream()
                .map(entry -> InventoryLine.from(entry.getKey(), entry.getValue()))
                .toList();
        BrickInstructionSequence instructions = assessment.status() == BrickValidationStatus.READY
                ? new BrickInstructionGenerator().generate(design, catalogue)
                : new BrickInstructionSequence(catalogue.releaseId(), List.of());
        return new CalculationResponse(catalogue.releaseId(), assessment.status(), assessment.connected(), bounds,
                inventory, assessment.stages(), assessment.findings(), instructions);
    }

    private static OwnerPrincipal owner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal owner)) {
            throw new IllegalStateException("authenticated owner required");
        }
        return owner;
    }

    static BrickDesign parse(CalculationRequest request) {
        if (request == null || request.configuration() == null) throw invalid("CONFIGURATION_REQUIRED", "/configuration");
        Configuration c = request.configuration();
        if (!"BRICK".equals(c.studio())) throw invalid("STUDIO_INVALID", "/configuration/studio");
        if (c.catalogueVersion() == null || (c.catalogueVersion() != 1 && c.catalogueVersion() != 2))
            throw invalid("CATALOGUE_VERSION_UNAVAILABLE", "/configuration/catalogueVersion");
        if (c.gridUnit() != null) throw invalid("GRID_UNIT_UNSUPPORTED", "/configuration/gridUnit");
        if (c.placements() == null) throw invalid("PLACEMENTS_REQUIRED", "/configuration/placements");
        if (c.placements().size() > LOCAL_CANDIDATE_MAX_PLACEMENTS)
            throw invalid("PLACEMENT_LIMIT_EXCEEDED", "/configuration/placements");
        if (c.inventory() == null) throw invalid("INVENTORY_REQUIRED", "/configuration/inventory");

        List<BrickPlacement> placements = new ArrayList<>(c.placements().size());
        for (int i = 0; i < c.placements().size(); i++) {
            PlacementInput p = c.placements().get(i);
            String base = "/configuration/placements/" + i;
            if (p == null) throw invalid("PLACEMENT_REQUIRED", base);
            if (p.placementId() == null || !p.placementId().matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
                throw invalid("PLACEMENT_ID_INVALID", base + "/placementId");
            if (p.x() == null) throw invalid("COORDINATE_REQUIRED", base + "/x");
            if (p.y() == null) throw invalid("COORDINATE_REQUIRED", base + "/y");
            if (p.z() == null) throw invalid("COORDINATE_REQUIRED", base + "/z");
            int rotation = rotation(p.rotationCode(), base + "/rotationCode");
            try {
                placements.add(new BrickPlacement(p.placementId(), p.partCode(), p.color(),
                        p.x(), p.y(), p.z(), rotation));
            } catch (IllegalArgumentException malformed) {
                throw invalid("PLACEMENT_INVALID", base);
            }
        }

        java.util.Map<BrickInventoryKey, BrickInventoryValue> inventory = new java.util.TreeMap<>();
        for (int i = 0; i < c.inventory().size(); i++) {
            InventoryInput item = c.inventory().get(i);
            String base = "/configuration/inventory/" + i;
            if (item == null || item.partCode() == null || item.color() == null || item.availableQuantity() == null
                    || item.availableQuantity() < 0) throw invalid("INVENTORY_ITEM_INVALID", base);
            BrickInventoryKey key = new BrickInventoryKey(item.partCode(), item.color());
            if (inventory.putIfAbsent(key, BrickInventoryValue.known(item.availableQuantity())) != null)
                throw invalid("DUPLICATE_INVENTORY_ITEM", base);
        }
        return new BrickDesign("transient", placements, inventory);
    }

    private static int rotation(String value, String pointer) {
        if (value == null) throw invalid("ROTATION_REQUIRED", pointer);
        return switch (value) {
            case "0" -> 0;
            case "90" -> 90;
            case "180" -> 180;
            case "270" -> 270;
            default -> throw invalid("ROTATION_INVALID", pointer);
        };
    }

    private static BrickInputException invalid(String code, String pointer) {
        return new BrickInputException(code, pointer);
    }
}
