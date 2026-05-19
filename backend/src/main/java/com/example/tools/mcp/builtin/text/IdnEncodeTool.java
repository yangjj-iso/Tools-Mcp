package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.IDN;

/** Encode a Unicode domain to ASCII Punycode (xn--…). */
public final class IdnEncodeTool extends AbstractToolPlugin {

    public IdnEncodeTool() {
        super(
                "idn_encode",
                "Encode a Unicode internationalised domain to its ASCII Punycode (xn--...) form.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input");
        try {
            return IDN.toASCII(input);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("invalid IDN input: " + ex.getMessage(), ex);
        }
    }
}
