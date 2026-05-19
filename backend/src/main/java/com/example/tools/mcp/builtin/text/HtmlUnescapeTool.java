package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;

/** Decode common HTML entities back to characters. */
public final class HtmlUnescapeTool extends AbstractToolPlugin {

    private static final Map<String, String> NAMED = Map.ofEntries(
            Map.entry("amp", "&"),
            Map.entry("lt", "<"),
            Map.entry("gt", ">"),
            Map.entry("quot", "\""),
            Map.entry("apos", "'"),
            Map.entry("nbsp", "\u00A0"),
            Map.entry("copy", "\u00A9"),
            Map.entry("reg", "\u00AE"),
            Map.entry("trade", "\u2122"),
            Map.entry("hellip", "\u2026"),
            Map.entry("mdash", "\u2014"),
            Map.entry("ndash", "\u2013"),
            Map.entry("lsquo", "\u2018"),
            Map.entry("rsquo", "\u2019"),
            Map.entry("ldquo", "\u201C"),
            Map.entry("rdquo", "\u201D"),
            Map.entry("middot", "\u00B7"),
            Map.entry("euro", "\u20AC"),
            Map.entry("pound", "\u00A3"),
            Map.entry("yen", "\u00A5"),
            Map.entry("sect", "\u00A7")
    );

    public HtmlUnescapeTool() {
        super(
                "html_unescape",
                "Decode common HTML entities (&amp;, &#39;, &#x2014; etc.) back to characters.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        StringBuilder sb = new StringBuilder(input.length());
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (c != '&') {
                sb.append(c);
                i++;
                continue;
            }
            int semi = input.indexOf(';', i + 1);
            if (semi < 0 || semi - i > 10) {
                sb.append(c);
                i++;
                continue;
            }
            String entity = input.substring(i + 1, semi);
            String replacement = decode(entity);
            if (replacement != null) {
                sb.append(replacement);
                i = semi + 1;
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString();
    }

    private static String decode(String entity) {
        if (entity.startsWith("#")) {
            try {
                int code;
                if (entity.length() > 1 && (entity.charAt(1) == 'x' || entity.charAt(1) == 'X')) {
                    code = Integer.parseInt(entity.substring(2), 16);
                } else {
                    code = Integer.parseInt(entity.substring(1));
                }
                if (code < 0 || code > Character.MAX_CODE_POINT) {
                    return null;
                }
                return new String(Character.toChars(code));
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return NAMED.get(entity);
    }
}
