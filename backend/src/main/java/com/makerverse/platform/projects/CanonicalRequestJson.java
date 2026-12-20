package com.makerverse.platform.projects;

import tools.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.Comparator;

/** Studio-independent compact JSON for bounded mutation identity envelopes. */
public final class CanonicalRequestJson {
    private CanonicalRequestJson() { }

    public static String encode(JsonNode node) {
        StringBuilder out = new StringBuilder();
        append(node, out);
        return out.toString();
    }

    private static void append(JsonNode node, StringBuilder out) {
        if (node.isObject()) {
            var keys = new ArrayList<String>();
            node.propertyNames().forEach(keys::add);
            keys.sort(CanonicalRequestJson::compare);
            out.append('{');
            for (int i = 0; i < keys.size(); i++) {
                if (i > 0) out.append(',');
                string(keys.get(i), out);
                out.append(':');
                append(node.get(keys.get(i)), out);
            }
            out.append('}');
        } else if (node.isArray()) {
            out.append('[');
            int i = 0;
            for (JsonNode item : node) { if (i++ > 0) out.append(','); append(item, out); }
            out.append(']');
        } else if (node.isTextual()) string(node.asText(), out);
        else if (node.isIntegralNumber()) out.append(node.bigIntegerValue());
        else if (node.isBoolean() || node.isNull()) out.append(node.toString());
        else throw new IllegalArgumentException("Unsupported canonical request value");
    }

    private static int compare(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            int x = a.codePointAt(i), y = b.codePointAt(j);
            if (x != y) return Integer.compare(x, y);
            i += Character.charCount(x); j += Character.charCount(y);
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }

    private static void string(String value, StringBuilder out) {
        out.append('"');
        for (int i = 0; i < value.length();) {
            int c = value.codePointAt(i);
            if (c == 0 || c >= 0xd800 && c <= 0xdfff) throw new IllegalArgumentException("Invalid Unicode scalar");
            i += Character.charCount(c);
            if (c == 34 || c == 92) out.append((char) 92).appendCodePoint(c);
            else if (c == 8) out.append((char) 92).append('b');
            else if (c == 9) out.append((char) 92).append('t');
            else if (c == 10) out.append((char) 92).append('n');
            else if (c == 12) out.append((char) 92).append('f');
            else if (c == 13) out.append((char) 92).append('r');
            else if (c < 32) out.append((char) 92).append(String.format(java.util.Locale.ROOT, "u%04x", c));
            else out.appendCodePoint(c);
        }
        out.append('"');
    }
}
