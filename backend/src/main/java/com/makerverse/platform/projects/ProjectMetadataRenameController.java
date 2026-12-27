package com.makerverse.platform.projects;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Disposable-only owner-scoped project metadata rename; creates no studio revision. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = "makerverse.projects.rename-enabled", havingValue = "true")
public final class ProjectMetadataRenameController {
    private static final Set<String> FIELDS = Set.of("expectedMetadataVersion", "name");

    private final ProjectMetadataPersistence persistence;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;

    public ProjectMetadataRenameController(ProjectMetadataPersistence persistence, PersistentRateLimiter limits,
                                           ClientAddressResolver addresses) {
        this.persistence = persistence;
        this.limits = limits;
        this.addresses = addresses;
    }

    @PatchMapping("/api/v1/projects/{projectId}")
    public ResponseEntity<ProjectMetadataPersistence.ProjectMetadata> rename(@PathVariable UUID projectId,
                                                                              @RequestBody JsonNode body,
                                                                              HttpServletRequest request) {
        OwnerPrincipal owner = owner();
        limits.admit("projects:rename", addresses.resolve(request), owner.userId().toString());
        if (request.getParameterMap().size() != 0) throw invalid("/", "QUERY_NOT_ALLOWED");
        Input input = validate(body);
        var renamed = persistence.rename(owner.userId(), projectId, input.expectedMetadataVersion(), input.name());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(renamed);
    }

    private static Input validate(JsonNode body) {
        if (body == null || !body.isObject()) throw invalid("/", "OBJECT_REQUIRED");
        Set<String> fields = new HashSet<>();
        body.propertyNames().forEach(fields::add);
        for (String field : fields) if (!FIELDS.contains(field)) throw invalid(RequestFieldPath.unknown(field), "UNKNOWN_FIELD");
        JsonNode expected = body.get("expectedMetadataVersion");
        if (expected == null || !expected.isIntegralNumber() || !expected.canConvertToLong() || expected.longValue() < 1)
            throw invalid("/expectedMetadataVersion", "POSITIVE_INTEGER_REQUIRED");
        JsonNode rawName = body.get("name");
        if (rawName == null || !rawName.isTextual()) throw invalid("/name", "NAME_REQUIRED");
        String name = Normalizer.normalize(rawName.textValue().strip(), Normalizer.Form.NFC);
        int codePoints = name.codePointCount(0, name.length());
        if (codePoints < 1 || codePoints > 120 || name.codePoints().anyMatch(Character::isISOControl))
            throw invalid("/name", "NAME_INVALID");
        return new Input(expected.longValue(), name);
    }

    private static OwnerPrincipal owner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal principal))
            throw new IllegalStateException("authenticated owner required");
        return principal;
    }

    private static RenameFailure invalid(String field, String code) { return new RenameFailure(400, field, code); }
    private record Input(long expectedMetadataVersion, String name) { }

    public static final class RenameFailure extends RuntimeException {
        private final int status;
        private final String field;
        private final String code;
        RenameFailure(int status, String field, String code) {
            super(code); this.status = status; this.field = field; this.code = code;
        }
        public int status() { return status; }
        public String field() { return field; }
        public String code() { return code; }
    }
}
