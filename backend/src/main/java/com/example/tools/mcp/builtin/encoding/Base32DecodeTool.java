package com.example.tools.mcp.builtin.encoding;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;

/** Decode RFC 4648 Base32 into UTF-8 text. */
public final class Base32DecodeTool extends AbstractToolPlugin {

    public Base32DecodeTool() {
        super("base32_decode", "Decode Base32 (RFC 4648) into UTF-8 text.", schema(requiredString("input")));
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        return new String(Base32.decode(requiredText(arguments, "input")), StandardCharsets.UTF_8);
    }
}
