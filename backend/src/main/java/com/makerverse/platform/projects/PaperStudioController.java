package com.makerverse.platform.projects;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.paper.PaperDesignDerivation;
import com.makerverse.paper.PaperPdfExport;
import com.makerverse.paper.PaperSheetLayout;
import com.makerverse.paper.PaperSvgZipExport;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Paper preview and export adapter. Runtime activation remains separately gated. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = "makerverse.paper.integration.enabled", havingValue = "true")
public final class PaperStudioController {
    private final PaperProjectPersistence persistence;
    private final ObjectMapper mapper;

    public PaperStudioController(PaperProjectPersistence persistence, ObjectMapper mapper) {
        this.persistence = persistence;
        this.mapper = mapper;
    }

    @GetMapping("/api/v1/paper/projects/{projectId}/revisions/{version}")
    public ResponseEntity<?> revision(@PathVariable UUID projectId, @PathVariable long version) {
        var saved = owned(projectId, version);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                new Revision(saved.projectId(), saved.revisionId(), saved.version(), saved.project().currentVersion(),
                        saved.configuration(), saved.fingerprint()));
    }

    @PostMapping("/api/v1/paper/preview")
    public ResponseEntity<?> preview(@RequestBody JsonNode configuration) {
        owner();
        try {
            var envelope = mapper.createObjectNode();
            envelope.put("requestId", UUID.randomUUID().toString());
            envelope.put("expectedVersion", 1);
            envelope.put("studioSchemaVersion", 1);
            envelope.put("derivationVersion", PaperProjectPersistence.DERIVATION_VERSION);
            envelope.set("configuration", configuration);
            var validated = persistence.validateSave(envelope).configuration();
            var assessment = assess(validated, mapper.createArrayNode());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Preview(
                    assessment.design().net(), assessment.layout(), assessment.design().instructions()));
        } catch (IllegalArgumentException invalid) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(
                    new Failure("INVALID_PAPER_CONFIGURATION"));
        }
    }

    @GetMapping("/api/v1/paper/projects/{projectId}/revisions/{version}/export")
    public ResponseEntity<?> export(@PathVariable UUID projectId, @PathVariable long version,
                                     @RequestParam String format) {
        var saved = owned(projectId, version);
        if (saved.project().currentVersion() != version)
            return ResponseEntity.status(409).cacheControl(CacheControl.noStore()).body(new Failure("CURRENT_REVISION_REQUIRED"));
        try {
            var assessment = assess(saved.configuration(), saved.profileSnapshots());
            var sheet = sheet(saved.configuration(), saved.profileSnapshots());
            int copies = saved.configuration().path("copies").asInt(1);
            String filename;
            byte[] bytes;
            MediaType type;
            if ("PDF".equals(format)) {
                var result = PaperPdfExport.generate(projectId, Math.toIntExact(version), assessment, sheet, copies);
                filename = result.filename(); bytes = result.bytes(); type = MediaType.APPLICATION_PDF;
            } else if ("SVG".equals(format)) {
                var result = PaperSvgZipExport.generate(projectId, Math.toIntExact(version), assessment, sheet, copies);
                filename = result.filename(); bytes = result.bytes(); type = MediaType.parseMediaType("application/zip");
            } else return ResponseEntity.badRequest().body(new Failure("UNSUPPORTED_FORMAT"));
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(type)
                    .header("Content-Disposition", "attachment; filename=\"" + filename + "\"").body(bytes);
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            return ResponseEntity.status(409).cacheControl(CacheControl.noStore()).body(new Failure("PAPER_EXPORT_BLOCKED"));
        }
    }

    private PaperProjectPersistence.SavedRevision owned(UUID projectId, long version) {
        return persistence.getRevisionVersion(owner().userId(), projectId, version)
                .orElseThrow(PaperProjectPersistence.ProjectNotFoundException::new);
    }

    private static OwnerPrincipal owner() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal owner))
            throw new IllegalStateException("authenticated owner required");
        return owner;
    }

    private static PaperDesignDerivation.Assessment assess(JsonNode configuration, JsonNode snapshots) {
        var model = PaperPrintableArea.model(configuration);
        if (model == null) throw new IllegalArgumentException("Complete geometry required");
        return PaperDesignDerivation.assess(model, sheet(configuration, snapshots));
    }

    private static PaperSheetLayout.Sheet sheet(JsonNode configuration, JsonNode snapshots) {
        var s = PaperPrintableArea.sheet(configuration.path("sheet"), snapshots);
        if (s == null) throw new IllegalArgumentException("Complete sheet required");
        return new PaperSheetLayout.Sheet(BigDecimal.valueOf(s.width()), BigDecimal.valueOf(s.height()),
                BigDecimal.valueOf(s.top()), BigDecimal.valueOf(s.right()), BigDecimal.valueOf(s.bottom()),
                BigDecimal.valueOf(s.left()), s.orientations().stream().map(PaperSheetLayout.Orientation::valueOf).toList());
    }

    public record Revision(UUID projectId, UUID revisionId, long version, long currentVersion,
                           JsonNode configuration, String fingerprint) { }
    public record Preview(com.makerverse.paper.PaperNetGenerator.Net net, PaperSheetLayout.Assessment layout,
                          List<com.makerverse.paper.PaperAssemblyInstructions.Instruction> instructions) { }
    public record Failure(String code) { }
}
