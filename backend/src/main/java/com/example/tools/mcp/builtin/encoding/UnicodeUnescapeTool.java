package com.example.tools.mcp.builtin.encoding;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;

/** Decode \\uXXXX sequences back to characters. */
public final class UnicodeUnescapeTool extends AbstractToolPlugin {

    public UnicodeUnescapeTool() {
        super(
                "unicode_unescape",
                "Decode \\\\uXXXX escape sequences back to characters.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input");
        StringBuilder out = new StringBuilder(input.length());
        int index = 0;
        while (index < input.length()) {
            char ch = input.charAt(index);
            if (ch == '\\' && index + 1 < input.length() && input.charAt(index + 1) == 'u' && index + 5 < input.length()) {
                String hex = input.substring(index + 2, index + 6);
                try {
                    int value = Integer.parseInt(hex, 16);
                    out.append((char) value);
                    index += 6;
                    continue;
                } catch (NumberFormatException ex) {
                    // fall through and treat as literal
                }
            }
            out.append(ch);
            index++;
        }
        return out.toString();
    }
}
