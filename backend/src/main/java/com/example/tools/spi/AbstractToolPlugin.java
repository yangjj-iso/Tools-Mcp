package com.example.tools.spi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;

/**
 * Convenience base class for {@link ToolPlugin} implementations. Encapsulates the
 * boilerplate of holding the {@link ToolSpec} and provides helpers for argument
 * parsing so concrete plugins can focus on their own logic.
 */
public abstract class AbstractToolPlugin implements ToolPlugin {

    private final ToolSpec spec;

    protected AbstractToolPlugin(String name, String description, ObjectNode inputSchema) {
        this.spec = new ToolSpec(name, description, inputSchema);
    }

    @Override
    public final ToolSpec spec() {
        return spec;
    }

    protected static JsonNode required(JsonNode args, String name) {
        JsonNode value = args.get(name);
        if (value == null || value.isNull()) {
            throw new IllegalArgumentException("Missing required argument: " + name);
        }
        return value;
    }

    protected static String requiredText(JsonNode args, String name) {
        String value = required(args, name).asText();
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required argument: " + name);
        }
        return value;
    }

    protected static String optionalText(JsonNode args, String name, String fallback) {
        JsonNode value = args.get(name);
        return value == null || value.isNull() || value.asText().isBlank() ? fallback : value.asText();
    }

    protected static int optionalInt(JsonNode args, String name, int fallback) {
        JsonNode value = args.get(name);
        return value == null || value.isNull() ? fallback : value.asInt();
    }

    protected static long optionalLong(JsonNode args, String name, long fallback) {
        JsonNode value = args.get(name);
        return value == null || value.isNull() ? fallback : value.asLong();
    }

    protected static boolean optionalBooleanValue(JsonNode args, String name, boolean fallback) {
        JsonNode value = args.get(name);
        return value == null || value.isNull() ? fallback : value.asBoolean();
    }

    protected static List<String> optionalStringList(JsonNode args, String name) {
        JsonNode value = args.get(name);
        if (value == null || value.isNull() || value.isMissingNode()) {
            return List.of();
        }
        List<String> list = new ArrayList<>();
        if (value.isArray()) {
            value.forEach(item -> {
                if (item != null && !item.isNull()) {
                    list.add(item.asText());
                }
            });
        } else {
            list.add(value.asText());
        }
        return list;
    }

    protected static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    protected static JsonNode parseJson(ToolContext context, String input) {
        try {
            return context.objectMapper().readTree(input);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid JSON: " + ex.getMessage(), ex);
        }
    }

    protected static String pretty(ToolContext context, Object value) {
        return context.pretty(value);
    }
}
