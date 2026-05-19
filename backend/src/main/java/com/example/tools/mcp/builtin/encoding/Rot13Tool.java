package com.example.tools.mcp.builtin.encoding;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;

/** Apply ROT13 transformation to ASCII letters. */
public final class Rot13Tool extends AbstractToolPlugin {

    public Rot13Tool() {
        super("rot13", "Apply ROT13 to ASCII letters; other characters unchanged.", schema(requiredString("input")));
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input");
        StringBuilder out = new StringBuilder(input.length());
        for (int index = 0; index < input.length(); index++) {
            char ch = input.charAt(index);
            if (ch >= 'A' && ch <= 'Z') {
                out.append((char) ('A' + (ch - 'A' + 13) % 26));
            } else if (ch >= 'a' && ch <= 'z') {
                out.append((char) ('a' + (ch - 'a' + 13) % 26));
            } else {
                out.append(ch);
            }
        }
        return out.toString();
    }
}
