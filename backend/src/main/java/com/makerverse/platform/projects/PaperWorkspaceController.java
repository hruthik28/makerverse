package com.makerverse.platform.projects;

import com.makerverse.paper.PaperDesignDerivation;
import com.makerverse.paper.PaperSheetLayout;
import com.makerverse.paper.PaperPdfExport;
import com.makerverse.paper.PaperSvgZipExport;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.exports.DisposableExports;
import com.makerverse.platform.security.ClientAddressResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import com.makerverse.paper.PaperSolidGenerator;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.security.core.context.SecurityContextHolder;
import com.makerverse.identity.OwnerPrincipal;
import java.util.UUID;
import java.util.HexFormat;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.Set;

/** Local disposable editor projection. Production activation remains separately gated. */
@RestController
@Profile("makerverse-disposable-e2e")
@ConditionalOnProperty(name = "makerverse.paper.integration.enabled", havingValue = "true")
public final class PaperWorkspaceController {
    private final PaperProjectPersistence persistence;
    private final PaperProjectIntegrationConfiguration.PaperMutationAuthority authority;

    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;
    private final java.util.concurrent.Semaphore calculations = new java.util.concurrent.Semaphore(2);
    private final java.util.concurrent.Semaphore exports = new java.util.concurrent.Semaphore(2);

    public PaperWorkspaceController(PaperProjectPersistence persistence, PersistentRateLimiter limits, ClientAddressResolver addresses,
                                    PaperProjectIntegrationConfiguration.PaperMutationAuthority authority) {
        this.persistence = persistence; this.authority = authority;
        this.limits = limits;
        this.addresses = addresses;
    }

