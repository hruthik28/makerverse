package com.makerverse.platform.projects;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Canonical byte and fingerprint implementation for the approved Paper schema-1 envelope. */
public final class PaperCanonicalizer {
    private static final ObjectMapper RAW_INPUT_MAPPER = new ObjectMapper(JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());
    private static final Set<String> ENVELOPE_FIELDS = Set.of(
            "catalogueVersion", "configuration", "derivationVersion", "profileSnapshots",
            "studio", "studioSchemaVersion", "template");
    private static final Comparator<String> SCALAR_ORDER = PaperCanonicalizer::compareScalars;

    private PaperCanonicalizer() { }

    /** Decodes raw JSON bytes before DTO coercion, rejecting duplicate decoded keys and invalid UTF-8. */
    public static JsonNode decodeRawJson(byte[] rawJson) {
        if (rawJson == null) throw invalid("Raw JSON input is required");
        try {
            JsonNode decoded = RAW_INPUT_MAPPER.readTree(rawJson);
            if (decoded == null || !decoded.isObject()) throw invalid("Raw JSON input must be an object");
            return decoded;
        } catch (RuntimeException malformed) {
            if (malformed instanceof IllegalArgumentException invalidInput) throw invalidInput;
            throw invalid("Malformed or invalid UTF-8 JSON input");
        }
    }

    /** Builds the server-owned fingerprint envelope from validated Paper wire input and resolved pins. */
    public static Result canonicalizeWireDraft(JsonNode wireConfiguration, String derivationVersion,
                                               JsonNode profileSnapshots, JsonNode template) {
        if (wireConfiguration == null || !wireConfiguration.isObject()
                || !"PAPER".equals(wireConfiguration.path("studio").asText())) {
            throw invalid("Wire configuration must have studio PAPER");
        }
        if (profileSnapshots == null || !profileSnapshots.isArray()) {
            throw invalid("Resolved profile snapshots must be an array");
        }
        ObjectNode configuration = (ObjectNode) wireConfiguration.deepCopy();
        configuration.remove("studio");
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode envelope = mapper.createObjectNode();
        envelope.putNull("catalogueVersion");
        envelope.set("configuration", configuration);
        envelope.put("derivationVersion", derivationVersion);
        envelope.set("profileSnapshots", profileSnapshots.deepCopy());
        envelope.put("studio", "PAPER");
        envelope.put("studioSchemaVersion", 1);
        envelope.set("template", template == null ? mapper.nullNode() : template.deepCopy());
        return canonicalize(envelope);
    }

    public static Result canonicalize(JsonNode envelope) {
        validateEnvelope(envelope);
        StringBuilder json = new StringBuilder(256);
        append(envelope, List.of(), json);
        byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return new Result(json.toString(), digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", impossible);
        }
    }

    /** Canonical UTF-8 JSON for bounded protocol identity bodies; never used for configuration fingerprints. */
    public static String canonicalizeRequestBody(JsonNode body) {
        if (body == null || !body.isObject()) throw invalid("Request digest body must be an object");
        StringBuilder json = new StringBuilder(128);
        append(body, List.of(), json);
        return json.toString();
    }

    private static void validateEnvelope(JsonNode envelope) {
        if (envelope == null || !envelope.isObject()) throw invalid("Envelope must be an object");
        Set<String> fields = new HashSet<>();
        envelope.propertyNames().forEach(fields::add);
        if (!fields.equals(ENVELOPE_FIELDS)) throw invalid("Envelope must contain exactly the canonical fields");
        if (!"PAPER".equals(envelope.path("studio").asText())) throw invalid("Paper canonicalizer accepts only PAPER");
        if (!envelope.path("catalogueVersion").isNull()) throw invalid("Paper catalogueVersion must be null");
        if (!envelope.path("configuration").isObject()) throw invalid("Paper configuration must be an object");
        if (envelope.path("configuration").has("studio")) {
            throw invalid("Canonical configuration must not repeat the studio discriminator");
        }
        JsonNode schema = envelope.path("studioSchemaVersion");
        if (!schema.isIntegralNumber() || schema.longValue() < 1 || schema.longValue() > Integer.MAX_VALUE) {
            throw invalid("studioSchemaVersion must be a positive 32-bit integer");
        }
        if (!envelope.path("derivationVersion").isTextual() || envelope.path("derivationVersion").asText().isBlank()) {
            throw invalid("derivationVersion must be a nonempty string");
        }
        if (!envelope.path("profileSnapshots").isArray()) throw invalid("profileSnapshots must be an array");
        JsonNode template = envelope.path("template");
        if (!template.isNull() && !template.isObject()) throw invalid("template must be an object or null");
    }

