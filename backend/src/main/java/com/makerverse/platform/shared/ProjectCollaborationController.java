package com.makerverse.platform.shared;

import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.security.ClientAddressResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
public final class ProjectCollaborationController {
    private final ProjectCollaborationStore store;
    private final PersistentRateLimiter limits;
    private final ClientAddressResolver addresses;

    public ProjectCollaborationController(ProjectCollaborationStore store, PersistentRateLimiter limits,
                                          ClientAddressResolver addresses) {
        this.store = store;
        this.limits = limits;
        this.addresses = addresses;
    }

    public record Items<T>(List<T> items) {}

    private UUID actor(HttpServletRequest request, String action) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal principal))
            throw new ProjectCollaborationStore.Failure(401);
        if (!request.getParameterMap().isEmpty()) throw new ProjectCollaborationStore.Failure(400);
        limits.admit("collaboration:" + action, addresses.resolve(request), principal.userId().toString());
        return principal.userId();
    }

    private static void fields(JsonNode body, String... expected) {
        if (body == null || !body.isObject()) throw new ProjectCollaborationStore.Failure(400);
        Set<String> names = new HashSet<>();
        body.propertyNames().forEach(names::add);
        if (!names.equals(Set.of(expected))) throw new ProjectCollaborationStore.Failure(400);
    }

    private static String text(JsonNode body, String field, int max) {
        var value = body.get(field);
        if (value == null || !value.isTextual()) throw new ProjectCollaborationStore.Failure(400);
        String text = Normalizer.normalize(value.textValue().strip(), Normalizer.Form.NFC);
        if (text.isEmpty() || text.length() > max || text.codePoints().anyMatch(Character::isISOControl))
            throw new ProjectCollaborationStore.Failure(400);
        return text;
    }

    private static UUID operationId(JsonNode body) {
        String value = text(body, "operationId", 36);
        try {
            UUID id = UUID.fromString(value);
            if (!id.toString().equals(value)) throw new IllegalArgumentException();
            return id;
        } catch (IllegalArgumentException invalid) {
            throw new ProjectCollaborationStore.Failure(400);
        }
    }

    @GetMapping("/sharing")
    public ResponseEntity<ProjectCollaborationStore.Sharing> sharing(@PathVariable UUID projectId, HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(store.sharing(actor(request, "sharing-read"), projectId));
    }

    @PostMapping("/sharing")
    public ResponseEntity<Map<String, Object>> grant(@PathVariable UUID projectId, @RequestBody JsonNode body, HttpServletRequest request) {
        UUID actor = actor(request, "sharing-write");
        fields(body, "email", "role");
        String email = text(body, "email", 254).toLowerCase(Locale.ROOT);
        if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new ProjectCollaborationStore.Failure(400);
        store.grant(actor, projectId, email, text(body, "role", 10));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of());
    }

    @DeleteMapping("/sharing/{userId}")
    public ResponseEntity<Void> revoke(@PathVariable UUID projectId, @PathVariable UUID userId, HttpServletRequest request) {
        store.revoke(actor(request, "sharing-write"), projectId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/assistance")
    public ResponseEntity<Items<ProjectCollaborationStore.Assistance>> assistance(@PathVariable UUID projectId, HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Items<>(store.assistance(actor(request, "assistance-read"), projectId)));
    }

    @PostMapping("/assistance")
    public ResponseEntity<Map<String, Object>> post(@PathVariable UUID projectId, @RequestBody JsonNode body, HttpServletRequest request) {
        UUID actor = actor(request, "assistance-write");
        fields(body, "operationId", "message");
        store.postAssistance(actor, projectId, operationId(body), text(body, "message", 2000));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of());
    }

    @GetMapping("/workflow")
    public ResponseEntity<Items<ProjectCollaborationStore.Workflow>> workflow(@PathVariable UUID projectId, HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Items<>(store.workflow(actor(request, "workflow-read"), projectId)));
    }

    @PostMapping("/workflow")
    public ResponseEntity<Map<String, Object>> create(@PathVariable UUID projectId, @RequestBody JsonNode body, HttpServletRequest request) {
        UUID actor = actor(request, "workflow-write");
        fields(body, "operationId", "title");
        store.createWorkflow(actor, projectId, operationId(body), text(body, "title", 120));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of());
    }

    @PatchMapping("/workflow/{id}")
    public ResponseEntity<Map<String, Object>> transition(@PathVariable UUID projectId, @PathVariable UUID id,
                                            @RequestBody JsonNode body, HttpServletRequest request) {
        UUID actor = actor(request, "workflow-write");
        fields(body, "state", "version");
        var version = body.get("version");
        if (version == null || !version.isIntegralNumber() || !version.canConvertToLong() || version.longValue() < 1)
            throw new ProjectCollaborationStore.Failure(400);
        store.transition(actor, projectId, id, text(body, "state", 20), version.longValue());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of());
    }

    @ExceptionHandler(ProjectCollaborationStore.Failure.class)
    public ResponseEntity<Void> failure(ProjectCollaborationStore.Failure failure) {
        return ResponseEntity.status(failure.status()).cacheControl(CacheControl.noStore()).build();
    }
}
