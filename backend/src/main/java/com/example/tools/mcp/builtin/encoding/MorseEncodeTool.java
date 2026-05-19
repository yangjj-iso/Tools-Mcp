package com.example.tools.mcp.builtin.encoding;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Locale;

/** Encode ASCII letters/digits into international Morse code. */
public final class MorseEncodeTool extends AbstractToolPlugin {

    public MorseEncodeTool() {
        super("morse_encode", "Encode ASCII text into international Morse code.", schema(requiredString("input")));
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input").toUpperCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        boolean firstToken = true;
        for (int index = 0; index < input.length(); index++) {
            char ch = input.charAt(index);
            if (ch == ' ') {
                if (!firstToken && !out.toString().endsWith(" / ")) {
                    out.append(" / ");
                }
                continue;
            }
            String code = MorseTable.toMorse(ch);
            if (code == null) {
                continue;
            }
            if (!firstToken && !out.toString().endsWith(" / ")) {
                out.append(' ');
            }
            out.append(code);
            firstToken = false;
        }
        return out.toString().trim();
    }
}
