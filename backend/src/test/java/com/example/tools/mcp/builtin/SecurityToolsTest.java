package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.mcp.builtin.security.CommandSafetyCheckTool;
import com.example.tools.mcp.builtin.security.EntropyCalcTool;
import com.example.tools.mcp.builtin.security.JwtVerifyHsTool;
import com.example.tools.mcp.builtin.security.PasswordGenerateTool;
import com.example.tools.mcp.builtin.security.PasswordStrengthTool;
import com.example.tools.mcp.builtin.security.PemDecodeTool;
import com.example.tools.mcp.builtin.security.SecretScanTool;
import com.example.tools.mcp.builtin.security.SqlInjectionCheckTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class SecurityToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    @Test
    void passwordStrengthScoresPredictableInputs() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("password", "password");
        JsonNode result = mapper.readTree(new PasswordStrengthTool().call(args, context));
        assertEquals("very_weak", result.path("rating").asText());
        assertTrue(result.path("issues").toString().contains("common_password"));

        args = mapper.createObjectNode().put("password", "X#9pK!2vQ$rL@bN8wT%4");
        result = mapper.readTree(new PasswordStrengthTool().call(args, context));
        assertEquals("excellent", result.path("rating").asText());
        assertTrue(result.path("entropyBits").asDouble() > 80);
    }

    @Test
    void passwordGenerateProducesRequestedLength() {
        ObjectNode args = mapper.createObjectNode().put("length", 24).put("count", 3);
        String result = new PasswordGenerateTool().call(args, context);
        // JSON array of 3 strings
        assertTrue(result.contains("\""));
        // generate one to check length easily
        args = mapper.createObjectNode().put("length", 32);
        String single = new PasswordGenerateTool().call(args, context);
        assertEquals(32, single.length());
    }

    @Test
    void secretScanDetectsAwsAccessKey() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("input", "key=AKIAIOSFODNN7EXAMPLE token=ghp_1234567890abcdefghijklmnopqrstuvwxyz");
        JsonNode result = mapper.readTree(new SecretScanTool().call(args, context));
        assertTrue(result.path("matches").asInt() >= 2);
        boolean hasAws = false;
        for (JsonNode finding : result.path("findings")) {
            if ("aws_access_key_id".equals(finding.path("rule").asText())) {
                hasAws = true;
                break;
            }
        }
        assertTrue(hasAws, "expected aws_access_key_id rule to match");
    }

    @Test
    void entropyCalcMatchesHandComputation() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("input", "aaaa");
        JsonNode result = mapper.readTree(new EntropyCalcTool().call(args, context));
        assertEquals(0.0, result.path("entropyBitsPerSymbol").asDouble(), 0.0001);

        args = mapper.createObjectNode().put("input", "abcd");
        result = mapper.readTree(new EntropyCalcTool().call(args, context));
        assertEquals(2.0, result.path("entropyBitsPerSymbol").asDouble(), 0.0001);
    }

    @Test
    void pemDecodeParsesSingleBlock() throws Exception {
        String pem = """
                -----BEGIN CERTIFICATE-----
                aGVsbG8gd29ybGQ=
                -----END CERTIFICATE-----
                """;
        ObjectNode args = mapper.createObjectNode().put("input", pem);
        JsonNode result = mapper.readTree(new PemDecodeTool().call(args, context));
        assertEquals(1, result.path("count").asInt());
        assertEquals("CERTIFICATE", result.path("blocks").get(0).path("label").asText());
        assertEquals(11, result.path("blocks").get(0).path("bytes").asInt());
    }

    @Test
    void jwtVerifyHsValidatesSignature() throws Exception {
        String header = base64Url("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = base64Url("{\"sub\":\"42\"}");
        String secret = "supersecret";
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] sig = mac.doFinal((header + "." + payload).getBytes(StandardCharsets.UTF_8));
        String token = header + "." + payload + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(sig);

        ObjectNode args = mapper.createObjectNode().put("token", token).put("secret", secret);
        JsonNode result = mapper.readTree(new JwtVerifyHsTool().call(args, context));
        assertTrue(result.path("signatureValid").asBoolean());

        ObjectNode bad = mapper.createObjectNode().put("token", token).put("secret", "wrong");
        JsonNode badResult = mapper.readTree(new JwtVerifyHsTool().call(bad, context));
        assertFalse(badResult.path("signatureValid").asBoolean());
    }

    @Test
    void commandSafetyCheckFlagsDangerousCommands() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("command", "rm -rf / --no-preserve-root");
        JsonNode result = mapper.readTree(new CommandSafetyCheckTool().call(args, context));
        assertEquals("critical", result.path("severity").asText());
        assertNotNull(result.path("findings").get(0));

        args = mapper.createObjectNode().put("command", "echo hello");
        result = mapper.readTree(new CommandSafetyCheckTool().call(args, context));
        assertEquals("none", result.path("severity").asText());
        assertEquals(0, result.path("findings").size());
    }

    @Test
    void sqlInjectionCheckDetectsTautology() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("input", "admin' OR '1'='1");
        JsonNode result = mapper.readTree(new SqlInjectionCheckTool().call(args, context));
        assertTrue(result.path("riskScore").asInt() >= 80);
        assertEquals("high", result.path("severity").asText());

        args = mapper.createObjectNode().put("input", "regular search term");
        result = mapper.readTree(new SqlInjectionCheckTool().call(args, context));
        assertEquals("none", result.path("severity").asText());
    }

    private static String base64Url(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
