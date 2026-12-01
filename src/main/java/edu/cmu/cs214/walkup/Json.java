package edu.cmu.cs214.walkup;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Just enough JSON for this API: quoting on the way out, and field lookup on
 * the way in. Request bodies here are flat objects of strings and whole
 * numbers, so a full parser would be more machinery than the shape needs.
 */
final class Json {

    private Json() {
    }

    /** Renders {@code value} as a quoted JSON string. */
    static String quote(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    /** Reads a string field from a flat JSON object, if it is there. */
    static Optional<String> stringField(String body, String name) {
        Matcher m = Pattern.compile(
                "\"" + Pattern.quote(name) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(body);
        if (!m.find()) {
            return Optional.empty();
        }
        return Optional.of(m.group(1).replace("\\\"", "\"").replace("\\\\", "\\"));
    }

    /** Reads a whole-number field from a flat JSON object, if it is there. */
    static OptionalInt intField(String body, String name) {
        Matcher m = Pattern.compile(
                "\"" + Pattern.quote(name) + "\"\\s*:\\s*(-?\\d+)").matcher(body);
        if (!m.find()) {
            return OptionalInt.empty();
        }
        try {
            return OptionalInt.of(Integer.parseInt(m.group(1)));
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }
}
