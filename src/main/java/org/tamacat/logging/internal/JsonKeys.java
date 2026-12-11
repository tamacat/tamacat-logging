package org.tamacat.logging.internal;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Output key names of the JSON layouts. Every field defaults to its ECS name and can be renamed,
 * e.g. {@code log.level} to {@code level}, for compatibility with existing log consumers.
 *
 * <p>Names are restricted to {@link #isValidName(String) a safe character set}, so they never
 * need escaping, and the resolved names are kept unique so no output line has duplicate keys.
 */
public final class JsonKeys {

    /** Renamable fields (ECS names) of the application and access JSON layouts. */
    public static final Set<String> FIELDS = Set.of(
            "@timestamp", "log.level", "message", "ecs.version", "event.dataset", "log.logger",
            "process.thread.name", "service.name", "service.version", "service.environment", "labels",
            "error.type", "error.message", "error.stack_trace",
            "source.address", "user.name", "http.request.method", "url.original", "http.version",
            "http.response.status_code", "http.response.body.bytes", "http.request.referrer",
            "user_agent.original", "event.duration", "http.request.id");

    static final int MAX_NAME = 64;

    private static final JsonKeys DEFAULT = new JsonKeys(Map.of());

    private final Map<String, String> names;

    private JsonKeys(Map<String, String> overrides) {
        Map<String, String> m = new HashMap<>();
        for (String f : FIELDS) {
            m.put(f, overrides.getOrDefault(f, f));
        }
        names = Map.copyOf(m);
    }

    public static JsonKeys defaults() {
        return DEFAULT;
    }

    /**
     * @param overrides ECS field name to output name; validate with {@link #check(Map, String, String)}
     */
    public static JsonKeys of(Map<String, String> overrides) {
        return overrides.isEmpty() ? DEFAULT : new JsonKeys(overrides);
    }

    /** Output name of an ECS field. */
    public String name(String field) {
        String n = names.get(field);
        if (n == null) {
            throw new IllegalArgumentException("unknown JSON field");
        }
        return n;
    }

    /**
     * Validates renaming {@code field} to {@code name} on top of {@code overrides}.
     *
     * @throws IllegalArgumentException if the field is unknown, the name is invalid, or the name
     *                                  would collide with another field's output name
     */
    public static void check(Map<String, String> overrides, String field, String name) {
        if (field == null || !FIELDS.contains(field)) {
            throw new IllegalArgumentException("unknown JSON field");
        }
        if (!isValidName(name)) {
            throw new IllegalArgumentException("invalid JSON key name");
        }
        for (String other : FIELDS) {
            if (!other.equals(field) && overrides.getOrDefault(other, other).equals(name)) {
                throw new IllegalArgumentException("JSON key name already used by " + other);
            }
        }
    }

    /** {@code [A-Za-z0-9_@$.-]{1,64}} */
    public static boolean isValidName(String n) {
        if (n == null || n.isEmpty() || n.length() > MAX_NAME) {
            return false;
        }
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '@' || c == '$' || c == '.' || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }
}
