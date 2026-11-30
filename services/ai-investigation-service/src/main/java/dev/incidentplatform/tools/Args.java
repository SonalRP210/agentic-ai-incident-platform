package dev.incidentplatform.tools;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;

import tools.jackson.databind.JsonNode;

/** Small helpers for hand-written argument checks (mirrors the JSON Schema we send to the model). */
final class Args {

    private Args() {
    }

    static void onlyKnownProperties(JsonNode args, Set<String> allowed, List<String> problems) {
        for (String name : args.propertyNames()) {
            if (!allowed.contains(name)) {
                problems.add("unexpected argument '" + name + "'");
            }
        }
    }

    static String requiredString(JsonNode args, String name, List<String> problems) {
        JsonNode v = args.get(name);
        if (v == null || !v.isString() || v.stringValue().isBlank()) {
            problems.add("'" + name + "' is required and must be a non-empty string");
            return null;
        }
        return v.stringValue();
    }

    static Instant requiredInstant(JsonNode args, String name, List<String> problems) {
        String s = requiredString(args, name, problems);
        if (s == null) {
            return null;
        }
        try {
            return Instant.parse(s);
        } catch (DateTimeParseException e) {
            problems.add("'" + name + "' must be an ISO-8601 UTC timestamp");
            return null;
        }
    }
}
