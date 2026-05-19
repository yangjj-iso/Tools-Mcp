package com.example.tools.mcp.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.mcp.builtin.network.Ipv6CompressTool;
import com.example.tools.mcp.builtin.network.Ipv6ExpandTool;
import com.example.tools.mcp.builtin.network.SubnetSplitTool;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

class NetworkBatch2ToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(mapper);

    @Test
    void ipv6Expand() throws Exception {
        ObjectNode args = mapper.createObjectNode().put("address", "2001:db8::1");
        JsonNode result = mapper.readTree(new Ipv6ExpandTool().call(args, context));
        assertEquals("2001:0db8:0000:0000:0000:0000:0000:0001", result.path("expanded").asText());
        assertEquals("2001:db8:0:0:0:0:0:1", result.path("compact").asText());
    }

    @Test
    void ipv6Compress() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("address", "2001:0db8:0000:0000:0000:0000:0000:0001");
        JsonNode result = mapper.readTree(new Ipv6CompressTool().call(args, context));
        assertEquals("2001:db8::1", result.path("compressed").asText());
    }

    @Test
    void ipv6CompressKeepsTrailingZeros() throws Exception {
        // 2001:db8:0:0:1:0:0:1 → 2001:db8::1:0:0:1 (longest run of zeros at indices 2-3)
        ObjectNode args = mapper.createObjectNode()
                .put("address", "2001:db8:0:0:1:0:0:1");
        JsonNode result = mapper.readTree(new Ipv6CompressTool().call(args, context));
        assertEquals("2001:db8::1:0:0:1", result.path("compressed").asText());
    }

    @Test
    void subnetSplitIpv4ByNewPrefix() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("cidr", "192.168.0.0/24")
                .put("newPrefix", 26);
        JsonNode result = mapper.readTree(new SubnetSplitTool().call(args, context));
        assertEquals(4, result.path("emitted").asInt());
        JsonNode subnets = result.path("subnets");
        assertEquals("192.168.0.0/26", subnets.get(0).asText());
        assertEquals("192.168.0.64/26", subnets.get(1).asText());
        assertEquals("192.168.0.128/26", subnets.get(2).asText());
        assertEquals("192.168.0.192/26", subnets.get(3).asText());
    }

    @Test
    void subnetSplitByCountRoundsUpToPowerOfTwo() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("cidr", "10.0.0.0/22")
                .put("count", 3);
        JsonNode result = mapper.readTree(new SubnetSplitTool().call(args, context));
        // 3 → next pow2 = 4 → newPrefix = 24
        assertEquals(24, result.path("newPrefix").asInt());
        assertEquals(4, result.path("emitted").asInt());
        assertTrue(result.path("subnets").get(0).asText().endsWith("/24"));
    }

    @Test
    void subnetSplitIpv6() throws Exception {
        ObjectNode args = mapper.createObjectNode()
                .put("cidr", "2001:db8::/48")
                .put("newPrefix", 50);
        JsonNode result = mapper.readTree(new SubnetSplitTool().call(args, context));
        assertEquals(4, result.path("emitted").asInt());
        assertEquals("2001:db8:0:0:0:0:0:0/50", result.path("subnets").get(0).asText());
    }
}
