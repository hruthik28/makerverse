package com.makerverse.platform.projects;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import com.makerverse.identity.OwnerPrincipal;
import com.makerverse.identity.PersistentRateLimiter;
import com.makerverse.platform.api.RequestTraceFilter;
import com.makerverse.platform.security.ClientAddressResolver;
import com.makerverse.platform.security.CursorClaimsCodec;
import com.makerverse.platform.security.CursorTokenCipher;
import com.makerverse.platform.security.CursorTokenVerifier;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Opt-in disposable authenticated project metadata listing; never registered in ordinary runtime. */
@RestController
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = "makerverse.security.cursor.listing-enabled", havingValue = "true")
public final class CursorProjectListingController {
    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 100;
    private static final DateTimeFormatter UTC_MICROS = DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS'Z'").withZone(ZoneOffset.UTC);
    private static final Set<String> PARAMETERS = Set.of("query", "studio", "sort", "direction", "cursor", "limit");
    private static final ObjectMapper JSON = new ObjectMapper();
    private final ProjectListingPersistence persistence;
    private final CursorTokenVerifier verifier;
    private final PersistentRateLimiter rateLimiter;
    private final ClientAddressResolver addresses;

    public CursorProjectListingController(ProjectListingPersistence persistence, CursorTokenVerifier verifier,
                                          PersistentRateLimiter rateLimiter, ClientAddressResolver addresses) {
        this.persistence = persistence; this.verifier = verifier; this.rateLimiter = rateLimiter; this.addresses = addresses;
    }

    @GetMapping("/api/v1/projects")
    public ResponseEntity<Page> list(HttpServletRequest request) {
        OwnerPrincipal owner = owner();
        rateLimiter.admit("projects:list", addresses.resolve(request), owner.userId().toString());
        Request q = parse(request);
        ObjectNode resource = JSON.createObjectNode().put("kind", "owner-project-collection");
        ObjectNode query = JSON.createObjectNode();
        if (!q.query().isEmpty()) query.put("query", q.query());
        if (q.studio() != null) query.put("studio", q.studio());
        ArrayNode sort = JSON.createArrayNode();
        sort.add(JSON.createArrayNode().add(q.sort()).add(q.direction()));
        sort.add(JSON.createArrayNode().add("id").add(q.direction()));
        CursorClaimsCodec.Expected expected = new CursorClaimsCodec.Expected("projects.list", resource,
                owner.userId(), query, sort, q.limit());
        CursorClaimsCodec.Claims previous = null;
        if (q.cursor() != null) {
            try { previous = verifier.verify(q.cursor(), expected); }
            catch (CursorClaimsCodec.InvalidClaims | CursorTokenCipher.InvalidCursor e) { throw invalidCursor(); }
            catch (CursorTokenVerifier.ClockUnavailable | CursorTokenCipher.KeyUnavailable | CursorTokenCipher.NonceUnavailable e) {
                throw serviceUnavailable();
            }
        }
        ProjectListingPersistence.ProjectCursor after = previous == null ? null : new ProjectListingPersistence.ProjectCursor(
                cursorValue(previous.last().get(0), q.sort()), UUID.fromString(previous.last().get(1).asText()));
        List<ProjectListingPersistence.ProjectSummary> rows = persistence.page(owner.userId(), q.query(), q.studio(),
                q.sort(), "DESC".equals(q.direction()), after, q.limit() + 1);
        boolean more = rows.size() > q.limit();
        List<ProjectListingPersistence.ProjectSummary> pageRows = more ? rows.subList(0, q.limit()) : rows;
        String next = null;
        if (more) {
            ProjectListingPersistence.ProjectSummary lastRow = pageRows.get(pageRows.size() - 1);
            ArrayNode last = JSON.createArrayNode();
            Object value = switch (q.sort()) {
                case "createdAt" -> lastRow.createdAt();
                case "name" -> lastRow.name();
                default -> lastRow.updatedAt();
            };
            last.add(value instanceof Instant instant ? UTC_MICROS.format(instant) : value.toString());
            last.add(lastRow.id().toString());
            try {
                next = verifier.issue(new CursorClaimsCodec.Claims("projects.list", resource, owner.userId(), query,
                        sort, q.limit(), last, "LIVE_KEYSET", Instant.EPOCH, Instant.EPOCH.plusSeconds(1)));
            } catch (CursorTokenVerifier.ClockUnavailable | CursorTokenCipher.KeyUnavailable | CursorTokenCipher.NonceUnavailable e) {
                throw serviceUnavailable();
            }
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Page(pageRows, next));
    }

    private static Object cursorValue(JsonNode node, String sort) {
        return "name".equals(sort) ? node.asText() : Instant.parse(node.asText());
    }

    private static Request parse(HttpServletRequest request) {
        Map<String, String[]> params = request.getParameterMap();
        for (var entry : params.entrySet()) {
            if (!PARAMETERS.contains(entry.getKey()) || entry.getValue() == null || entry.getValue().length != 1)
                throw invalidRequest("/" + entry.getKey());
        }
        String query = value(request, "query");
        if (query == null) query = "";
        if (query.length() > 200 || query.codePoints().anyMatch(Character::isISOControl)) throw invalidRequest("/query");
        String studio = value(request, "studio");
        if (studio != null && !Set.of("PAPER", "BOOK", "BRICK").contains(studio)) throw invalidRequest("/studio");
        String sort = value(request, "sort"); if (sort == null) sort = "updatedAt";
        if (!Set.of("updatedAt", "createdAt", "name").contains(sort)) throw invalidRequest("/sort");
        String direction = value(request, "direction"); if (direction == null) direction = "desc";
        if (!Set.of("asc", "desc").contains(direction)) throw invalidRequest("/direction");
        String limitToken = value(request, "limit"); int limit = DEFAULT_LIMIT;
        if (limitToken != null) {
            if (!limitToken.matches("(?:[1-9][0-9]{0,2})")) throw invalidRequest("/limit");
            try { limit = Integer.parseInt(limitToken); } catch (NumberFormatException e) { throw invalidRequest("/limit"); }
            if (limit > MAX_LIMIT) throw invalidRequest("/limit");
        }
        String cursor = value(request, "cursor");
        if (cursor != null && (cursor.isEmpty() || cursor.length() > 8192)) throw invalidCursor();
        return new Request(query, studio, sort, direction.toUpperCase(java.util.Locale.ROOT), cursor, limit);
    }

    private static String value(HttpServletRequest request, String name) {
        String[] values = request.getParameterValues(name);
        if (values == null) return null;
        if (values.length != 1) throw invalidRequest("/" + name);
        return values[0];
    }

    private static OwnerPrincipal owner() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OwnerPrincipal principal))
            throw new IllegalStateException("authenticated owner required");
        return principal;
    }
    private static ListingFailure invalidCursor() { return new ListingFailure(400, "CURSOR_INVALID", "/cursor"); }
    private static ListingFailure invalidRequest(String field) { return new ListingFailure(400, "VALIDATION_FAILED", field); }
    private static ListingFailure serviceUnavailable() { return new ListingFailure(503, "SERVICE_UNAVAILABLE", null); }

    public record Page(List<ProjectListingPersistence.ProjectSummary> items, String nextCursor) { }
    public static final class ListingFailure extends RuntimeException {
        private final int status; private final String code; private final String field;
        ListingFailure(int status, String code, String field) { super(code); this.status = status; this.code = code; this.field = field; }
        public int status() { return status; } public String code() { return code; } public String field() { return field; }
    }
    private record Request(String query, String studio, String sort, String direction, String cursor, int limit) { }
}
