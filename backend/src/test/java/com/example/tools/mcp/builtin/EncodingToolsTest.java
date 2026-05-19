package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.tools.mcp.builtin.encoding.Base32DecodeTool;
import com.example.tools.mcp.builtin.encoding.Base32EncodeTool;
import com.example.tools.mcp.builtin.encoding.CaesarCipherTool;
import com.example.tools.mcp.builtin.encoding.MorseDecodeTool;
import com.example.tools.mcp.builtin.encoding.MorseEncodeTool;
import com.example.tools.mcp.builtin.encoding.Rot13Tool;
import com.example.tools.mcp.builtin.encoding.UnicodeEscapeTool;
import com.example.tools.mcp.builtin.encoding.UnicodeUnescapeTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class EncodingToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    @Test
    void base32RoundTrip() {
        ObjectNode args = mapper.createObjectNode().put("input", "hello world");
        String encoded = new Base32EncodeTool().call(args, context);
        assertEquals("NBSWY3DPEB3W64TMMQ======", encoded);

        ObjectNode dec = mapper.createObjectNode().put("input", encoded);
        assertEquals("hello world", new Base32DecodeTool().call(dec, context));
    }

    @Test
    void unicodeEscapeRoundTrip() {
        ObjectNode args = mapper.createObjectNode().put("input", "héllo★");
        String escaped = new UnicodeEscapeTool().call(args, context);
        ObjectNode un = mapper.createObjectNode().put("input", escaped);
        assertEquals("héllo★", new UnicodeUnescapeTool().call(un, context));
    }

    @Test
    void rot13IsSelfInverse() {
        ObjectNode args = mapper.createObjectNode().put("input", "Hello, World!");
        String first = new Rot13Tool().call(args, context);
        ObjectNode again = mapper.createObjectNode().put("input", first);
        assertEquals("Hello, World!", new Rot13Tool().call(again, context));
    }

    @Test
    void caesarShiftAppliesAndUndoes() {
        ObjectNode args = mapper.createObjectNode().put("input", "abc").put("shift", 5);
        String shifted = new CaesarCipherTool().call(args, context);
        assertEquals("fgh", shifted);
        ObjectNode back = mapper.createObjectNode().put("input", shifted).put("shift", -5);
        assertEquals("abc", new CaesarCipherTool().call(back, context));
    }

    @Test
    void morseRoundTrip() {
        ObjectNode args = mapper.createObjectNode().put("input", "SOS HELP");
        String encoded = new MorseEncodeTool().call(args, context);
        assertEquals("... --- ... / .... . .-.. .--.", encoded);
        ObjectNode dec = mapper.createObjectNode().put("input", encoded);
        assertEquals("SOS HELP", new MorseDecodeTool().call(dec, context));
    }
}
