package com.example.tools.mcp;

import com.example.tools.spi.ToolContext;
import com.example.tools.spi.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

public class ToolsMcpServer {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ToolContext toolContext = new ToolContext(objectMapper);
    private final ToolRegistry toolRegistry = createToolRegistry();
    private final BufferedWriter out = new BufferedWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8));

    public static void main(String[] args) throws Exception {
        new ToolsMcpServer().run();
    }

    private void run() throws Exception {
        System.setProperty("java.awt.headless", "true");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                handle(line);
            }
        }
    }

    private void handle(String line) throws Exception {
        line = stripBom(line);
        JsonNode request;
        try {
            request = objectMapper.readTree(line);
        } catch (Exception ex) {
            write(error(null, -32700, "Parse error: " + ex.getMessage()));
            return;
        }

        JsonNode id = request.get("id");
        String method = request.path("method").asText("");
        if (method.isBlank()) {
            write(error(id, -32600, "Invalid request"));
            return;
        }

        try {
            JsonNode result = switch (method) {
                case "initialize" -> initializeResult();
                case "tools/list" -> toolsListResult();
                case "tools/call" -> toolsCallResult(request.path("params"));
                case "ping" -> objectMapper.createObjectNode();
                case "notifications/initialized" -> null;
                default -> throw new McpError(-32601, "Method not found: " + method);
            };
            if (id != null && result != null) {
                write(response(id, result));
            }
        } catch (McpError ex) {
            if (id != null) {
                write(error(id, ex.code, ex.getMessage()));
            }
        } catch (Exception ex) {
            if (id != null) {
                write(error(id, -32603, ex.getMessage()));
            }
        }
    }

    private ObjectNode initializeResult() {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("protocolVersion", "2024-11-05");
        ObjectNode capabilities = objectMapper.createObjectNode();
        capabilities.set("tools", objectMapper.createObjectNode());
        result.set("capabilities", capabilities);
        ObjectNode serverInfo = objectMapper.createObjectNode();
        serverInfo.put("name", "tools-mcp-server");
        serverInfo.put("version", "1.0.0");
        result.set("serverInfo", serverInfo);
        return result;
    }

    private ObjectNode toolsListResult() {
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode list = objectMapper.createArrayNode();
        for (ToolSpec spec : toolRegistry.specs()) {
            ObjectNode item = objectMapper.createObjectNode();
            item.put("name", spec.name());
            item.put("description", spec.description());
            item.set("inputSchema", spec.inputSchema());
            list.add(item);
        }
        result.set("tools", list);
        return result;
    }

    private ObjectNode toolsCallResult(JsonNode params) {
        String name = params.path("name").asText();
        JsonNode arguments = params.path("arguments");

        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode content = objectMapper.createArrayNode();
        ObjectNode text = objectMapper.createObjectNode();
        text.put("type", "text");
        try {
            text.put("text", toolRegistry.call(name, arguments, toolContext));
            result.put("isError", false);
        } catch (Exception ex) {
            text.put("text", ex.getMessage() == null ? "Tool execution failed" : ex.getMessage());
            result.put("isError", true);
        }
        content.add(text);
        result.set("content", content);
        return result;
    }

    private ToolRegistry createToolRegistry() {
        ToolRegistry registry = ToolRegistry.withBuiltinTools(objectMapper);
        for (var pluginDirectory : ToolRegistry.defaultPluginDirectories()) {
            try {
                registry.loadExternalPlugins(pluginDirectory);
            } catch (RuntimeException ex) {
                System.err.println("[tools-mcp-server] " + ex.getMessage());
            }
        }
        return registry;
    }

    private ObjectNode response(JsonNode id, JsonNode result) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        response.set("id", id);
        response.set("result", result);
        return response;
    }

    private ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id == null || id.isMissingNode()) {
            response.putNull("id");
        } else {
            response.set("id", id);
        }
        ObjectNode error = objectMapper.createObjectNode();
        error.put("code", code);
        error.put("message", message == null ? "Unknown error" : message);
        response.set("error", error);
        return response;
    }

    private void write(JsonNode response) throws Exception {
        out.write(objectMapper.writeValueAsString(response));
        out.newLine();
        out.flush();
    }

    private String stripBom(String line) {
        if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
            return line.substring(1);
        }
        return line;
    }

    private static final class McpError extends RuntimeException {
        private final int code;

        private McpError(int code, String message) {
            super(message);
            this.code = code;
        }
    }
}
