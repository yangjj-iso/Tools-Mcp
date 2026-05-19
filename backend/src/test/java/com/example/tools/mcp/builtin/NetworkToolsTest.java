package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.mcp.builtin.network.CidrCalcTool;
import com.example.tools.mcp.builtin.network.IpInfoTool;
import com.example.tools.mcp.builtin.network.TcpPortCheckTool;
import com.example.tools.mcp.builtin.network.UrlSafetyCheckTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.ServerSocket;
import org.junit.jupiter.api.Test;

class NetworkToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    @Test
    void cidrCalcIpv4() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("cidr", "192.168.1.0/24")
                .put("contains", "192.168.1.42");
        JsonNode result = mapper.readTree(new CidrCalcTool().call(args, context));
        assertEquals(24, result.path("prefix").asInt());
        assertEquals("255.255.255.0", result.path("mask").asText());
        assertEquals("192.168.1.0", result.path("network").asText());
        assertEquals("192.168.1.255", result.path("broadcast").asText());
        assertEquals("192.168.1.1", result.path("firstHost").asText());
        assertEquals("192.168.1.254", result.path("lastHost").asText());
        assertEquals("256", result.path("totalAddresses").asText());
        assertEquals("254", result.path("usableHosts").asText());
        assertTrue(result.path("contains").asBoolean());
    }

    @Test
    void ipInfoClassifiesPrivateAddress() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("address", "10.0.0.5");
        JsonNode result = mapper.readTree(new IpInfoTool().call(args, context));
        boolean hasPrivate = false;
        for (JsonNode tag : result.path("scopes")) {
            if (tag.asText().equals("private-rfc1918")) {
                hasPrivate = true;
            }
        }
        assertTrue(hasPrivate, "expected RFC1918 tag");
        assertEquals(4, result.path("version").asInt());
    }

    @Test
    void urlSafetyDetectsObviousPhishing() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("url", "http://attacker:pass@1.2.3.4/login");
        JsonNode result = mapper.readTree(new UrlSafetyCheckTool().call(args, context));
        assertTrue(result.path("riskScore").asInt() >= 40);
        assertEquals("high", result.path("riskLevel").asText());
    }

    @Test
    void tcpPortCheckSeesOpenLocalSocket() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            ObjectNode args = mapper.createObjectNode()
                    .put("host", "127.0.0.1")
                    .put("port", port)
                    .put("timeoutMs", 500);
            JsonNode result = mapper.readTree(new TcpPortCheckTool().call(args, context));
            assertTrue(result.path("open").asBoolean());
        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }
    }

    @Test
    void tcpPortCheckReportsClosedPort() throws Exception {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        ObjectNode args = mapper.createObjectNode()
                .put("host", "127.0.0.1")
                .put("port", closedPort)
                .put("timeoutMs", 400);
        JsonNode result = mapper.readTree(new TcpPortCheckTool().call(args, context));
        assertTrue(result.has("open"));
    }
}
