package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.mcp.builtin.crypto.AesGcmDecryptTool;
import com.example.tools.mcp.builtin.crypto.AesGcmEncryptTool;
import com.example.tools.mcp.builtin.crypto.Pbkdf2HashTool;
import com.example.tools.mcp.builtin.crypto.Pbkdf2VerifyTool;
import com.example.tools.mcp.builtin.crypto.RsaKeygenTool;
import com.example.tools.mcp.builtin.crypto.RsaSignTool;
import com.example.tools.mcp.builtin.crypto.RsaVerifyTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class CryptoToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    @Test
    void aesGcmRoundTrip() throws Exception {
        String plaintext = "the quick brown fox";
        String key = "correct horse battery staple";

        ObjectNode encArgs = mapper.createObjectNode()
                .put("plaintext", plaintext)
                .put("key", key);
        JsonNode encrypted = mapper.readTree(new AesGcmEncryptTool().call(encArgs, context));
        ObjectNode decArgs = mapper.createObjectNode()
                .put("ciphertextBase64", encrypted.path("ciphertextBase64").asText())
                .put("ivBase64", encrypted.path("ivBase64").asText())
                .put("key", key);
        assertEquals(plaintext, new AesGcmDecryptTool().call(decArgs, context));
    }

    @Test
    void rsaSignVerifyRoundTrip() throws Exception {
        ObjectNode keyArgs = mapper.createObjectNode().put("bits", 2048);
        JsonNode keys = mapper.readTree(new RsaKeygenTool().call(keyArgs, context));
        String message = "sign me";
        ObjectNode signArgs = mapper.createObjectNode()
                .put("message", message)
                .put("privateKeyPem", keys.path("privateKeyPem").asText());
        String signature = new RsaSignTool().call(signArgs, context);

        ObjectNode verifyArgs = mapper.createObjectNode()
                .put("message", message)
                .put("signatureBase64", signature)
                .put("publicKeyPem", keys.path("publicKeyPem").asText());
        JsonNode result = mapper.readTree(new RsaVerifyTool().call(verifyArgs, context));
        assertTrue(result.path("valid").asBoolean());

        verifyArgs.put("message", "tampered");
        JsonNode badResult = mapper.readTree(new RsaVerifyTool().call(verifyArgs, context));
        assertFalse(badResult.path("valid").asBoolean());
    }

    @Test
    void pbkdf2HashAndVerify() throws Exception {
        ObjectNode hashArgs = mapper.createObjectNode()
                .put("password", "hunter2")
                .put("iterations", 10_000);
        JsonNode hash = mapper.readTree(new Pbkdf2HashTool().call(hashArgs, context));
        String encoded = hash.path("encoded").asText();
        assertTrue(encoded.startsWith("$PBKDF2WithHmacSHA256$"));

        ObjectNode verifyArgs = mapper.createObjectNode()
                .put("password", "hunter2")
                .put("encoded", encoded);
        JsonNode verified = mapper.readTree(new Pbkdf2VerifyTool().call(verifyArgs, context));
        assertTrue(verified.path("valid").asBoolean());

        verifyArgs.put("password", "wrong");
        JsonNode wrong = mapper.readTree(new Pbkdf2VerifyTool().call(verifyArgs, context));
        assertFalse(wrong.path("valid").asBoolean());
    }
}
