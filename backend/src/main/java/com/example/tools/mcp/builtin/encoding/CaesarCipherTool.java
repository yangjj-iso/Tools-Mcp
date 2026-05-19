package com.example.tools.mcp.builtin.encoding;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;

/** Apply a Caesar cipher with a configurable shift. */
public final class CaesarCipherTool extends AbstractToolPlugin {

    public CaesarCipherTool() {
        super(
                "caesar_cipher",
                "Apply a Caesar cipher to ASCII letters. Shift defaults to 3.",
                schema(requiredString("input"), optionalInteger("shift"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input");
        int shift = ((optionalInt(arguments, "shift", 3)) % 26 + 26) % 26;
        StringBuilder out = new StringBuilder(input.length());
        for (int index = 0; index < input.length(); index++) {
            char ch = input.charAt(index);
            if (ch >= 'A' && ch <= 'Z') {
                out.append((char) ('A' + (ch - 'A' + shift) % 26));
            } else if (ch >= 'a' && ch <= 'z') {
                out.append((char) ('a' + (ch - 'a' + shift) % 26));
            } else {
                out.append(ch);
            }
        }
        return out.toString();
    }
}