    private UUID admit(HttpServletRequest request, String scope) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal owner))
            throw new IllegalStateException("authenticated owner required");
        limits.admit(scope, addresses.resolve(request), owner.userId().toString());
        return owner.userId();
    }

    private static PaperSheetLayout.Sheet sheet() {
        var margin = BigDecimal.valueOf(5);
        return new PaperSheetLayout.Sheet(BigDecimal.valueOf(210), BigDecimal.valueOf(297),
                margin, margin, margin, margin, java.util.List.of(PaperSheetLayout.Orientation.PORTRAIT));
    }

    public record AssessmentView(PaperSheetLayout.Assessment layout, PaperDesignDerivation.MaterialEstimate estimate) { }

    @PostMapping("/api/v1/paper/workspace/assess")
    public ResponseEntity<?> assess(HttpServletRequest request) {
        if (!calculations.tryAcquire()) return ResponseEntity.status(429).build();
        try {
            if (!request.getParameterMap().isEmpty()) throw PaperProjectController.invalid("", "QUERY_NOT_ALLOWED");
            JsonNode input = PaperProjectController.readBoundedBody(request);
            if (input == null) return ResponseEntity.status(413).build();
            var model = parse(input);
            var layout = PaperDesignDerivation.assess(model, sheet()).layout();
            var estimate = layout.status() == PaperSheetLayout.Status.FITS
                    ? PaperDesignDerivation.estimate(model, sheet(), 1, null) : null;
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new AssessmentView(layout, estimate));
        } catch (IllegalArgumentException invalid) {
            throw PaperProjectController.invalid("/configuration/dimensions", "INVALID_CONFIGURATION");
        } finally { calculations.release(); }
    }

    @PostMapping("/api/v1/paper/workspace/projects/{projectId}/export/{format}")
    public ResponseEntity<?> export(@PathVariable UUID projectId, @PathVariable String format, HttpServletRequest request) {
        UUID owner = admit(request, "paper:export");
        if (!request.getParameterMap().isEmpty() || !Set.of("pdf", "svg").contains(format))
            throw PaperProjectController.invalid("", "INVALID_EXPORT");
        JsonNode body = PaperProjectController.readBoundedBody(request);
        if (body == null) return ResponseEntity.status(413).build();
        if (body.size() != 1 || !body.path("version").isIntegralNumber() || !body.path("version").canConvertToLong()
                || body.path("version").longValue() < 1)
            throw PaperProjectController.invalid("/version", "INVALID_VERSION");
        var saved = persistence.get(owner, projectId);
        if (saved.isEmpty()) return ResponseEntity.notFound().build();
        var project = saved.get();
        if (body.path("version").longValue() != project.currentVersion()) return ResponseEntity.status(409).build();
        return DisposableExports.run(() -> {
        try {
            var model = parse(project.configuration());
            var assessment = PaperDesignDerivation.assess(model, sheet());
            if (assessment.layout().status() != PaperSheetLayout.Status.FITS) return ResponseEntity.unprocessableEntity().build();
            int version = Math.toIntExact(project.currentVersion());
            String filename;
            byte[] bytes;
            if (format.equals("pdf")) {
                var result = PaperPdfExport.generate(projectId, version, assessment, sheet());
                filename = result.filename(); bytes = result.bytes();
            } else {
                var result = PaperSvgZipExport.generate(projectId, version, assessment, sheet());
                filename = result.filename(); bytes = result.bytes();
            }
            if (bytes.length > 8 * 1024 * 1024) return ResponseEntity.status(503).build();
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .contentType(format.equals("pdf") ? MediaType.APPLICATION_PDF : MediaType.parseMediaType("application/zip"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .header("X-Content-Type-Options", "nosniff").body(bytes);
        } catch (IllegalArgumentException invalid) {
            return ResponseEntity.unprocessableEntity().build();
        }
        });
    }

    @GetMapping("/api/v1/paper/workspace/projects/{projectId}")
    public ResponseEntity<?> open(@PathVariable UUID projectId) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal owner))
            throw new IllegalStateException("authenticated owner required");
        var v2 = persistence.getCanvasCurrentRevision(owner.userId(), projectId);
        if (v2.isPresent()) {
            var p = v2.get();
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(new OpenProject(p.projectId(), p.project().name(), p.version(), p.configuration()));
        }
        return persistence.get(owner.userId(), projectId)
                .<ResponseEntity<?>>map(p -> ResponseEntity.ok().cacheControl(CacheControl.noStore())
                        .body(new OpenProject(p.projectId(), p.name(), p.currentVersion(), p.configuration())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    public record OpenProject(UUID projectId, String name, long version, JsonNode configuration) { }

    public record CanvasSaveResponse(UUID projectId, UUID revisionId, long version, JsonNode configuration,
                                     String fingerprint, boolean replayed) { }

    @PostMapping("/api/v1/paper/workspace/projects/{projectId}/canvas-v2/revisions")
    public ResponseEntity<?> saveCanvasV2(@PathVariable UUID projectId,
                                          @RequestHeader(value = "Mutation-Not-After", required = false) String deadline,
                                          HttpServletRequest request) {
        UUID owner = admit(request, "paper:canvas-save");
        if (!request.getParameterMap().isEmpty()) throw PaperProjectController.invalid("", "QUERY_NOT_ALLOWED");
        JsonNode body = PaperProjectController.readBoundedBody(request);
        if (body == null || body.path("configuration").toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                > PaperRequestBounds.MAX_CONFIGURATION_BYTES) {
            return ResponseEntity.status(413).cacheControl(CacheControl.noStore()).build();
        }
        var saved = persistence.saveCanvasV2(owner, projectId, body, deadline,
                authorityLineage(), authorityEpoch());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CanvasSaveResponse(saved.projectId(), saved.revisionId(), saved.version(),
                        saved.configuration(), saved.fingerprint(), saved.replayed()));
    }

    @GetMapping("/api/v1/paper/workspace/projects/{projectId}/canvas-v2/revisions")
    public ResponseEntity<?> canvasHistory(@PathVariable UUID projectId, HttpServletRequest request) {
        UUID owner = admit(request, "paper:canvas-history");
        if (!request.getParameterMap().isEmpty()) throw PaperProjectController.invalid("", "QUERY_NOT_ALLOWED");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(persistence.listCanvasRevisions(owner, projectId));
    }

    @GetMapping("/api/v1/paper/workspace/projects/{projectId}/canvas-v2/revisions/{version}")
    public ResponseEntity<?> canvasRevision(@PathVariable UUID projectId, @PathVariable long version,
                                            HttpServletRequest request) {
        UUID owner = admit(request, "paper:canvas-history");
        if (!request.getParameterMap().isEmpty()) throw PaperProjectController.invalid("", "QUERY_NOT_ALLOWED");
        return persistence.getCanvasRevision(owner, projectId, version)
                .<ResponseEntity<?>>map(value -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/api/v1/paper/workspace/projects/{projectId}/canvas-v2/revisions/{version}/export/{format}")
    public ResponseEntity<?> exportCanvasRevision(@PathVariable UUID projectId, @PathVariable long version,
                                                  @PathVariable String format, HttpServletRequest request) {
        UUID owner = admit(request, "paper:canvas-export");
        if (!request.getParameterMap().isEmpty() || !Set.of("pdf", "svg").contains(format))
            throw PaperProjectController.invalid("", "INVALID_EXPORT");
        JsonNode body = PaperProjectController.readBoundedBody(request);
        if (body == null) return ResponseEntity.status(413).build();
        if (body.size() != 0) throw PaperProjectController.invalid("", "INVALID_EXPORT");
        var revision = persistence.getCanvasRevision(owner, projectId, version);
        if (revision.isEmpty()) return ResponseEntity.notFound().build();
        byte[] fingerprint = fingerprintBytes(revision.get().fingerprint());
        var artifact = DisposableExports.run(() -> PaperCanvasV2RevisionExport.export(
                revision.get().canonicalSnapshot().getBytes(java.nio.charset.StandardCharsets.UTF_8), fingerprint,
                "pdf".equals(format) ? PaperCanvasV2RevisionExport.Format.PDF : PaperCanvasV2RevisionExport.Format.SVG,
                projectId, version));
        String extension = "pdf".equals(format) ? "pdf" : "zip";
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(artifact.format().mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"makerverse-paper-" + projectId + "-r" + version + "." + extension + "\"")
                    .header("X-Content-Type-Options", "nosniff").body(DisposableExports.bounded(artifact.bytes(), 50 * 1024 * 1024));
    }

    private byte[] fingerprintBytes(String value) {
        if (value == null || !value.startsWith("sha256:") || value.length() != 71)
            throw new PaperProjectPersistence.PersistenceIntegrityException();
        try { return HexFormat.of().parseHex(value.substring(7)); }
        catch (IllegalArgumentException invalid) { throw new PaperProjectPersistence.PersistenceIntegrityException(invalid); }
    }

    private UUID authorityLineage() { return authority.lineageId(); }
    private UUID authorityEpoch() { return authority.authorityEpoch(); }

    @GetMapping("/api/v1/paper/workspace")
    public ResponseEntity<?> availability() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(java.util.Map.of("available", true));
    }

    @PostMapping("/api/v1/paper/workspace/derive")
    public ResponseEntity<?> derive(HttpServletRequest request) {
        if (!calculations.tryAcquire()) return ResponseEntity.status(429).build();
        try {
            if (!request.getParameterMap().isEmpty()) throw PaperProjectController.invalid("", "QUERY_NOT_ALLOWED");
            JsonNode input = PaperProjectController.readBoundedBody(request);
            if (input == null) return ResponseEntity.status(413).build();
            var model = parse(input);
            var result = PaperDesignDerivation.derive(model);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
        } catch (IllegalArgumentException invalid) {
            throw PaperProjectController.invalid("/configuration/dimensions", "INVALID_CONFIGURATION");
        } finally { calculations.release(); }
    }

    static PaperSolidGenerator.Model parse(JsonNode input) {
        if (input == null || !input.isObject() || input.size() != 3
                || !"PAPER".equals(input.path("studio").asText())) throw new IllegalArgumentException();
        JsonNode dimensions = input.path("dimensions");
        if (!dimensions.isObject() || dimensions.size() != 2 || !"mm".equals(dimensions.path("unit").asText()))
            throw new IllegalArgumentException();
        JsonNode p = dimensions.path("parameters");
        if (!p.isObject()) throw new IllegalArgumentException();
        return switch (input.path("modelFamily").asText()) {
            case "CUBE" -> { requireFields(p, Set.of("edge")); yield new PaperSolidGenerator.Cube(number(p, "edge")); }
            case "CUBOID" -> { requireFields(p, Set.of("width", "depth", "height"));
                yield new PaperSolidGenerator.Cuboid(number(p, "width"), number(p, "depth"), number(p, "height")); }
            case "TRIANGULAR_PRISM" -> { requireFields(p, Set.of("a", "b", "c", "length"));
                yield new PaperSolidGenerator.TriangularPrism(number(p, "a"), number(p, "b"), number(p, "c"), number(p, "length")); }
            case "SQUARE_PYRAMID" -> { requireFields(p, Set.of("baseEdge", "height"));
                yield new PaperSolidGenerator.SquarePyramid(number(p, "baseEdge"), number(p, "height")); }
            default -> throw new IllegalArgumentException();
        };
    }

    private static void requireFields(JsonNode node, Set<String> fields) {
        if (node.size() != fields.size() || fields.stream().anyMatch(field -> !node.has(field)))
            throw new IllegalArgumentException();
    }

    private static BigDecimal number(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isTextual() || !value.asText().matches("[0-9]{1,5}(\\.[0-9])?")) throw new IllegalArgumentException();
        return new BigDecimal(value.asText());
    }
}

