package com.makerverse.platform.projects;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.projects.PaperProjectIntegrationConfiguration.PaperMutationAuthority;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.text.Normalizer;
import java.util.Set;
import java.util.UUID;

/** Disposable-only HTTP adapter for the already implemented private Paper persistence operations. */
@RestController
@Profile("makerverse-disposable-e2e")
@ConditionalOnProperty(name = "makerverse.paper.integration.enabled", havingValue = "true")
public final class PaperProjectController {
    private static final Set<String> CREATE_FIELDS = Set.of("operationId", "name", "studio");
    private static final Set<String> SAVE_FIELDS = Set.of("requestId", "expectedVersion", "studioSchemaVersion",
            "derivationVersion", "configuration", "template");
    private static final java.util.Map<String, Set<String>> REQUIRED_DIMENSIONS = java.util.Map.of(
            "CUBOID", Set.of("width", "depth", "height"),
            "CUBE", Set.of("edge"),
            "TRIANGULAR_PRISM", Set.of("a", "b", "c", "length"),
            "SQUARE_PYRAMID", Set.of("baseEdge", "height"));
    private static final String DEADLINE_HEADER = "Mutation-Not-After";

    private final PaperProjectPersistence persistence;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;
    private final PaperMutationAuthority authority;

    public PaperProjectController(PaperProjectPersistence persistence, PersistentRateLimiter limits,
                                  ClientAddressResolver addresses, PaperMutationAuthority authority) {
        this.persistence = persistence;
        this.limits = limits;
        this.addresses = addresses;
        this.authority = authority;
    }

