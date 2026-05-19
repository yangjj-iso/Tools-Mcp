package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.mcp.builtin.data.CsvToJsonTool;
import com.example.tools.mcp.builtin.data.JsonToCsvTool;
import com.example.tools.mcp.builtin.data.XmlFormatTool;
import com.example.tools.mcp.builtin.ops.CronParseTool;
import com.example.tools.mcp.builtin.ops.LogSummarizeTool;
import com.example.tools.mcp.builtin.ops.UserAgentParseTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class OpsAndDataToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    @Test
    void cronParseDailyAtMidnight() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("expression", "0 0 * * *")
                .put("count", 3)
                .put("zone", "UTC")
                .put("from", "2024-01-01T12:00:00");
        JsonNode result = mapper.readTree(new CronParseTool().call(args, context));
        assertEquals(3, result.path("nextTimes").size());
        assertTrue(result.path("nextTimes").get(0).asText().startsWith("2024-01-02T00:00"));
    }

    @Test
    void logSummarizeTopIps() throws Exception {
        String log = """
                10.0.0.1 - - [01/Jan/2024:00:00:00 +0000] "GET /index HTTP/1.1" 200 1024 "-" "curl/8.0"
                10.0.0.1 - - [01/Jan/2024:00:00:01 +0000] "GET /favicon.ico HTTP/1.1" 404 0 "-" "curl/8.0"
                10.0.0.2 - - [01/Jan/2024:00:00:02 +0000] "POST /login HTTP/1.1" 500 256 "-" "curl/8.0"
                """;
        ObjectNode args = mapper.createObjectNode().put("input", log);
        JsonNode result = mapper.readTree(new LogSummarizeTool().call(args, context));
        assertEquals(3, result.path("combinedLogMatches").asInt());
        assertEquals(2, result.path("errorLogLines").asInt());
        assertEquals("10.0.0.1", result.path("topIps").get(0).path("key").asText());
        assertEquals(2, result.path("topIps").get(0).path("count").asInt());
    }

    @Test
    void userAgentParseIdentifiesChromeOnWindows() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("userAgent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
        JsonNode result = mapper.readTree(new UserAgentParseTool().call(args, context));
        assertEquals("Chrome", result.path("browser").path("name").asText());
        assertEquals("Windows", result.path("os").path("name").asText());
        assertEquals("Desktop", result.path("device").path("family").asText());
    }

    @Test
    void csvJsonRoundTrip() throws Exception {
        String csv = "name,age\nAlice,30\n\"Bob, Jr.\",25\n";
        ObjectNode args = mapper.createObjectNode().put("input", csv);
        String json = new CsvToJsonTool().call(args, context);
        JsonNode parsed = mapper.readTree(json);
        assertEquals(2, parsed.size());
        assertEquals("Alice", parsed.get(0).path("name").asText());
        assertEquals("Bob, Jr.", parsed.get(1).path("name").asText());

        ObjectNode back = mapper.createObjectNode().put("input", json);
        String roundtrip = new JsonToCsvTool().call(back, context);
        assertTrue(roundtrip.contains("name,age"));
        assertTrue(roundtrip.contains("\"Bob, Jr.\","));
    }

    @Test
    void xmlFormatIndentsPretty() {
        ObjectNode args = mapper.createObjectNode().put("input", "<a><b>1</b><b>2</b></a>");
        String result = new XmlFormatTool().call(args, context);
        assertTrue(result.contains("<b>1</b>"));
        assertTrue(result.contains("\n"));
    }
}
