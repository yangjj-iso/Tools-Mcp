package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.mcp.builtin.ops.EnvfileParseTool;
import com.example.tools.mcp.builtin.ops.RetryPlanTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class OpsBatch2ToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    @Test
    void envfileParse() throws Exception {
        String source = """
                # comment
                FOO=bar
                export BAZ="hello\\nworld"
                QUUX='lit#literal'
                EMPTY=
                NUMBER=42 # trailing comment
                """;
        ObjectNode args = mapper.createObjectNode().put("input", source);
        JsonNode result = mapper.readTree(new EnvfileParseTool().call(args, context));
        assertEquals(5, result.path("count").asInt());
        assertEquals("bar", result.path("entries").path("FOO").asText());
        assertEquals("hello\nworld", result.path("entries").path("BAZ").asText());
        assertEquals("lit#literal", result.path("entries").path("QUUX").asText());
        assertEquals("", result.path("entries").path("EMPTY").asText());
        assertEquals("42", result.path("entries").path("NUMBER").asText());
    }

    @Test
    void envfileParseExpandsVariables() throws Exception {
        String source = "USER=alice\nHOME=/home/${USER}";
        ObjectNode args = mapper.createObjectNode()
                .put("input", source)
                .put("expandVariables", true);
        JsonNode result = mapper.readTree(new EnvfileParseTool().call(args, context));
        assertEquals("/home/alice", result.path("entries").path("HOME").asText());
    }

    @Test
    void retryPlanExponential() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("attempts", 5)
                .put("baseMs", 100)
                .put("capMs", 10_000)
                .put("strategy", "exponential")
                .put("jitter", "none")
                .put("includeImmediate", true);
        JsonNode result = mapper.readTree(new RetryPlanTool().call(args, context));
        JsonNode delays = result.path("delaysMs");
        // First attempt is immediate
        assertEquals(0, delays.get(0).asLong());
        assertEquals(100, delays.get(1).asLong());
        assertEquals(200, delays.get(2).asLong());
        assertEquals(400, delays.get(3).asLong());
        assertEquals(800, delays.get(4).asLong());
    }

    @Test
    void retryPlanFullJitterStaysUnderIdeal() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("attempts", 4)
                .put("baseMs", 100)
                .put("capMs", 1_000)
                .put("strategy", "linear")
                .put("jitter", "full")
                .put("includeImmediate", false)
                .put("seed", 42);
        JsonNode result = mapper.readTree(new RetryPlanTool().call(args, context));
        JsonNode delays = result.path("delaysMs");
        // Linear: ideal[n] = base*(n+1) = 100, 200, 300, 400. Full jitter → 0..ideal exclusive.
        assertTrue(delays.get(0).asLong() < 100);
        assertTrue(delays.get(1).asLong() < 200);
        assertTrue(delays.get(2).asLong() < 300);
        assertTrue(delays.get(3).asLong() < 400);
    }
}
