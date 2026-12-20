package com.makerverse.platform.security;

import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.JsonParser;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Strict implementation of the API's MAKERVERSE-CURSOR-CANON-1 claim byte profile. */
public final class CursorClaimsCodec {
    public static final int VERSION = 1;
    public static final Duration MAX_LIFETIME = Duration.ofMinutes(15);
    private static final DateTimeFormatter UTC_MICROS = DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS'Z'").withZone(ZoneOffset.UTC);
    private static final JsonFactory JSON = JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();
    private static final ObjectMapper MAPPER = new ObjectMapper(JSON);
    private static final Comparator<String> SCALAR_ORDER = CursorClaimsCodec::compareScalars;
    private static final Set<String> PRIVATE_ROUTES = Set.of("projects.list", "studio.templates.list",
            "studio.profiles.list", "project.revisions.list", "mutation-recovery.list");

    /** JsonNode members are defensively copied to prevent post-validation mutation. */
    public record Claims(String route, JsonNode resource, UUID ownerId, JsonNode query, JsonNode sort,
                         int limit, JsonNode last, String consistency, Instant issuedAt, Instant expiresAt) {
        public Claims {
            resource = copy(resource);
            query = copy(query);
            sort = copy(sort);
            last = copy(last);
        }
        @Override public JsonNode resource() { return copy(resource); }
        @Override public JsonNode query() { return copy(query); }
        @Override public JsonNode sort() { return copy(sort); }
        @Override public JsonNode last() { return copy(last); }
    }

    /** Values are the route's already authenticated, authorized, normalized request context. */
    public record Expected(String route, JsonNode resource, UUID ownerId, JsonNode query,
                           JsonNode sort, int limit) {
        public Expected {
            resource = copy(resource);
            query = copy(query);
            sort = copy(sort);
        }
        @Override public JsonNode resource() { return copy(resource); }
        @Override public JsonNode query() { return copy(query); }
        @Override public JsonNode sort() { return copy(sort); }
    }

