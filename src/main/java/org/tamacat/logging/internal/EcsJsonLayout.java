package org.tamacat.logging.internal;

import java.util.List;
import java.util.Map;

/**
 * ECS-compatible JSON Lines layout (dotted flat keys, fixed field order).
 *
 * <p>All caller-supplied key/value data (MDC and SLF4J key-values) is confined to the
 * {@code labels} object, so it can never override or duplicate reserved top-level fields such
 * as {@code log.level} or {@code @timestamp}. Output key names default to the ECS names and can be
 * renamed through {@link JsonKeys}.
 */
public final class EcsJsonLayout implements Layout {

    public static final String ECS_VERSION = "8.11";

    private final ThrowableRenderer renderer;
    private final String serviceName;
    private final String serviceVersion;
    private final String serviceEnvironment;
    private final boolean asciiOnly;
    private final JsonKeys keys;
    private final String kTimestamp;
    private final String kLevel;
    private final String kMessage;
    private final String kEcsVersion;
    private final String kDataset;
    private final String kLogger;
    private final String kThread;
    private final String kLabels;
    private final String kErrorType;
    private final String kErrorMessage;
    private final String kStackTrace;

    public EcsJsonLayout(ThrowableRenderer renderer, String serviceName, String serviceVersion,
                         String serviceEnvironment, boolean asciiOnly) {
        this(renderer, serviceName, serviceVersion, serviceEnvironment, asciiOnly, JsonKeys.defaults());
    }

    public EcsJsonLayout(ThrowableRenderer renderer, String serviceName, String serviceVersion,
                         String serviceEnvironment, boolean asciiOnly, JsonKeys keys) {
        this.renderer = renderer;
        this.serviceName = serviceName;
        this.serviceVersion = serviceVersion;
        this.serviceEnvironment = serviceEnvironment;
        this.asciiOnly = asciiOnly;
        this.keys = keys;
        kTimestamp = keys.name("@timestamp");
        kLevel = keys.name("log.level");
        kMessage = keys.name("message");
        kEcsVersion = keys.name("ecs.version");
        kDataset = keys.name("event.dataset");
        kLogger = keys.name("log.logger");
        kThread = keys.name("process.thread.name");
        kLabels = keys.name("labels");
        kErrorType = keys.name("error.type");
        kErrorMessage = keys.name("error.message");
        kStackTrace = keys.name("error.stack_trace");
    }

    /** Output key name of an ECS field. */
    String key(String field) {
        return keys.name(field);
    }

    @Override
    public void format(LogEvent e, StringBuilder out) {
        out.append("{\"").append(kTimestamp).append("\":\"").append(Timestamps.iso(e.timestamp())).append('"');
        raw(out, kLevel, e.level().name());
        field(out, kMessage, e.message());
        raw(out, kEcsVersion, ECS_VERSION);
        raw(out, kDataset, "app");
        field(out, kLogger, e.loggerName());
        field(out, kThread, e.threadName());
        appendService(out);
        Map<String, String> labels = e.labels();
        if (!labels.isEmpty()) {
            out.append(",\"").append(kLabels).append("\":{");
            boolean first = true;
            for (Map.Entry<String, String> en : labels.entrySet()) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                JsonEscaper.quote(en.getKey(), out, asciiOnly);
                out.append(':');
                JsonEscaper.quote(en.getValue(), out, asciiOnly);
            }
            out.append('}');
        }
        Throwable t = e.thrown();
        if (t != null) {
            field(out, kErrorType, t.getClass().getName());
            String msg = renderer.message(t);
            if (msg != null) {
                field(out, kErrorMessage, msg);
            }
            List<ThrowableRenderer.Line> lines = renderer.render(t);
            StringBuilder st = new StringBuilder(lines.size() * 64);
            for (ThrowableRenderer.Line line : lines) {
                if (!st.isEmpty()) {
                    st.append('\n');
                }
                st.repeat('\t', line.indent()).append(line.text());
            }
            field(out, kStackTrace, st);
        }
        out.append("}\n");
    }

    /** Writes the static {@code service.*} fields. Shared with the access log layout. */
    void appendService(StringBuilder out) {
        if (serviceName != null) {
            field(out, key("service.name"), serviceName);
        }
        if (serviceVersion != null) {
            field(out, key("service.version"), serviceVersion);
        }
        if (serviceEnvironment != null) {
            field(out, key("service.environment"), serviceEnvironment);
        }
    }

    /** Writes a field whose value is a trusted constant that needs no escaping. */
    static void raw(StringBuilder out, String name, String value) {
        out.append(",\"").append(name).append("\":\"").append(value).append('"');
    }

    /** {@code name} must be a {@link JsonKeys} output name (never needs escaping). */
    void field(StringBuilder out, String name, CharSequence value) {
        out.append(",\"").append(name).append("\":");
        JsonEscaper.quote(value == null ? "" : value, out, asciiOnly);
    }
}
