package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.mcp.builtin.security.OtpHotpGenerateTool;
import com.example.tools.mcp.builtin.security.OtpTotpGenerateTool;
import com.example.tools.mcp.builtin.security.OtpTotpVerifyTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class OtpToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    /** RFC 4226 Appendix D ASCII secret = "12345678901234567890". */
    private static final String HOTP_SECRET_BASE32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test
    void hotpRfc4226() throws Exception {
        String[] expected = {
                "755224", "287082", "359152", "969429", "338314",
                "254676", "287922", "162583", "399871", "520489"
        };
        OtpHotpGenerateTool tool = new OtpHotpGenerateTool();
        for (int i = 0; i < expected.length; i++) {
            ObjectNode args = mapper.createObjectNode()
                    .put("secret", HOTP_SECRET_BASE32)
                    .put("counter", String.valueOf(i));
            JsonNode result = mapper.readTree(tool.call(args, context));
            assertEquals(expected[i], result.path("otp").asText(),
                    "HOTP mismatch at counter " + i);
        }
    }

    @Test
    void totpRfc6238Sha1() throws Exception {
        OtpTotpGenerateTool tool = new OtpTotpGenerateTool();
        ObjectNode args = mapper.createObjectNode()
                .put("secret", HOTP_SECRET_BASE32)
                .put("timestampSeconds", 59)
                .put("digits", 8)
                .put("hash", "SHA1");
        JsonNode result = mapper.readTree(tool.call(args, context));
        assertEquals("94287082", result.path("otp").asText());
    }

    @Test
    void totpVerifyMatchesWithWindow() throws Exception {
        OtpTotpGenerateTool gen = new OtpTotpGenerateTool();
        OtpTotpVerifyTool verifier = new OtpTotpVerifyTool();
        long now = 1_700_000_000L;
        ObjectNode genArgs = mapper.createObjectNode()
                .put("secret", HOTP_SECRET_BASE32)
                .put("timestampSeconds", now);
        String otp = mapper.readTree(gen.call(genArgs, context)).path("otp").asText();

        ObjectNode verifyArgs = mapper.createObjectNode()
                .put("secret", HOTP_SECRET_BASE32)
                .put("otp", otp)
                .put("timestampSeconds", now + 30)
                .put("window", 1);
        JsonNode result = mapper.readTree(verifier.call(verifyArgs, context));
        assertTrue(result.path("valid").asBoolean());
        assertEquals(-1, result.path("matchedOffsetSteps").asInt());
    }

    @Test
    void totpVerifyRejectsBadCode() throws Exception {
        OtpTotpVerifyTool verifier = new OtpTotpVerifyTool();
        ObjectNode args = mapper.createObjectNode()
                .put("secret", HOTP_SECRET_BASE32)
                .put("otp", "000000")
                .put("timestampSeconds", 1_700_000_000L);
        JsonNode result = mapper.readTree(verifier.call(args, context));
        assertFalse(result.path("valid").asBoolean());
    }
}
