package com.example.tools.mcp.builtin.ops;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Summarize common log formats (NCSA combined + simple status:level lines). */
public final class LogSummarizeTool extends AbstractToolPlugin {

    private static final Pattern COMBINED = Pattern.compile(
            "(?<ip>\\d{1,3}(?:\\.\\d{1,3}){3})\\s+\\S+\\s+\\S+\\s+\\[(?<ts>[^\\]]+)\\]\\s+\"(?<method>[A-Z]+)\\s+(?<path>[^\\s\"]+)[^\"]*\"\\s+(?<status>\\d{3})\\s+(?<bytes>\\d+|-)(?:\\s+\"[^\"]*\"\\s+\"(?<ua>[^\"]*)\")?"
    );
    private static final Pattern IPV4 = Pattern.compile("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b");
    private static final Pattern LEVEL = Pattern.compile("\\b(?<level>TRACE|DEBUG|INFO|WARN|WARNING|ERROR|FATAL|CRITICAL)\\b");

    public LogSummarizeTool() {
        super(
                "log_summarize",
                "Summarize log lines: top IPs, top status codes, top paths, log levels, error counts.",
                schema(requiredString("input"), optionalInteger("topN"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        int topN = clamp(optionalInt(arguments, "topN", 10), 1, 100);

        Map<String, Integer> ips = new HashMap<>();
        Map<String, Integer> paths = new HashMap<>();
        Map<String, Integer> statuses = new HashMap<>();
        Map<String, Integer> userAgents = new HashMap<>();
        Map<String, Integer> levels = new HashMap<>();

        int totalLines = 0;
        int combinedMatches = 0;
        long totalBytes = 0;
        int errorCount = 0;

        for (String line : input.split("\\R")) {
            if (line.isEmpty()) {
                continue;
            }
            totalLines++;
            Matcher combined = COMBINED.matcher(line);
            if (combined.find()) {
                combinedMatches++;
                ips.merge(combined.group("ip"), 1, Integer::sum);
                paths.merge(combined.group("path"), 1, Integer::sum);
                String status = combined.group("status");
                statuses.merge(status, 1, Integer::sum);
                if (status.startsWith("5") || status.startsWith("4")) {
                    errorCount++;
                }
                String bytes = combined.group("bytes");
                if (!"-".equals(bytes)) {
                    try {
                        totalBytes += Long.parseLong(bytes);
                    } catch (NumberFormatException ignored) {
                    }
                }
                String ua = combined.group("ua");
                if (ua != null && !ua.isBlank()) {
                    userAgents.merge(ua, 1, Integer::sum);
                }
            } else {
                Matcher ip = IPV4.matcher(line);
                if (ip.find()) {
                    ips.merge(ip.group(), 1, Integer::sum);
                }
            }
            Matcher level = LEVEL.matcher(line);
            while (level.find()) {
                levels.merge(level.group("level").toUpperCase(), 1, Integer::sum);
            }
        }

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("totalLines", totalLines);
        output.put("combinedLogMatches", combinedMatches);
        output.put("totalBytes", totalBytes);
        output.put("errorLogLines", errorCount);
        output.set("topIps", topToArray(context, ips, topN));
        output.set("topPaths", topToArray(context, paths, topN));
        output.set("topStatuses", topToArray(context, statuses, topN));
        output.set("topUserAgents", topToArray(context, userAgents, topN));
        output.set("logLevels", mapToObject(context, levels));
        return pretty(context, output);
    }

    private static ArrayNode topToArray(ToolContext context, Map<String, Integer> map, int topN) {
        ArrayNode array = context.objectMapper().createArrayNode();
        map.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(topN)
                .forEach(entry -> {
                    ObjectNode node = context.objectMapper().createObjectNode();
                    node.put("key", entry.getKey());
                    node.put("count", entry.getValue());
                    array.add(node);
                });
        return array;
    }

    private static ObjectNode mapToObject(ToolContext context, Map<String, Integer> map) {
        ObjectNode node = context.objectMapper().createObjectNode();
        List<Map.Entry<String, Integer>> sorted = new java.util.ArrayList<>(map.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        for (Map.Entry<String, Integer> entry : sorted) {
            node.put(entry.getKey(), entry.getValue());
        }
        return node;
    }
}
