package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.mcp.builtin.crypto.Ed25519KeygenTool;
import com.example.tools.mcp.builtin.crypto.Ed25519SignTool;
import com.example.tools.mcp.builtin.crypto.Ed25519VerifyTool;
import com.example.tools.mcp.builtin.crypto.HkdfDeriveTool;
import com.example.tools.mcp.builtin.crypto.Sha3DigestTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class CryptoBatch2ToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    @Test
    void ed25519RoundTrip() throws Exception {
        JsonNode keys = mapper.readTree(new Ed25519KeygenTool().call(mapper.createObjectNode(), context));
        String message = "hello ed25519";
        ObjectNode signArgs = mapper.createObjectNode()
                .put("message", message)
                .put("privateKeyPem", keys.path("privateKeyPem").asText());
        String signature = new Ed25519SignTool().call(signArgs, context);
        assertNotNull(signature);

        ObjectNode verifyArgs = mapper.createObjectNode()
                .put("message", message)
                .put("signatureBase64", signature)
                .put("publicKeyPem", keys.path("publicKeyPem").asText());
        JsonNode result = mapper.readTree(new Ed25519VerifyTool().call(verifyArgs, context));
        assertTrue(result.path("valid").asBoolean());

        verifyArgs.put("message", "tampered");
        JsonNode tampered = mapper.readTree(new Ed25519VerifyTool().call(verifyArgs, context));
        assertFalse(tampered.path("valid").asBoolean());
    }

    @Test
    void hkdfRfcVector() throws Exception {
        // RFC 5869 Test Case 1: SHA-256, length = 42
        ObjectNode args = mapper.createObjectNode()
                .put("ikm", "0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b")
                .put("ikmFormat", "hex")
                .put("salt", "000102030405060708090a0b0c")
                .put("saltFormat", "hex")
                .put("info", "f0f1f2f3f4f5f6f7f8f9")
                .put("infoFormat", "hex")
                .put("hash", "SHA-256")
                .put("length", 42);
        JsonNode result = mapper.readTree(new HkdfDeriveTool().call(args, context));
        assertEquals(
                "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865",
                result.path("okmHex").asText());
    }

    @Test
    void sha3DigestKnownVector() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("input", "abc")
                .put("algorithm", "SHA3-256");
        JsonNode result = mapper.readTree(new Sha3DigestTool().call(args, context));
        assertEquals(
                "3a985da74fe225b2045c172d6bd390bd855f086e3e9d525b46bfe24511431532",
                result.path("hex").asText());
    }

    @Test
    void sha3SupportsDifferentSizes() throws Exception {
        for (String alg : new String[]{"SHA3-224", "SHA3-384", "SHA3-512"}) {
            ObjectNode args = mapper.createObjectNode()
                    .put("input", "abc")
                    .put("algorithm", alg);
            JsonNode result = mapper.readTree(new Sha3DigestTool().call(args, context));
            assertEquals(alg, result.path("algorithm").asText());
            assertNotNull(result.path("hex").asText());
        }
    }
}
