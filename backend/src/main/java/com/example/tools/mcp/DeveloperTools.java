package com.example.tools.mcp;

import com.example.tools.spi.ToolContext;
import com.example.tools.spi.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;

public class DeveloperTools {

    private final ToolContext context;
    private final ToolRegistry registry;

    public DeveloperTools(ObjectMapper objectMapper) {
        this.context = new ToolContext(objectMapper);
        this.registry = ToolRegistry.withBuiltinTools(objectMapper);
    }

    public List<ToolSpec> specs() {
        return registry.specs();
    }

    public String call(String name, JsonNode arguments) {
        try {
            return registry.call(name, arguments, context);
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }
    }
}
