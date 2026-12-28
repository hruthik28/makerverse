package com.makerverse.platform.projects;

import tools.jackson.databind.JsonNode;
import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.text.Normalizer;
import java.util.Set;
import java.util.UUID;

/** Disposable-only studio-neutral metadata shell creation. No studio runtime is invoked. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = "makerverse.projects.shell-creation-enabled", havingValue = "true")
public final class ProjectShellCreationController {
    private static final Set<String> FIELDS = Set.of("operationId", "name", "studio");
    private static final Set<String> STUDIOS = Set.of("PAPER", "BOOK", "BRICK");

    private final ProjectShellPersistence persistence;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;
    private final boolean productionStudios;
    private final boolean v1Studios;

    public ProjectShellCreationController(ProjectShellPersistence persistence, PersistentRateLimiter limits,
                                         ClientAddressResolver addresses, Environment environment) {
        this.persistence = persistence;
        this.limits = limits;
        this.addresses = addresses;
        this.productionStudios = environment.matchesProfiles("production-studios");
        this.v1Studios = environment.getProperty("makerverse.v1.studios.enabled", Boolean.class, false);
    }

    @PostMapping("/api/v1/project-shells")
    public ResponseEntity<ProjectShellPersistence.Shell> create(@RequestBody JsonNode body,
                                                                 HttpServletRequest request) {
        OwnerPrincipal owner = owner();
        limits.admit("projects:shell-create", addresses.resolve(request), owner.userId().toString());
        Input input = validate(body);
        var result = persistence.create(owner.userId(), input.operationId(), input.name(), input.studio());
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore()).body(result);
    }

    private Input validate(JsonNode body) {
        if (body == null || !body.isObject()) throw invalid("/", "OBJECT_REQUIRED");
        var fields = new java.util.HashSet<String>();
        body.propertyNames().forEach(fields::add);
        for (String field : fields) {
            if (!FIELDS.contains(field)) throw invalid(RequestFieldPath.unknown(field), "UNKNOWN_FIELD");
        }
        JsonNode operation = body.get("operationId");
        if (operation == null || !operation.isTextual()) throw invalid("/operationId", "UUID_REQUIRED");
        UUID operationId;
        try {
            operationId = UUID.fromString(operation.textValue());
            if (!operationId.toString().equals(operation.textValue())) throw new IllegalArgumentException();
        } catch (IllegalArgumentException exception) { throw invalid("/operationId", "UUID_REQUIRED"); }

        JsonNode studio = body.get("studio");
        if (studio == null || !studio.isTextual() || !STUDIOS.contains(studio.textValue())
                || (productionStudios && !v1Studios && "PAPER".equals(studio.textValue())))
            throw invalid("/studio", "STUDIO_UNSUPPORTED");

        JsonNode rawName = body.get("name");
        if (rawName == null || !rawName.isTextual()) throw invalid("/name", "NAME_REQUIRED");
        String name = Normalizer.normalize(rawName.textValue().strip(), Normalizer.Form.NFC);
        int codePoints = name.codePointCount(0, name.length());
        if (codePoints < 1 || codePoints > 120 || name.codePoints().anyMatch(Character::isISOControl))
            throw invalid("/name", "NAME_INVALID");
        return new Input(operationId, name, studio.textValue());
    }

    private static OwnerPrincipal owner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof OwnerPrincipal principal))
            throw new IllegalStateException("authenticated owner required");
        return principal;
    }

    private static ShellFailure invalid(String field, String code) { return new ShellFailure(400, code, field); }
    private record Input(UUID operationId, String name, String studio) { }

    public static final class ShellFailure extends RuntimeException {
        private final int status;
        private final String code;
        private final String field;
        ShellFailure(int status, String code, String field) { super(code); this.status = status; this.code = code; this.field = field; }
        public int status() { return status; }
        public String code() { return code; }
        public String field() { return field; }
    }
}
