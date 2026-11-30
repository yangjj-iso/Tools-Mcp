package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.IDN;

/** Decode an ASCII Punycode domain back to its Unicode form. */
public final class IdnDecodeTool extends AbstractToolPlugin {

    public IdnDecodeTool() {
        super(
                "idn_decode",
                "Decode an ASCII Punycode (xn--...) domain back to its Unicode form.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input");
        try {
            return IDN.toUnicode(input);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("invalid Punycode input: " + ex.getMessage(), ex);
        }
    }
}
