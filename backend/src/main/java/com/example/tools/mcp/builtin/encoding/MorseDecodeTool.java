package com.example.tools.mcp.builtin.encoding;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;

/** Decode international Morse code into ASCII text. */
public final class MorseDecodeTool extends AbstractToolPlugin {

    public MorseDecodeTool() {
        super("morse_decode", "Decode Morse code (dot/dash separated by spaces, words separated by '/').",
                schema(requiredString("input")));
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input").trim();
        StringBuilder out = new StringBuilder();
        String[] words = input.split("\\s*/\\s*");
        for (int wordIndex = 0; wordIndex < words.length; wordIndex++) {
            if (wordIndex > 0) {
                out.append(' ');
            }
            String[] letters = words[wordIndex].trim().split("\\s+");
            for (String letter : letters) {
                Character ch = MorseTable.fromMorse(letter);
                if (ch != null) {
                    out.append(ch);
                }
            }
        }
        return out.toString();
    }
}
