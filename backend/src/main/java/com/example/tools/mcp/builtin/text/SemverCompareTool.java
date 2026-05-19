package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Compare two SemVer strings; returns -1, 0, or 1 like Comparator.compare. */
public final class SemverCompareTool extends AbstractToolPlugin {

    public SemverCompareTool() {
        super(
                "semver_compare",
                "Compare two SemVer 2.0.0 versions and return -1 / 0 / 1 (left < / == / > right).",
                schema(
                        requiredString("left"),
                        requiredString("right")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String left = requiredText(arguments, "left");
        String right = requiredText(arguments, "right");
        int cmp = Semver.compare(left, right);
        int sign = Integer.signum(cmp);
        ObjectNode out = context.objectMapper().createObjectNode();
        out.put("left", left);
        out.put("right", right);
        out.put("result", sign);
        out.put("relation", sign == 0 ? "equal" : sign < 0 ? "less_than" : "greater_than");
        return pretty(context, out);
    }
}
