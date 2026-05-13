package com.example.tools.spi;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Objects;

public final class ToolContext {

    private final ObjectMapper objectMapper;

    public ToolContext(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    }

    public ObjectMapper objectMapper() {
        return objectMapper;
    }

    public String pretty(Object value) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Serialization failed: " + ex.getMessage(), ex);
        }
    }
}