    private static void append(JsonNode node, List<String> path, StringBuilder out) {
        if (node.isObject()) {
            out.append('{');
            List<String> names = new ArrayList<>();
            node.propertyNames().forEach(names::add);
            names.sort(SCALAR_ORDER);
            boolean first = true;
            for (String name : names) {
                if (!first) out.append(',');
                first = false;
                appendString(name, out);
                out.append(':');
                append(node.get(name), childPath(path, name), out);
            }
            out.append('}');
        } else if (node.isArray()) {
            List<JsonNode> values = new ArrayList<>();
            node.forEach(values::add);
            if (isProfileSnapshots(path)) values.sort(Comparator.comparing(PaperCanonicalizer::profileKind, SCALAR_ORDER));
            if (isOrientations(path)) values.sort(Comparator.comparing(JsonNode::asText, SCALAR_ORDER));
            out.append('[');
            for (int i = 0; i < values.size(); i++) {
                if (i > 0) out.append(',');
                append(values.get(i), childPath(path, Integer.toString(i)), out);
            }
            out.append(']');
        } else if (node.isTextual()) {
            String text = node.asText();
            if (isPaperDecimal(path)) text = canonicalDecimal(text);
            appendString(text, out);
        } else if (node.isIntegralNumber()) {
            out.append(node.bigIntegerValue().toString());
        } else if (node.isFloatingPointNumber()) {
            throw invalid("Floating-point JSON numbers are not permitted in canonical snapshots");
        } else if (node.isBoolean() || node.isNull()) {
            out.append(node.toString());
        } else {
            throw invalid("Unsupported JSON value in canonical snapshot");
        }
    }

    private static boolean isProfileSnapshots(List<String> path) {
        return path.size() == 1 && path.getFirst().equals("profileSnapshots");
    }

    private static String profileKind(JsonNode node) {
        return node.path("kind").asText();
    }

    private static boolean isOrientations(List<String> path) {
        return path.size() >= 3 && path.get(path.size() - 1).equals("orientations");
    }

    private static boolean isPaperDecimal(List<String> path) {
        if (path.contains("dimensions") && path.contains("parameters")) return true;
        String field = path.isEmpty() ? "" : path.getLast();
        if (Set.of("gsm", "width", "height", "edge", "depth", "length", "baseWidth", "baseDepth",
                "side", "altitude", "thickness", "left", "right", "top", "bottom", "dx", "dy",
                "rotationDegrees").contains(field)) {
            return path.contains("configuration") || path.contains("profileSnapshots");
        }
        return false;
    }

    private static String canonicalDecimal(String value) {
        if (!value.matches("-?[0-9]+(\\.[0-9]+)?")) throw invalid("Decimal string has invalid syntax");
        BigDecimal decimal = new BigDecimal(value);
        if (decimal.signum() == 0) return "0";
        return decimal.stripTrailingZeros().toPlainString();
    }

    private static int compareScalars(String left, String right) {
        int i = 0, j = 0;
        while (i < left.length() && j < right.length()) {
            int a = left.codePointAt(i), b = right.codePointAt(j);
            if (a != b) return Integer.compare(a, b);
            i += Character.charCount(a);
            j += Character.charCount(b);
        }
        return Integer.compare(left.length() - i, right.length() - j);
    }

    private static List<String> childPath(List<String> path, String segment) {
        List<String> result = new ArrayList<>(path);
        result.add(segment);
        return result;
    }

    private static void appendString(String value, StringBuilder out) {
        out.append('"');
        for (int i = 0; i < value.length();) {
            char ch = value.charAt(i);
            if (Character.isHighSurrogate(ch)) {
                if (i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1))) {
                    throw invalid("Unpaired UTF-16 surrogate");
                }
                out.append(ch).append(value.charAt(i + 1));
                i += 2;
                continue;
            }
            if (Character.isLowSurrogate(ch)) throw invalid("Unpaired UTF-16 surrogate");
            switch (ch) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\t' -> out.append("\\t");
                case '\n' -> out.append("\\n");
                case '\f' -> out.append("\\f");
                case '\r' -> out.append("\\r");
                default -> {
                    if (ch == 0) throw invalid("U+0000 is not permitted in schema 1 text");
                    if (ch < 0x20) out.append(String.format("\\u%04x", (int) ch));
                    else out.append(ch);
                }
            }
            i++;
        }
        out.append('"');
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }

    public record Result(String canonicalJson, byte[] sha256) {
        public Result {
            sha256 = sha256.clone();
        }

        @Override
        public byte[] sha256() {
            return sha256.clone();
        }

        public String fingerprint() {
            return "sha256:" + java.util.HexFormat.of().formatHex(sha256);
        }
    }
}
