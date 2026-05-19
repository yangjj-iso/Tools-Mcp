package com.example.tools.mcp.builtin.ops;

import static com.example.tools.spi.ToolSchemas.optionalBoolean;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.LinkedHashMap;
import java.util.Map;

/** Parse a dotenv-style file body into a JSON map. */
public final class EnvfileParseTool extends AbstractToolPlugin {

    public EnvfileParseTool() {
        super(
                "envfile_parse",
                "Parse a .env file body into a JSON object. Strips comments, supports quoted values and \\n escapes.",
                schema(
                        requiredString("input"),
                        optionalBoolean("expandVariables")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        boolean expandVariables = optionalBooleanValue(arguments, "expandVariables", false);

        ObjectNode root = context.objectMapper().createObjectNode();
        ObjectNode entries = root.putObject("entries");
        ArrayNode warnings = root.putArray("warnings");
        Map<String, String> map = new LinkedHashMap<>();
        int lineNo = 0;
        for (String raw : input.split("\\R", -1)) {
            lineNo++;
            String line = stripExportPrefix(raw);
            String trimmed = line.strip();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int eq = line.indexOf('=');
            if (eq < 0) {
                warnings.add("line " + lineNo + ": missing '=' delimiter");
                continue;
            }
            String key = line.substring(0, eq).strip();
            String value = line.substring(eq + 1);
            if (!key.matches("[A-Za-z_][A-Za-z0-9_]*")) {
                warnings.add("line " + lineNo + ": invalid key '" + key + "'");
                continue;
            }
            String parsed = parseValue(value);
            if (expandVariables) {
                parsed = expand(parsed, map);
            }
            map.put(key, parsed);
        }
        for (Map.Entry<String, String> e : map.entrySet()) {
            entries.put(e.getKey(), e.getValue());
        }
        root.put("count", map.size());
        return pretty(context, root);
    }

    private static String stripExportPrefix(String line) {
        String trimmed = line.stripLeading();
        if (trimmed.startsWith("export ")) {
            return trimmed.substring("export ".length());
        }
        return trimmed;
    }

    private static String parseValue(String raw) {
        String value = raw.strip();
        if (value.isEmpty()) {
            return "";
        }
        int hash = findCommentStart(value);
        if (hash >= 0 && !value.startsWith("\"") && !value.startsWith("'")) {
            value = value.substring(0, hash).strip();
        }
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if (first == '"' && last == '"') {
                return unescapeDouble(value.substring(1, value.length() - 1));
            }
            if (first == '\'' && last == '\'') {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }

    private static int findCommentStart(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '#' && (i == 0 || Character.isWhitespace(value.charAt(i - 1)))) {
                return i;
            }
        }
        return -1;
    }

    private static String unescapeDouble(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(++i);
                switch (next) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    default -> {
                        sb.append('\\');
                        sb.append(next);
                    }
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String expand(String value, Map<String, String> known) {
        StringBuilder sb = new StringBuilder(value.length());
        int i = 0;
        while (i < value.length()) {
            char c = value.charAt(i);
            if (c == '$' && i + 1 < value.length()) {
                if (value.charAt(i + 1) == '{') {
                    int end = value.indexOf('}', i + 2);
                    if (end > 0) {
                        String name = value.substring(i + 2, end);
                        sb.append(known.getOrDefault(name, ""));
                        i = end + 1;
                        continue;
                    }
                } else if (Character.isJavaIdentifierStart(value.charAt(i + 1))) {
                    int j = i + 1;
                    while (j < value.length() && (Character.isJavaIdentifierPart(value.charAt(j)))) {
                        j++;
                    }
                    String name = value.substring(i + 1, j);
                    sb.append(known.getOrDefault(name, ""));
                    i = j;
                    continue;
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }
}
