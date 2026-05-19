package com.example.tools.mcp.builtin.encoding;

import static com.example.tools.spi.ToolSchemas.optionalBoolean;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;

/** Escape characters in input as \\uXXXX sequences. */
public final class UnicodeEscapeTool extends AbstractToolPlugin {

    public UnicodeEscapeTool() {
        super(
                "unicode_escape",
                "Escape non-ASCII (or all) characters as \\\\uXXXX sequences.",
                schema(requiredString("input"), optionalBoolean("onlyNonAscii"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input");
        boolean onlyNonAscii = optionalBooleanValue(arguments, "onlyNonAscii", true);
        StringBuilder out = new StringBuilder(input.length() * 2);
        for (int index = 0; index < input.length(); index++) {
            char ch = input.charAt(index);
            if (onlyNonAscii && ch < 128 && ch != '\\') {
                out.append(ch);
            } else {
                out.append(String.format("\\u%04x", (int) ch));
            }
        }
        return out.toString();
    }
}
