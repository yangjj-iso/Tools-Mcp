package com.example.tools.service;

import com.example.tools.model.ExtractedValue;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class JsonToolService {

    private final ObjectMapper objectMapper;

    public JsonToolService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String formatJson(String input, boolean pretty) {
        JsonNode node = parseJson(input);
        try {
            return pretty
                    ? objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node)
                    : objectMapper.writeValueAsString(node);
        } catch (Exception ex) {
            throw new IllegalArgumentException("JSON 格式化失败: " + ex.getMessage(), ex);
        }
    }

    public void validateJson(String input) {
        parseJson(input);
    }

    public List<ExtractedValue> extractJson(String input, List<String> paths) {
        JsonNode root = parseJson(input);
        List<String> normalizedPaths = normalizePaths(paths);
        List<ExtractedValue> values = new ArrayList<>(normalizedPaths.size());
        for (String path : normalizedPaths) {
            values.add(extractSingleValue(root, path));
        }
        return values;
    }

    private List<String> normalizePaths(List<String> paths) {
        if (paths == null) {
            throw new IllegalArgumentException("提取路径不能为空");
        }
        List<String> normalized = new ArrayList<>();
        for (String path : paths) {
            if (path != null && !path.isBlank()) {
                normalized.add(path.trim());
            }
        }
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("提取路径不能为空");
        }
        return normalized;
    }

    private JsonNode parseJson(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("JSON 内容不能为空");
        }
        try {
            return objectMapper.readTree(input);
        } catch (Exception ex) {
            throw new IllegalArgumentException("无效的 JSON: " + ex.getMessage(), ex);
        }
    }

    private ExtractedValue extractSingleValue(JsonNode root, String path) {
        List<PathToken> tokens = parsePath(path);
        JsonNode current = root;
        for (PathToken token : tokens) {
            if (current == null || current.isMissingNode()) {
                return new ExtractedValue(path, false, "missing", "未找到该路径");
            }
            current = switch (token) {
                case FieldToken fieldToken -> current.get(fieldToken.name());
                case IndexToken indexToken -> current.isArray() && indexToken.index() < current.size()
                        ? current.get(indexToken.index())
                        : null;
            };
        }
        if (current == null || current instanceof MissingNode) {
            return new ExtractedValue(path, false, "missing", "未找到该路径");
        }
        return new ExtractedValue(path, true, nodeType(current), formatNode(current));
    }

    private String formatNode(JsonNode node) {
        try {
            if (node.isContainerNode()) {
                return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node);
            }
        } catch (Exception ex) {
            throw new IllegalArgumentException("结果格式化失败: " + ex.getMessage(), ex);
        }
        if (node.isNull()) {
            return "null";
        }
        if (node.isTextual()) {
            return node.asText();
        }
        return node.asText();
    }

    private String nodeType(JsonNode node) {
        if (node.isObject()) {
            return "object";
        }
        if (node.isArray()) {
            return "array";
        }
        if (node.isTextual()) {
            return "string";
        }
        if (node.isNumber()) {
            return "number";
        }
        if (node.isBoolean()) {
            return "boolean";
        }
        if (node.isNull()) {
            return "null";
        }
        return node.getNodeType().name().toLowerCase(Locale.ROOT);
    }

    private List<PathToken> parsePath(String path) {
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("提取路径不能为空");
        }
        String trimmed = path.trim();
        if ("$".equals(trimmed)) {
            return List.of();
        }
        int index = 0;
        if (trimmed.startsWith("$")) {
            index = 1;
            if (index < trimmed.length() && trimmed.charAt(index) == '.') {
                index++;
            }
        }
        List<PathToken> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean justClosedBracket = false;
        while (index < trimmed.length()) {
            char c = trimmed.charAt(index);
            if (c == '.') {
                if (current.isEmpty() && justClosedBracket) {
                    justClosedBracket = false;
                    index++;
                    continue;
                }
                if (current.isEmpty()) {
                    throw new IllegalArgumentException("路径格式不正确: " + path);
                }
                tokens.add(new FieldToken(current.toString()));
                current.setLength(0);
                justClosedBracket = false;
                index++;
                continue;
            }
            if (c == '[') {
                if (!current.isEmpty()) {
                    tokens.add(new FieldToken(current.toString()));
                    current.setLength(0);
                }
                index++;
                if (index >= trimmed.length()) {
                    throw new IllegalArgumentException("路径格式不正确: " + path);
                }
                char next = trimmed.charAt(index);
                if (next == '\'' || next == '"') {
                    char quote = next;
                    index++;
                    StringBuilder quoted = new StringBuilder();
                    boolean escaped = false;
                    while (index < trimmed.length()) {
                        char ch = trimmed.charAt(index);
                        if (escaped) {
                            quoted.append(ch);
                            escaped = false;
                        } else if (ch == '\\') {
                            escaped = true;
                        } else if (ch == quote) {
                            break;
                        } else {
                            quoted.append(ch);
                        }
                        index++;
                    }
                    if (index >= trimmed.length() || trimmed.charAt(index) != quote) {
                        throw new IllegalArgumentException("路径格式不正确: " + path);
                    }
                    index++;
                    if (index >= trimmed.length() || trimmed.charAt(index) != ']') {
                        throw new IllegalArgumentException("路径格式不正确: " + path);
                    }
                    index++;
                    tokens.add(new FieldToken(quoted.toString()));
                    justClosedBracket = true;
                    continue;
                }
                int start = index;
                while (index < trimmed.length() && Character.isDigit(trimmed.charAt(index))) {
                    index++;
                }
                if (start == index) {
                    throw new IllegalArgumentException("路径格式不正确: " + path);
                }
                if (index >= trimmed.length() || trimmed.charAt(index) != ']') {
                    throw new IllegalArgumentException("路径格式不正确: " + path);
                }
                int arrayIndex = Integer.parseInt(trimmed.substring(start, index));
                index++;
                tokens.add(new IndexToken(arrayIndex));
                justClosedBracket = true;
                continue;
            }
            current.append(c);
            justClosedBracket = false;
            index++;
        }
        if (!current.isEmpty()) {
            tokens.add(new FieldToken(current.toString()));
        }
        return tokens;
    }

    private sealed interface PathToken permits FieldToken, IndexToken {
    }

    private record FieldToken(String name) implements PathToken {
        private FieldToken {
            Objects.requireNonNull(name, "name");
        }
    }

    private record IndexToken(int index) implements PathToken {
    }
}
