package com.makerverse.platform.projects;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import com.makerverse.platform.assistance.StudioTemplateCatalogue;
import com.makerverse.platform.assistance.TemplateApplicationAudit;
import com.makerverse.platform.book.BookProjectPersistence;
import com.makerverse.platform.book.BookCalculationController;
import com.makerverse.platform.brick.BrickCalculationController;
import com.makerverse.platform.brick.BrickProjectPersistence;
import com.makerverse.platform.projects.PaperProjectIntegrationConfiguration.PaperMutationAuthority;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

/** Confirmed template application uses the same validated, fenced revision writes as the studios. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = {"makerverse.paper.integration.enabled", "makerverse.book.persistence.enabled",
        "makerverse.brick.persistence.enabled"}, havingValue = "true")
public final class TemplateApplicationController {
    public record Application(UUID operationId, UUID projectId, Long expectedVersion, Integer templateVersion,
                              Boolean confirmed, JsonNode configuration) { }

    private final BookProjectPersistence books;
    private final BrickProjectPersistence bricks;
    private final PaperProjectPersistence paper;
    private final PaperMutationAuthority authority;
    private final BookMutationCoordinator mutations;
    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;

    public TemplateApplicationController(BookProjectPersistence books, BrickProjectPersistence bricks,
            PaperProjectPersistence paper, PaperMutationAuthority authority, BookMutationCoordinator mutations,
            ObjectMapper mapper, JdbcTemplate jdbc, PersistentRateLimiter limits, ClientAddressResolver addresses) {
        this.books = books; this.bricks = bricks; this.paper = paper; this.authority = authority;
        this.mutations = mutations; this.mapper = mapper; this.jdbc = jdbc; this.limits = limits; this.addresses = addresses;
    }

    @PostMapping("/api/v1/studio-templates/{studio}/{templateId}/applications")
    public ResponseEntity<?> apply(@PathVariable StudioTemplateCatalogue.Studio studio, @PathVariable String templateId,
            @RequestBody Application input, @RequestHeader(value = "Mutation-Not-After", required = false) String deadline,
            HttpServletRequest request) {
        UUID owner = owner();
        limits.admit("studio:template:apply", addresses.resolve(request), owner.toString());
        if (input == null || input.operationId() == null || input.projectId() == null
                || input.expectedVersion() == null || input.expectedVersion() < 1 || input.templateVersion() == null
                || !Boolean.TRUE.equals(input.confirmed()) || input.configuration() == null)
            return ResponseEntity.badRequest().body(Map.of("code", "CONFIRMATION_AND_CONFIGURATION_REQUIRED"));
        try {
            var template = StudioTemplateCatalogue.require(studio, templateId, input.templateVersion());
            var config = input.configuration();
            if (!matches(template, config)) throw new IllegalArgumentException("Template configuration mismatch");
            var selection = new TemplateApplicationAudit.Selection(studio.name(), template.id(), template.version());
            UUID project = input.projectId();
            UUID operation = input.operationId();
            long expected = input.expectedVersion();
            UUID revision;
            long version;
            if (studio == StudioTemplateCatalogue.Studio.PAPER) {
                var envelope = mapper.createObjectNode();
                envelope.put("requestId", operation.toString()); envelope.put("expectedVersion", expected);
                envelope.put("studioSchemaVersion", 1); envelope.put("derivationVersion", PaperProjectPersistence.DERIVATION_VERSION);
                envelope.set("configuration", config);
                var saved = paper.saveWithSelection(owner, project, envelope, deadline,
                        authority.lineageId(), authority.authorityEpoch(), selection);
                revision = saved.revisionId(); version = saved.version();
            } else {
                byte[] identity = mapper.writeValueAsBytes(Map.of("studio", studio.name(), "templateId", templateId,
                        "templateVersion", template.version(), "expectedVersion", expected, "configuration", config));
                BookMutationCoordinator.Result result;
                if (studio == StudioTemplateCatalogue.Studio.BOOK) {
                    var book = mapper.readValue(mapper.writeValueAsBytes(config), BookCalculationController.CalculationRequest.class);
                    books.requireOwned(owner, project);
                    result = mutations.execute(owner, project, operation, deadline, identity, (connection, boundary) -> {
                        var saved = books.writeSave(connection, owner, project, expected, book);
                        TemplateApplicationAudit.append(connection, owner, operation, project, saved.revisionId(),
                                saved.version(), selection, boundary);
                        return saved;
                    });
                } else {
                    var brick = mapper.readValue(mapper.writeValueAsBytes(config), BrickCalculationController.Configuration.class);
                    var design = BrickCalculationController.parse(new BrickCalculationController.CalculationRequest(brick));
                    result = mutations.execute(owner, project, operation, deadline, identity, (connection, boundary) -> {
                        var saved = bricks.writeSave(connection, owner, project, expected, design, brick.catalogueVersion());
                        TemplateApplicationAudit.append(connection, owner, operation, project, saved.revisionId(),
                                saved.version(), selection, boundary);
                        return saved;
                    });
                }
                revision = result.revisionId(); version = result.version();
            }
            var receipt = receipt(owner, operation);
            if (receipt == null || !receipt.projectId().equals(project) || !receipt.revisionId().equals(revision)
                    || receipt.revisionVersion() != version || !receipt.templateId().equals(templateId)
                    || !receipt.studio().equals(studio.name()) || receipt.templateVersion() != template.version())
                throw new PaperProjectPersistence.RecoveryIntegrityException();
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(receipt);
        } catch (IllegalArgumentException invalid) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(Map.of("code", "INVALID_TEMPLATE_APPLICATION"));
        }
    }

    @GetMapping("/api/v1/studio-template-applications/{operationId}")
    public ResponseEntity<?> get(@PathVariable UUID operationId, HttpServletRequest request) {
        UUID owner = owner();
        limits.admit("studio:template:receipt", addresses.resolve(request), owner.toString());
        var receipt = receipt(owner, operationId);
        return receipt == null ? ResponseEntity.notFound().build()
                : ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(receipt);
    }

    private TemplateApplicationAudit.Receipt receipt(UUID owner, UUID operation) {
        return jdbc.query("""
                SELECT project_id,revision_id,revision_version,studio_type,template_id,template_version,outcome,applied_at
                  FROM template_application_receipt WHERE owner_user_id=? AND operation_id=?
                """, rs -> rs.next() ? new TemplateApplicationAudit.Receipt(operation,
                rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getLong(3), rs.getString(4),
                rs.getString(5), rs.getInt(6), rs.getString(7), rs.getTimestamp(8).toInstant()) : null, owner, operation);
    }

    private static boolean matches(StudioTemplateCatalogue.Template template, JsonNode config) {
        if (!config.isObject()) return false;
        return switch (template.id()) {
            case "paper-cube" -> "PAPER".equals(config.path("studio").asText()) && "CUBE".equals(config.path("modelFamily").asText());
            case "paper-cuboid" -> "PAPER".equals(config.path("studio").asText()) && "CUBOID".equals(config.path("modelFamily").asText());
            case "paper-triangular-prism" -> "PAPER".equals(config.path("studio").asText()) && "TRIANGULAR_PRISM".equals(config.path("modelFamily").asText());
            case "paper-square-pyramid" -> "PAPER".equals(config.path("studio").asText()) && "SQUARE_PYRAMID".equals(config.path("modelFamily").asText());
            case "book-saddle-stitch" -> "SADDLE_STITCH".equals(config.path("bindingType").asText());
            case "book-pamphlet-stitch" -> "PAMPHLET_STITCH".equals(config.path("bindingType").asText());
            case "brick-t10" -> "BRICK".equals(config.path("studio").asText()) && config.path("catalogueVersion").asInt() == 1;
            default -> false;
        };
    }

    private static UUID owner() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal principal))
            throw new IllegalStateException("authenticated owner required");
        return principal.userId();
    }
}