    public byte[] encode(Claims claims) {
        validate(claims);
        ObjectNode root = MAPPER.createObjectNode();
        root.put("version", VERSION);
        root.put("route", claims.route());
        root.set("resource", claims.resource());
        if (claims.ownerId() != null) root.put("ownerId", canonicalUuid(claims.ownerId()));
        root.set("query", claims.query());
        root.set("sort", claims.sort());
        root.put("limit", claims.limit());
        root.set("last", claims.last());
        root.put("consistency", claims.consistency());
        root.put("issuedAt", formatInstant(claims.issuedAt()));
        root.put("expiresAt", formatInstant(claims.expiresAt()));
        StringBuilder out = new StringBuilder(256).append('{');
        appendField("version", root.get("version"), out, true);
        appendField("route", root.get("route"), out, false);
        appendField("resource", root.get("resource"), out, false);
        if (claims.ownerId() != null) appendField("ownerId", root.get("ownerId"), out, false);
        appendField("query", root.get("query"), out, false);
        appendField("sort", root.get("sort"), out, false);
        appendField("limit", root.get("limit"), out, false);
        appendField("last", root.get("last"), out, false);
        appendField("consistency", root.get("consistency"), out, false);
        appendField("issuedAt", root.get("issuedAt"), out, false);
        appendField("expiresAt", root.get("expiresAt"), out, false);
        out.append('}');
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Parses only canonical bytes: duplicate keys, invalid UTF-8, extra tokens and alternate encodings fail. */
    public Claims decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) throw new InvalidClaims();
        String json;
        try {
            json = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException malformedUtf8) {
            throw new InvalidClaims();
        }
        JsonNode root;
        try (JsonParser parser = JSON.createParser(json)) {
            root = MAPPER.readTree(parser);
            if (root == null || parser.nextToken() != null) throw new InvalidClaims();
        } catch (InvalidClaims invalid) {
            throw invalid;
        } catch (RuntimeException malformed) {
            throw new InvalidClaims();
        } catch (Exception malformed) {
            throw new InvalidClaims();
        }
        Claims claims = fromJson(root);
        byte[] canonical = encode(claims);
        if (!java.util.Arrays.equals(bytes, canonical)) throw new InvalidClaims();
        return claims;
    }

    /** Verifies all protected request bindings after ordinary authentication and resource authorization. */
    public Claims requireBinding(Claims claims, Expected expected) {
        validate(claims);
        if (expected == null || !claims.route().equals(expected.route())
                || !same(claims.resource(), expected.resource())
                || !java.util.Objects.equals(claims.ownerId(), expected.ownerId())
                || !same(claims.query(), expected.query()) || !same(claims.sort(), expected.sort())
                || claims.limit() != expected.limit()) throw new InvalidClaims();
        return claims;
    }

    private Claims fromJson(JsonNode root) {
        if (root == null || !root.isObject()) throw new InvalidClaims();
        String route = text(root.get("route"));
        boolean privateRoute = PRIVATE_ROUTES.contains(route);
        Set<String> fields = new HashSet<>();
        root.propertyNames().forEach(fields::add);
        Set<String> expectedFields = new HashSet<>(Set.of("version", "route", "resource", "query", "sort",
                "limit", "last", "consistency", "issuedAt", "expiresAt"));
        if (privateRoute) expectedFields.add("ownerId");
        if (!fields.equals(expectedFields)) throw new InvalidClaims();
        JsonNode version = root.get("version");
        if (version == null || !version.isIntegralNumber() || !version.canConvertToInt()
                || version.intValue() != VERSION) throw new InvalidClaims();
        UUID owner = privateRoute ? parseUuid(text(root.get("ownerId"))) : null;
        if (!privateRoute && !"brick.catalogue.list".equals(route)) throw new InvalidClaims();
        JsonNode resource = requiredObject(root, "resource");
        JsonNode query = requiredObject(root, "query");
        JsonNode sort = requiredArray(root, "sort");
        JsonNode last = requiredArray(root, "last");
        JsonNode limitNode = root.get("limit");
        if (limitNode == null || !limitNode.isIntegralNumber() || !limitNode.canConvertToInt()
                || limitNode.intValue() < 1) throw new InvalidClaims();
        Claims claims = new Claims(route, resource, owner, query, sort, limitNode.intValue(), last,
                text(root.get("consistency")), parseInstant(text(root.get("issuedAt"))),
                parseInstant(text(root.get("expiresAt"))));
        validate(claims);
        return claims;
    }

    private static void validate(Claims c) {
        if (c == null || c.route() == null || c.resource == null || !c.resource.isObject()
                || c.query == null || !c.query.isObject() || c.sort == null || !c.sort.isArray()
                || c.last == null || !c.last.isArray() || c.limit() < 1
                || !"LIVE_KEYSET".equals(c.consistency()) || c.issuedAt() == null || c.expiresAt() == null) {
            throw new InvalidClaims();
        }
        boolean privateRoute = PRIVATE_ROUTES.contains(c.route());
        if (!privateRoute && !"brick.catalogue.list".equals(c.route())) throw new InvalidClaims();
        if (privateRoute != (c.ownerId() != null)) throw new InvalidClaims();
        validateResource(c.route(), c.resource);
        validateQuery(c.route(), c.query);
        if ("studio.profiles.list".equals(c.route()) && "BINDING".equals(c.query.path("kind").asText())
                && !"BOOK".equals(text(c.resource.get("studioId")))) throw new InvalidClaims();
        if ("brick.catalogue.list".equals(c.route()) && c.query.has("version")
                && !text(c.query.get("version")).equals(text(c.resource.get("releaseVersion")))) {
            throw new InvalidClaims();
        }
        validateSortAndLast(c.sort, c.last);
        Duration lifetime = Duration.between(c.issuedAt(), c.expiresAt());
        if (lifetime.isNegative() || lifetime.isZero() || lifetime.compareTo(MAX_LIFETIME) > 0) {
            throw new InvalidClaims();
        }
    }

    private static void validateResource(String route, JsonNode resource) {
        String kind = text(resource.get("kind"));
        Set<String> fields;
        String requiredKind;
        switch (route) {
            case "projects.list" -> { requiredKind = "owner-project-collection"; fields = Set.of("kind"); }
            case "studio.templates.list" -> { requiredKind = "studio"; fields = Set.of("kind", "studioId"); }
            case "studio.profiles.list" -> { requiredKind = "studio-profiles"; fields = Set.of("kind", "studioId"); }
            case "brick.catalogue.list" -> { requiredKind = "brick-catalogue-release"; fields = Set.of("kind", "releaseVersion"); }
            case "project.revisions.list" -> { requiredKind = "project"; fields = Set.of("kind", "projectId"); }
            case "mutation-recovery.list" -> { requiredKind = "owner-mutation-recovery"; fields = Set.of("kind"); }
            default -> throw new InvalidClaims();
        }
        if (!requiredKind.equals(kind) || !memberNames(resource).equals(fields)) throw new InvalidClaims();
        if (resource.has("projectId")) parseUuid(text(resource.get("projectId")));
        if (resource.has("studioId")) {
            Set<String> studios = "studio".equals(requiredKind) ? Set.of("PAPER", "BOOK", "BRICK")
                    : Set.of("PAPER", "BOOK");
            if (!studios.contains(text(resource.get("studioId")))) throw new InvalidClaims();
        }
        if (resource.has("releaseVersion") && (!resource.get("releaseVersion").isTextual()
                || resource.get("releaseVersion").textValue().isBlank())) throw new InvalidClaims();
    }

    private static void validateQuery(String route, JsonNode query) {
        Set<String> allowed = switch (route) {
            case "projects.list" -> Set.of("query", "studio");
            case "studio.templates.list", "project.revisions.list" -> Set.of();
            case "studio.profiles.list" -> Set.of("kind");
            case "brick.catalogue.list" -> Set.of("version", "query", "category");
            case "mutation-recovery.list" -> Set.of("state", "rRecentMicros");
            default -> throw new InvalidClaims();
        };
        Set<String> names = memberNames(query);
        if (!allowed.containsAll(names)) throw new InvalidClaims();
        for (String name : names) {
            JsonNode value = query.get(name);
            if ("rRecentMicros".equals(name)) {
                if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() < 0) throw new InvalidClaims();
            } else if (!value.isTextual()) throw new InvalidClaims();
        }
        if ("projects.list".equals(route) && query.has("studio")
                && !Set.of("PAPER", "BOOK", "BRICK").contains(text(query.get("studio")))) throw new InvalidClaims();
        if ("studio.profiles.list".equals(route) && query.has("kind")
                && !Set.of("MATERIAL", "SHEET", "BINDING").contains(text(query.get("kind")))) throw new InvalidClaims();
        if ("mutation-recovery.list".equals(route)) {
            if (!query.has("state")) throw new InvalidClaims();
            String state = text(query.get("state"));
            if (!"unresolved".equals(state) && !"recent".equals(state)) throw new InvalidClaims();
            if ("recent".equals(state) != query.has("rRecentMicros")) throw new InvalidClaims();
            if (query.has("rRecentMicros") && query.get("rRecentMicros").longValue() < 1) throw new InvalidClaims();
        }
    }

    private static void validateSortAndLast(JsonNode sort, JsonNode last) {
        if (sort.isEmpty() || sort.size() != last.size()) throw new InvalidClaims();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < sort.size(); i++) {
            JsonNode pair = sort.get(i);
            if (!pair.isArray() || pair.size() != 2) throw new InvalidClaims();
            String field = text(pair.get(0));
            String direction = text(pair.get(1));
            if (field.isBlank() || !seen.add(field) || !Set.of("ASC", "DESC").contains(direction)) throw new InvalidClaims();
            JsonNode key = last.get(i);
            if (key == null || key.isNull() || key.isFloatingPointNumber() || !(key.isTextual() || key.isIntegralNumber())) {
                throw new InvalidClaims();
            }
            if (isUuidKey(field)) parseUuid(text(key));
            if (isTimestampKey(field)) parseInstant(text(key));
            if ("version".equals(field) && (!key.isIntegralNumber() || !key.canConvertToLong())) throw new InvalidClaims();
            if (!isUuidKey(field) && !isTimestampKey(field) && !"version".equals(field) && !key.isTextual()) {
                throw new InvalidClaims();
            }
        }
    }

    private static boolean isUuidKey(String field) {
        return Set.of("id", "projectId", "revisionId", "intentId", "partId").contains(field);
    }
    private static boolean isTimestampKey(String field) {
        return Set.of("createdAt", "updatedAt", "stateChangedAt", "issuedAt").contains(field);
    }
    private static JsonNode requiredObject(JsonNode node, String name) {
        JsonNode value = node.get(name);
        if (value == null || !value.isObject()) throw new InvalidClaims();
        return value;
    }
    private static JsonNode requiredArray(JsonNode node, String name) {
        JsonNode value = node.get(name);
        if (value == null || !value.isArray()) throw new InvalidClaims();
        return value;
    }
    private static String text(JsonNode value) {
        if (value == null || !value.isTextual()) throw new InvalidClaims();
        return value.textValue();
    }
    private static Set<String> memberNames(JsonNode object) {
        Set<String> names = new HashSet<>();
        object.propertyNames().forEach(names::add);
        return names;
    }
    private static UUID parseUuid(String value) {
        try {
            UUID parsed = UUID.fromString(value);
            if (!canonicalUuid(parsed).equals(value)) throw new InvalidClaims();
            return parsed;
        } catch (RuntimeException invalid) { throw new InvalidClaims(); }
    }
    private static String canonicalUuid(UUID value) { return value.toString().toLowerCase(java.util.Locale.ROOT); }
    private static Instant parseInstant(String value) {
        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}\\.[0-9]{6}Z")) {
            throw new InvalidClaims();
        }
        try {
            Instant parsed = Instant.parse(value);
            if (!formatInstant(parsed).equals(value)) throw new InvalidClaims();
            return parsed;
        } catch (RuntimeException invalid) { throw new InvalidClaims(); }
    }
    private static String formatInstant(Instant value) {
        if (value == null || value.getNano() % 1_000 != 0) throw new InvalidClaims();
        return UTC_MICROS.format(value);
    }
    private static boolean same(JsonNode left, JsonNode right) {
        return left != null && right != null && java.util.Arrays.equals(canonicalValue(left), canonicalValue(right));
    }
    private static byte[] canonicalValue(JsonNode node) {
        StringBuilder out = new StringBuilder();
        appendNode(node, out);
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }
    private static void appendField(String name, JsonNode value, StringBuilder out, boolean first) {
        if (!first) out.append(',');
        appendString(name, out); out.append(':'); appendNode(value, out);
    }
    private static void appendNode(JsonNode node, StringBuilder out) {
        if (node.isObject()) {
            out.append('{');
            List<String> names = new ArrayList<>(); node.propertyNames().forEach(names::add); names.sort(SCALAR_ORDER);
            for (int i = 0; i < names.size(); i++) {
                if (i > 0) out.append(',');
                String name = names.get(i); appendString(name, out); out.append(':'); appendNode(node.get(name), out);
            }
            out.append('}');
        } else if (node.isArray()) {
            out.append('[');
            for (int i = 0; i < node.size(); i++) { if (i > 0) out.append(','); appendNode(node.get(i), out); }
            out.append(']');
        } else if (node.isTextual()) appendString(node.textValue(), out);
        else if (node.isIntegralNumber()) out.append(node.bigIntegerValue());
        else if (node.isBoolean() || node.isNull()) out.append(node.toString());
        else throw new InvalidClaims();
    }
    private static void appendString(String value, StringBuilder out) {
        out.append('"');
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i);
            if (!Character.isValidCodePoint(cp) || (cp >= 0xD800 && cp <= 0xDFFF)) throw new InvalidClaims();
            i += Character.charCount(cp);
            switch (cp) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\t' -> out.append("\\t");
                case '\n' -> out.append("\\n");
                case '\f' -> out.append("\\f");
                case '\r' -> out.append("\\r");
                default -> {
                    if (cp < 0x20) out.append(String.format(java.util.Locale.ROOT, "\\u%04x", cp));
                    else out.appendCodePoint(cp);
                }
            }
        }
        out.append('"');
    }
    private static int compareScalars(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            int ac = a.codePointAt(i), bc = b.codePointAt(j);
            if (ac != bc) return Integer.compare(ac, bc);
            i += Character.charCount(ac); j += Character.charCount(bc);
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }
    private static JsonNode copy(JsonNode node) { return node == null ? null : node.deepCopy(); }

    public static final class InvalidClaims extends IllegalArgumentException {
        public InvalidClaims() { super("Cursor claims are invalid."); }
    }
}
