package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.regex.Pattern;

/** Heuristic SQL injection detector. */
public final class SqlInjectionCheckTool extends AbstractToolPlugin {

    private record Rule(String id, String description, Pattern pattern, int score) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule("tautology", "Always-true tautology like ' OR 1=1",
                    Pattern.compile("(?i)['\\\"]?\\s*(or|and)\\s+['\\\"]?\\d+['\\\"]?\\s*=\\s*['\\\"]?\\d+"), 80),
            new Rule("union_select", "UNION SELECT injection",
                    Pattern.compile("(?i)\\bunion\\s+(all\\s+)?select\\b"), 70),
            new Rule("stacked_query", "Stacked queries via ;",
                    Pattern.compile(";\\s*(?i)(drop|delete|update|insert|alter|exec)\\b"), 70),
            new Rule("comment_terminator", "Comment used to truncate query",
                    Pattern.compile("(--|#|/\\*)\\s*$"), 40),
            new Rule("information_schema", "Reference to information_schema",
                    Pattern.compile("(?i)\\binformation_schema\\b"), 60),
            new Rule("sleep_based", "Time-based payload using SLEEP/BENCHMARK/PG_SLEEP",
                    Pattern.compile("(?i)\\b(sleep|benchmark|pg_sleep|waitfor\\s+delay)\\s*\\("), 75),
            new Rule("xp_cmdshell", "xp_cmdshell command execution",
                    Pattern.compile("(?i)xp_cmdshell"), 100),
            new Rule("load_file", "Filesystem access via LOAD_FILE/INTO OUTFILE",
                    Pattern.compile("(?i)\\b(load_file|into\\s+outfile|into\\s+dumpfile)\\b"), 80),
            new Rule("hex_payload", "Hex-encoded payload (0x...)",
                    Pattern.compile("(?i)\\b0x[0-9a-f]{16,}\\b"), 35),
            new Rule("char_concat", "char()/concat() payloads",
                    Pattern.compile("(?i)\\b(char|concat)\\s*\\(\\s*\\d{2,3}"), 35),
            new Rule("comment_inline", "Inline comment to bypass filters",
                    Pattern.compile("/\\*!\\d{5}"), 50)
    );

    public SqlInjectionCheckTool() {
        super(
                "sql_injection_check",
                "Heuristically scan an input string for common SQL injection patterns.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("input", input);
        ArrayNode findings = context.objectMapper().createArrayNode();
        int score = 0;
        for (Rule rule : RULES) {
            var matcher = rule.pattern().matcher(input);
            while (matcher.find()) {
                ObjectNode hit = context.objectMapper().createObjectNode();
                hit.put("rule", rule.id());
                hit.put("description", rule.description());
                hit.put("match", matcher.group());
                hit.put("start", matcher.start());
                hit.put("end", matcher.end());
                findings.add(hit);
                score += rule.score();
            }
        }
        output.put("riskScore", Math.min(score, 100));
        output.put("severity", score >= 80 ? "high" : score >= 40 ? "medium" : score > 0 ? "low" : "none");
        output.set("findings", findings);
        return pretty(context, output);
    }
}
