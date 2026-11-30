package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.mcp.builtin.text.CaseConvertTool;
import com.example.tools.mcp.builtin.text.ColorConvertTool;
import com.example.tools.mcp.builtin.text.DiffTextTool;
import com.example.tools.mcp.builtin.text.HtmlEscapeTool;
import com.example.tools.mcp.builtin.text.HtmlUnescapeTool;
import com.example.tools.mcp.builtin.text.IdnDecodeTool;
import com.example.tools.mcp.builtin.text.IdnEncodeTool;
import com.example.tools.mcp.builtin.text.SemverCheckTool;
import com.example.tools.mcp.builtin.text.SemverCompareTool;
import com.example.tools.mcp.builtin.text.SlugMakeTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class TextToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    @Test
    void semverCheckRecognizesPrerelease() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("input", "1.2.3-alpha.1+build.99");
        JsonNode result = mapper.readTree(new SemverCheckTool().call(args, context));
        assertTrue(result.path("valid").asBoolean());
        assertEquals(1, result.path("major").asInt());
        assertEquals("alpha.1", result.path("prerelease").asText());
        assertEquals("build.99", result.path("buildMetadata").asText());
        assertFalse(result.path("stable").asBoolean());
    }

    @Test
    void semverCheckRejectsGarbage() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("input", "v1.2");
        JsonNode result = mapper.readTree(new SemverCheckTool().call(args, context));
        assertFalse(result.path("valid").asBoolean());
    }

    @Test
    void semverCheckKeepsLargeCoreComponentsAsJsonNumbers() throws Exception {
        String large = "9223372036854775808";
        ObjectNode args = mapper.createObjectNode().put("input", large + "." + large + "." + large);
        JsonNode result = mapper.readTree(new SemverCheckTool().call(args, context));
        assertTrue(result.path("valid").asBoolean());
        for (String component : new String[]{"major", "minor", "patch"}) {
            assertTrue(result.path(component).isIntegralNumber());
            assertEquals(new BigInteger(large), result.path(component).bigIntegerValue());
        }
    }

    @Test
    void semverCompareOrdersCorrectly() throws Exception {
        SemverCompareTool tool = new SemverCompareTool();
        assertEquals(-1, mapper.readTree(tool.call(mapper.createObjectNode()
                .put("left", "1.0.0-alpha")
                .put("right", "1.0.0"), context)).path("result").asInt());
        assertEquals(1, mapper.readTree(tool.call(mapper.createObjectNode()
                .put("left", "1.0.0")
                .put("right", "1.0.0-rc.1"), context)).path("result").asInt());
        assertEquals(0, mapper.readTree(tool.call(mapper.createObjectNode()
                .put("left", "2.3.4")
                .put("right", "2.3.4"), context)).path("result").asInt());
    }

    @Test
    void semverCompareOrdersLargeCoreAndPrereleaseNumbers() throws Exception {
        SemverCompareTool tool = new SemverCompareTool();
        assertEquals(1, mapper.readTree(tool.call(mapper.createObjectNode()
                .put("left", "2147483648.0.0")
                .put("right", "2147483647.0.0"), context)).path("result").asInt());
        assertEquals(-1, mapper.readTree(tool.call(mapper.createObjectNode()
                .put("left", "1.0.0-9223372036854775808")
                .put("right", "1.0.0-10000000000000000000"), context)).path("result").asInt());
    }

    @Test
    void caseConvertStyles() {
        CaseConvertTool tool = new CaseConvertTool();
        assertEquals("helloWorldHttp", tool.call(
                mapper.createObjectNode().put("input", "hello world HTTP").put("style", "camel"), context));
        assertEquals("HelloWorldHttp", tool.call(
                mapper.createObjectNode().put("input", "hello-world-http").put("style", "pascal"), context));
        assertEquals("hello_world_http", tool.call(
                mapper.createObjectNode().put("input", "HelloWorldHTTP").put("style", "snake"), context));
        assertEquals("hello-world-http", tool.call(
                mapper.createObjectNode().put("input", "HelloWorldHTTP").put("style", "kebab"), context));
        assertEquals("HELLO_WORLD", tool.call(
                mapper.createObjectNode().put("input", "Hello World").put("style", "screaming_snake"), context));
    }

    @Test
    void slugMakeHandlesAccents() {
        SlugMakeTool tool = new SlugMakeTool();
        assertEquals("cafe-au-lait", tool.call(
                mapper.createObjectNode().put("input", "  Café au lait!  "), context));
        assertEquals("hello_world", tool.call(
                mapper.createObjectNode().put("input", "Hello, World!").put("separator", "_"), context));
    }

    @Test
    void htmlEscapeUnescapeRoundTrip() {
        HtmlEscapeTool esc = new HtmlEscapeTool();
        HtmlUnescapeTool unesc = new HtmlUnescapeTool();
        String input = "<a href=\"x\">A &amp; B's</a>";
        String escaped = esc.call(mapper.createObjectNode().put("input", input), context);
        assertTrue(escaped.contains("&lt;a"));
        assertTrue(escaped.contains("&quot;"));
        String unescaped = unesc.call(mapper.createObjectNode().put("input", escaped), context);
        assertEquals(input, unescaped);
    }

    @Test
    void htmlUnescapeNumericEntities() {
        HtmlUnescapeTool tool = new HtmlUnescapeTool();
        assertEquals("A — B", tool.call(
                mapper.createObjectNode().put("input", "A &#x2014; B"), context));
        assertEquals("A B C", tool.call(
                mapper.createObjectNode().put("input", "A&#32;B&#32;C"), context));
    }

    @Test
    void idnRoundTrip() {
        IdnEncodeTool enc = new IdnEncodeTool();
        IdnDecodeTool dec = new IdnDecodeTool();
        String unicode = "münchen.de";
        String ascii = enc.call(mapper.createObjectNode().put("input", unicode), context);
        assertEquals("xn--mnchen-3ya.de", ascii);
        assertEquals(unicode, dec.call(mapper.createObjectNode().put("input", ascii), context));
    }

    @Test
    void colorConvertHexToRgbHsl() throws Exception {
        ColorConvertTool tool = new ColorConvertTool();
        JsonNode result = mapper.readTree(tool.call(
                mapper.createObjectNode().put("input", "#ff8000"), context));
        assertEquals("#ff8000", result.path("hex").asText());
        assertEquals("rgb(255, 128, 0)", result.path("rgb").asText());
        assertTrue(result.path("hsl").asText().startsWith("hsl(30."));
    }

    @Test
    void diffTextProducesUnifiedDiff() {
        DiffTextTool tool = new DiffTextTool();
        ObjectNode args = mapper.createObjectNode()
                .put("left", "line a\nline b\nline c\n")
                .put("right", "line a\nLINE B\nline c\n")
                .put("context", 1);
        String result = tool.call(args, context);
        assertTrue(result.contains("--- a"));
        assertTrue(result.contains("+++ b"));
        assertTrue(result.contains("-line b"));
        assertTrue(result.contains("+LINE B"));
    }
}
