package com.example.tools.mcp.builtin.encoding;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;

/** Encode UTF-8 text as RFC 4648 Base32. */
public final class Base32EncodeTool extends AbstractToolPlugin {

    public Base32EncodeTool() {
        super("base32_encode", "Encode UTF-8 text as Base32 (RFC 4648).", schema(requiredString("input")));
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        return Base32.encode(requiredText(arguments, "input").getBytes(StandardCharsets.UTF_8));
    }
}
