package com.makerverse.platform.projects;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.platform.shared.ProjectCollaborationStore;
import com.makerverse.paper.PaperPdfExport;
import com.makerverse.paper.PaperSvgZipExport;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;
import java.util.concurrent.Semaphore;

/** Authenticated Paper calculations and bounded exports of an owned current revision. */
@RestController
@ConditionalOnProperty(name = "makerverse.paper.integration.enabled", havingValue = "true")
public final class PaperCalculationController {
    private final PaperProjectPersistence persistence;
    private final PaperCalculationService calculations;
    private final ProjectCollaborationStore collaboration;
    private final Semaphore exports = new Semaphore(2);

    public PaperCalculationController(PaperProjectPersistence persistence, ObjectMapper mapper,
                                      ProjectCollaborationStore collaboration) {
        this.persistence = persistence;
        this.calculations = new PaperCalculationService(persistence, mapper);
        this.collaboration = collaboration;
    }

    @PostMapping("/api/v1/paper/calculations")
    public ResponseEntity<PaperCalculationService.Calculation> calculate(@RequestBody JsonNode configuration,
                                                                          HttpServletRequest request) {
        owner();
        if (!request.getParameterMap().isEmpty()) throw invalid();
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(calculations.calculate(configuration, null));
        } catch (IllegalArgumentException | NullPointerException invalid) {
            throw invalid();
        }
    }

    public record ExportRequest(UUID revisionId, String format) { }
    public record SavedPaper(UUID projectId, UUID revisionId, long version, String name, JsonNode configuration) { }

    @GetMapping("/api/v1/paper/projects/{projectId}")
    public ResponseEntity<SavedPaper> get(@PathVariable UUID projectId) {
        var current = readCurrent(owner(), projectId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new SavedPaper(current.projectId(),
                current.revisionId(), current.currentVersion(), current.name(), current.configuration()));
    }


    @PostMapping("/api/v1/paper/projects/{projectId}/exports")
    public ResponseEntity<byte[]> export(@PathVariable UUID projectId, @RequestBody ExportRequest input,
                                          HttpServletRequest request) {
        UUID owner = owner();
        if (!request.getParameterMap().isEmpty() || input == null || input.revisionId() == null
                || !("PDF".equals(input.format()) || "SVG".equals(input.format()))) throw invalid();
        var current = readCurrent(owner, projectId);
        if (!current.revisionId().equals(input.revisionId())) throw invalid();
        PaperCalculationService.Calculation calculation;
        try { calculation = calculations.calculate(current.configuration(), current.profileSnapshots()); }
        catch (IllegalArgumentException invalid) { throw invalid(); }
        if (calculation.estimate() == null || current.currentVersion() > Integer.MAX_VALUE) throw invalid();
        if (!exports.tryAcquire()) throw invalid();
        try {
            boolean pdf = "PDF".equals(input.format());
            int version = (int) current.currentVersion();
            byte[] bytes;
            String filename;
            if (pdf) {
                var file = PaperPdfExport.generate(projectId, version, calculation.assessment(),
                        calculation.sheet(), calculation.copies());
                bytes = file.bytes(); filename = file.filename();
            } else {
                var file = PaperSvgZipExport.generate(projectId, version, calculation.assessment(),
                        calculation.sheet(), calculation.copies());
                bytes = file.bytes(); filename = file.filename();
            }
            if (bytes.length > 16 * 1024 * 1024) throw invalid();
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .contentType(pdf ? MediaType.APPLICATION_PDF : MediaType.parseMediaType("application/zip"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment filename=\"" + filename + "\"")
                    .header("X-Content-Type-Options", "nosniff").body(bytes);
        } finally { exports.release(); }
    }

    private static UUID owner() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal principal))
            throw new IllegalStateException("authenticated owner required");
        return principal.userId();
    }

    private PaperProjectPersistence.CreatedProject readCurrent(UUID actor, UUID projectId) {
        return collaboration.withStudioRead(actor, projectId, owner ->
                persistence.get(owner, projectId).orElseThrow(PaperProjectPersistence.ProjectNotFoundException::new));
    }

    private static PaperProjectController.PaperRequestFailure invalid() {
        return new PaperProjectController.PaperRequestFailure("/configuration", "INVALID_CONFIGURATION");
    }
}
