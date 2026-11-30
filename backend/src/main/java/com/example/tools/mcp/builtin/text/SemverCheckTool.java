package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigInteger;
import java.util.regex.Matcher;

/** Validate and parse a SemVer 2.0.0 version string. */
public final class SemverCheckTool extends AbstractToolPlugin {

    public SemverCheckTool() {
        super(
                "semver_check",
                "Parse a SemVer 2.0.0 string and report whether it is valid plus its components.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input").trim();
        Matcher m = Semver.PATTERN.matcher(input);
        ObjectNode out = context.objectMapper().createObjectNode();
        out.put("input", input);
        if (!m.matches()) {
            out.put("valid", false);
            return pretty(context, out);
        }
        out.put("valid", true);
        out.put("major", new BigInteger(m.group("major")));
        out.put("minor", new BigInteger(m.group("minor")));
        out.put("patch", new BigInteger(m.group("patch")));
        String pre = m.group("prerelease");
        String build = m.group("buildmetadata");
        if (pre != null) {
            out.put("prerelease", pre);
        }
        if (build != null) {
            out.put("buildMetadata", build);
        }
        out.put("stable", pre == null);
        return pretty(context, out);
    }
}
