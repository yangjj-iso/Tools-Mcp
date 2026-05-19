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

/** Detect dangerous shell command patterns. */
public final class CommandSafetyCheckTool extends AbstractToolPlugin {

    private record Rule(String id, String description, Pattern pattern, String severity) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule("rm_rf_root", "rm -rf targeting root or / filesystem",
                    Pattern.compile("(?<![\\w/])rm\\s+(-[a-z]*r[a-z]*f|-[a-z]*f[a-z]*r)\\s+(--no-preserve-root\\s+)?/(?:\\s|$|\\*)"),
                    "critical"),
            new Rule("rm_rf_dotstar", "rm -rf .*", Pattern.compile("rm\\s+-rf\\s+\\.\\*"), "critical"),
            new Rule("fork_bomb", "Bash fork bomb",
                    Pattern.compile(":\\(\\)\\s*\\{\\s*:\\|:&\\s*\\}\\s*;\\s*:"),
                    "critical"),
            new Rule("dd_to_disk", "dd writing to a block device",
                    Pattern.compile("(?<![\\w/])dd\\b[^|]*?of=/dev/(sd[a-z]|nvme|hd[a-z]|disk)"),
                    "critical"),
            new Rule("mkfs", "mkfs against a real disk",
                    Pattern.compile("(?<![\\w/])mkfs\\.[a-z0-9]+\\s+/dev/(sd[a-z]|nvme|hd[a-z]|disk)"),
                    "critical"),
            new Rule("pipe_to_shell", "Piping a downloaded payload directly to a shell",
                    Pattern.compile("(?i)(curl|wget)\\s+[^|]+\\|\\s*(sudo\\s+)?(sh|bash|zsh|ksh)\\b"),
                    "high"),
            new Rule("chmod_777", "World-writable chmod 777",
                    Pattern.compile("chmod\\s+(?:-R\\s+)?777\\b"), "medium"),
            new Rule("chmod_recursive_root", "Recursive chmod on root",
                    Pattern.compile("chmod\\s+-R\\s+[0-7]+\\s+/(?:\\s|$)"), "high"),
            new Rule("history_clear", "Clearing shell history",
                    Pattern.compile("(?:history\\s+-c|>\\s*~/\\.bash_history)"), "medium"),
            new Rule("env_unset_path", "Unsetting PATH",
                    Pattern.compile("\\bunset\\s+PATH\\b"), "medium"),
            new Rule("eval_remote", "eval over downloaded input",
                    Pattern.compile("\\beval\\s+\\$\\((curl|wget)"), "high"),
            new Rule("kill_init", "Killing PID 1",
                    Pattern.compile("\\bkill(?:\\s+-9)?\\s+1\\b"), "high"),
            new Rule("yes_to_disk_format", "yes piped into format/erase command",
                    Pattern.compile("\\byes\\b[^|]*\\|\\s*(mkfs|fdisk|parted|wipefs)"), "high"),
            new Rule("powershell_iex_download", "PowerShell IEX downloader",
                    Pattern.compile("(?i)(?:iex|invoke-expression)\\s*\\((?:new-object\\s+net\\.webclient\\)\\.downloadstring|.+downloadstring)"),
                    "high")
    );

    public CommandSafetyCheckTool() {
        super(
                "command_safety_check",
                "Detect dangerous shell command patterns (rm -rf /, fork bomb, curl|sh, mkfs on disk, etc.).",
                schema(requiredString("command"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String command = required(arguments, "command").asText();
        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("command", command);
        ArrayNode findings = context.objectMapper().createArrayNode();
        int worstScore = 0;
        String worstSeverity = "none";
        for (Rule rule : RULES) {
            var matcher = rule.pattern().matcher(command);
            while (matcher.find()) {
                ObjectNode hit = context.objectMapper().createObjectNode();
                hit.put("rule", rule.id());
                hit.put("severity", rule.severity());
                hit.put("description", rule.description());
                hit.put("match", matcher.group());
                hit.put("start", matcher.start());
                hit.put("end", matcher.end());
                findings.add(hit);
                int score = switch (rule.severity()) {
                    case "critical" -> 100;
                    case "high" -> 70;
                    case "medium" -> 40;
                    case "low" -> 20;
                    default -> 0;
                };
                if (score > worstScore) {
                    worstScore = score;
                    worstSeverity = rule.severity();
                }
            }
        }
        output.put("severity", worstSeverity);
        output.put("riskScore", worstScore);
        output.set("findings", findings);
        return pretty(context, output);
    }
}
