package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.text.Normalizer;
import java.util.Locale;

/** Generate URL-safe slugs from arbitrary text. */
public final class SlugMakeTool extends AbstractToolPlugin {

    public SlugMakeTool() {
        super(
                "slug_make",
                "Produce a URL-safe slug from arbitrary text. NFKD-normalizes accents and lowercases by default.",
                schema(
                        requiredString("input"),
                        optionalString("separator"),
                        optionalInteger("maxLength")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        String separator = optionalText(arguments, "separator", "-");
        int maxLength = clamp(optionalInt(arguments, "maxLength", 96), 1, 1024);

        String normalized = Normalizer.normalize(input, Normalizer.Form.NFKD);
        StringBuilder sb = new StringBuilder();
        boolean lastSep = true;
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK) {
                continue;
            }
            char lower = Character.toLowerCase(c);
            if ((lower >= 'a' && lower <= 'z') || (lower >= '0' && lower <= '9')) {
                sb.append(lower);
                lastSep = false;
            } else if (!lastSep) {
                sb.append(separator);
                lastSep = true;
            }
        }
        String slug = sb.toString();
        if (slug.endsWith(separator)) {
            slug = slug.substring(0, slug.length() - separator.length());
        }
        if (slug.length() > maxLength) {
            slug = slug.substring(0, maxLength);
            if (slug.endsWith(separator)) {
                slug = slug.substring(0, slug.length() - separator.length());
            }
        }
        return slug.toLowerCase(Locale.ROOT);
    }
}