    @PostMapping("/api/v1/projects")
    public ResponseEntity<?> create(@RequestHeader(value = DEADLINE_HEADER, required = false) String deadline,
                                    HttpServletRequest request) {
        OwnerPrincipal owner = owner();
        limits.admit("paper:create", addresses.resolve(request), owner.userId().toString());
        rejectQuery(request);
        JsonNode body = readBoundedBody(request);
        if (body == null) return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).cacheControl(CacheControl.noStore()).build();
        CreateInput input = validateCreate(body, deadline);
        PaperProjectPersistence.CreatedProject result = persistence.create(owner.userId(), input.operationId(),
                input.name(), "PAPER", deadline, authority.lineageId(), authority.authorityEpoch());
        if (result.replayed()) {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new CreateReplay(
                    input.operationId(), result.projectId(), "ACTIVE"));
        }
        ProjectView project = new ProjectView(result.projectId(), result.studio(), result.name(), result.createdAt(),
                result.updatedAt(), result.metadataVersion(), result.currentVersion(), result.revisionId());
        RevisionView revision = new RevisionView(result.revisionId(), result.currentVersion(),
                result.revisionCreatedAt(), result.studioSchemaVersion(), result.derivationVersion(), null,
                result.fingerprint(), result.configuration(), new ResolvedReferences(null, result.profileSnapshots()),
                new Compatibility("NOT_EVALUATED"), null);
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(new CreateResponse(project, revision));
    }

    @PutMapping("/api/v1/projects/{projectId}/configuration")
    public ResponseEntity<?> save(@PathVariable UUID projectId,
                                  @RequestHeader(value = DEADLINE_HEADER, required = false) String deadline,
                                  HttpServletRequest request) {
        OwnerPrincipal owner = owner();
        limits.admit("paper:save", addresses.resolve(request), owner.userId().toString());
        rejectQuery(request);
        JsonNode body = readBoundedBody(request);
        if (body == null) return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).cacheControl(CacheControl.noStore()).build();
        if (body.path("configuration").toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > PaperRequestBounds.MAX_CONFIGURATION_BYTES)
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).cacheControl(CacheControl.noStore()).build();
        validateSaveShape(body, deadline);
        PaperProjectPersistence.SavedRevision result;
        try {
            result = persistence.save(owner.userId(), projectId, body, deadline,
                    authority.lineageId(), authority.authorityEpoch());
        } catch (IllegalArgumentException invalid) {
            throw invalid("/configuration", "INVALID_CONFIGURATION");
        }
        if (result.replayed()) {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new SaveReplay(result.projectId(),
                    result.version(), result.revisionId(), true, result.receiptExpiresAt()));
        }
        PaperProjectPersistence.ProjectProjection p = result.project();
        ProjectView project = new ProjectView(p.projectId(), p.studio(), p.name(), p.createdAt(), p.updatedAt(),
                p.metadataVersion(), p.currentVersion(), p.currentRevisionId());
        RevisionView revision = new RevisionView(result.revisionId(), result.version(), result.createdAt(),
                result.studioSchemaVersion(), result.derivationVersion(), null, result.fingerprint(),
                result.configuration(), new ResolvedReferences(null, result.profileSnapshots()),
                new Compatibility("NOT_EVALUATED"), null);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new SaveResponse(project, revision, false, result.receiptExpiresAt()));
    }

    private static CreateInput validateCreate(JsonNode body, String deadline) {
        requireDeadline(deadline);
        requireObject(body);
        rejectUnknown(body, CREATE_FIELDS);
        UUID operationId = canonicalUuid(body, "operationId");
        JsonNode studio = body.get("studio");
        if (studio == null || !studio.isTextual() || !"PAPER".equals(studio.textValue()))
            throw invalid("/studio", "STUDIO_UNSUPPORTED");
        JsonNode rawName = body.get("name");
        if (rawName == null || !rawName.isTextual()) throw invalid("/name", "NAME_REQUIRED");
        String name = Normalizer.normalize(rawName.textValue().strip(), Normalizer.Form.NFC);
        int codePoints = name.codePointCount(0, name.length());
        if (codePoints < 1 || codePoints > 120 || name.codePoints().anyMatch(Character::isISOControl))
            throw invalid("/name", "NAME_INVALID");
        return new CreateInput(operationId, name);
    }

    private static void validateSaveShape(JsonNode body, String deadline) {
        requireDeadline(deadline);
        requireObject(body);
        rejectUnknown(body, SAVE_FIELDS);
        if (body.has("template") && !body.get("template").isNull())
            throw invalid("/template", "TEMPLATE_UNAVAILABLE");
        JsonNode configuration = body.get("configuration");
        if (configuration == null || !configuration.isObject() || !"PAPER".equals(configuration.path("studio").asText()))
            throw invalid("/configuration/studio", "STUDIO_REQUIRED");
        String family = configuration.path("modelFamily").asText();
        Set<String> required = REQUIRED_DIMENSIONS.get(family);
        if (required == null) throw invalid("/configuration/modelFamily", "FAMILY_REQUIRED");
        JsonNode dimensions = configuration.path("dimensions");
        if (!dimensions.isObject() || !"mm".equals(dimensions.path("unit").asText()))
            throw invalid("/configuration/dimensions", "DIMENSIONS_REQUIRED");
        JsonNode parameters = dimensions.path("parameters");
        if (!parameters.isObject()) throw invalid("/configuration/dimensions/parameters", "PARAMETERS_REQUIRED");
        for (String field : required) if (!parameters.has(field))
            throw invalid("/configuration/dimensions/parameters/" + field, "REQUIRED");
    }

    private static UUID canonicalUuid(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || !value.isTextual()) throw invalid("/" + field, "UUID_REQUIRED");
        try {
            UUID parsed = UUID.fromString(value.textValue());
            if (!parsed.toString().equals(value.textValue())) throw new IllegalArgumentException();
            return parsed;
        } catch (IllegalArgumentException malformed) {
            throw invalid("/" + field, "UUID_REQUIRED");
        }
    }

    private static void requireDeadline(String deadline) {
        if (deadline == null || !deadline.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{6}Z"))
            throw invalid("/Mutation-Not-After", "DEADLINE_REQUIRED");
    }

    private static void requireObject(JsonNode value) {
        if (value == null || !value.isObject()) throw invalid("", "OBJECT_REQUIRED");
    }

    private static void rejectUnknown(JsonNode value, Set<String> allowed) {
        for (String field : value.propertyNames()) if (!allowed.contains(field))
            throw invalid(RequestFieldPath.unknown(field), "UNKNOWN_FIELD");
    }

    private static void rejectQuery(HttpServletRequest request) {
        if (request.getParameterMap().size() != 0) throw invalid("", "QUERY_NOT_ALLOWED");
    }

    private static JsonNode readBoundedBody(HttpServletRequest request) {
        String contentType = request.getContentType();
        if (contentType == null || !contentType.split(";", 2)[0].trim().equalsIgnoreCase("application/json"))
            throw invalid("", "JSON_REQUIRED");
        try {
            byte[] bytes = PaperRequestBounds.read(request.getInputStream());
            if (bytes == null) return null;
            return PaperCanonicalizer.decodeRawJson(bytes);
        } catch (java.io.IOException | IllegalArgumentException malformed) {
            throw invalid("", "INVALID_JSON");
        }
    }

    private static OwnerPrincipal owner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal principal))
            throw new IllegalStateException("authenticated owner required");
        return principal;
    }

    static PaperRequestFailure invalid(String field, String code) {
        return new PaperRequestFailure(field, code);
    }

    private record CreateInput(UUID operationId, String name) { }
    public record ProjectView(UUID projectId, String studio, String name, java.time.Instant createdAt,
                              java.time.Instant updatedAt, long metadataVersion, long currentVersion,
                              UUID currentRevisionId) { }
    public record ResolvedReferences(Integer catalogueVersion, JsonNode profileSnapshots) { }
    public record Compatibility(String status) { }
    public record RevisionView(UUID revisionId, long version, java.time.Instant createdAt,
                               int studioSchemaVersion, String derivationVersion, Object template,
                               String configurationFingerprint, JsonNode configuration,
                               ResolvedReferences resolvedReferences, Compatibility compatibility,
                               Object derived) { }
    public record CreateResponse(ProjectView project, RevisionView revision) { }
    public record CreateReplay(UUID operationId, UUID projectId, String status) { }
    public record SaveResponse(ProjectView project, RevisionView revision, boolean replayed,
                               java.time.Instant receiptExpiresAt) { }
    public record SaveReplay(UUID projectId, long savedVersion, UUID revisionId, boolean replayed,
                             java.time.Instant receiptExpiresAt) { }

    public static final class PaperRequestFailure extends RuntimeException {
        private final String field;
        private final String code;
        PaperRequestFailure(String field, String code) { super(code); this.field = field; this.code = code; }
        public String field() { return field; }
        public String code() { return code; }
    }
}
