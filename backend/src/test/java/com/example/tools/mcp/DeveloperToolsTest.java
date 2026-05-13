package com.example.tools.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class DeveloperToolsTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final DeveloperTools tools = new DeveloperTools(objectMapper);

    @Test
    void callsJsonFormatTool() {
        ObjectNode args = objectMapper.createObjectNode();
        args.put("input", "{\"b\":2,\"a\":1}");

        String output = tools.call("json_format", args);

        assertTrue(output.contains("\n"));
        assertTrue(output.contains("\"b\""));
    }

    @Test
    void callsHashTool() {
        ObjectNode args = objectMapper.createObjectNode();
        args.put("input", "hello");
        args.put("algorithm", "SHA-256");

        String output = tools.call("hash_digest", args);

        assertTrue(output.matches("[0-9a-f]{64}"));
    }

    @Test
    void validatesInvalidJsonWithoutThrowing() throws Exception {
        ObjectNode args = objectMapper.createObjectNode();
        args.put("input", "{\"a\":");

        JsonNode output = objectMapper.readTree(tools.call("json_validate", args));

        assertEquals(false, output.path("valid").asBoolean());
        assertTrue(output.path("error").asText().contains("Unexpected"));
    }

    @Test
    void decodesJwtHeaderAndPayload() throws Exception {
        ObjectNode args = objectMapper.createObjectNode();
        args.put("input", "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.signature");

        JsonNode output = objectMapper.readTree(tools.call("jwt_parse", args));

        assertEquals("HS256", output.path("header").path("alg").asText());
        assertEquals("123", output.path("payload").path("sub").asText());
        assertEquals(true, output.path("signaturePresent").asBoolean());
    }

    @Test
    void supportsHexAndRandomUtilities() {
        ObjectNode hexArgs = objectMapper.createObjectNode();
        hexArgs.put("input", "hello");

        String encoded = tools.call("hex_encode", hexArgs);
        ObjectNode decodeArgs = objectMapper.createObjectNode();
        decodeArgs.put("input", encoded);

        assertEquals("68656c6c6f", encoded);
        assertEquals("hello", tools.call("hex_decode", decodeArgs));

        ObjectNode randomArgs = objectMapper.createObjectNode();
        randomArgs.put("length", 16);
        randomArgs.put("charset", "hex");
        assertTrue(tools.call("random_string", randomArgs).matches("[0-9a-f]{16}"));
    }

    @Test
    void parsesUrlAndGeneratesUuid() throws Exception {
        ObjectNode urlArgs = objectMapper.createObjectNode();
        urlArgs.put("input", "https://example.com:8443/path?q=java&q=mcp#top");

        JsonNode url = objectMapper.readTree(tools.call("url_parse", urlArgs));

        assertEquals("https", url.path("scheme").asText());
        assertEquals("example.com", url.path("host").asText());
        assertEquals(8443, url.path("port").asInt());
        assertEquals("java", url.path("queryParameters").path("q").get(0).asText());
        assertEquals("mcp", url.path("queryParameters").path("q").get(1).asText());

        ObjectNode uuidArgs = objectMapper.createObjectNode();
        uuidArgs.put("count", 1);
        assertTrue(tools.call("uuid_generate", uuidArgs).matches("[0-9a-f\\-]{36}"));
    }

    @Test
    void calculatesHmacDigest() {
        ObjectNode args = objectMapper.createObjectNode();
        args.put("input", "hello");
        args.put("secret", "secret");
        args.put("algorithm", "SHA-256");

        assertTrue(tools.call("hmac_digest", args).matches("[0-9a-f]{64}"));
    }
}
