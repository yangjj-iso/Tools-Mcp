package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.optionalBoolean;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;

/** Escape HTML special characters. */
public final class HtmlEscapeTool extends AbstractToolPlugin {

    public HtmlEscapeTool() {
        super(
                "html_escape",
                "Escape &, <, >, \" and ' so the text is safe inside HTML.",
                schema(
                        requiredString("input"),
                        optionalBoolean("escapeQuotes")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        boolean escapeQuotes = optionalBooleanValue(arguments, "escapeQuotes", true);
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append(escapeQuotes ? "&quot;" : '"');
                case '\'' -> sb.append(escapeQuotes ? "&#39;" : '\'');
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
