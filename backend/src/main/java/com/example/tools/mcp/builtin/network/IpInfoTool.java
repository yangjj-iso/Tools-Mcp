package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;

/** Classify an IP address by its RFC scope and produce a reverse DNS lookup. */
public final class IpInfoTool extends AbstractToolPlugin {

    public IpInfoTool() {
        super(
                "ip_info",
                "Classify an IP address into RFC scopes (private, loopback, link-local, etc.) and reverse-resolve it.",
                schema(requiredString("address"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "address");
        InetAddress address;
        try {
            address = InetAddress.getByName(input);
        } catch (UnknownHostException ex) {
            throw new IllegalArgumentException("Invalid address: " + ex.getMessage(), ex);
        }

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("input", input);
        output.put("address", address.getHostAddress());
        output.put("version", address instanceof Inet4Address ? 4 : address instanceof Inet6Address ? 6 : 0);
        output.put("hostName", address.getHostName());
        output.put("canonicalHostName", address.getCanonicalHostName());
        output.put("isLoopback", address.isLoopbackAddress());
        output.put("isLinkLocal", address.isLinkLocalAddress());
        output.put("isSiteLocal", address.isSiteLocalAddress());
        output.put("isMulticast", address.isMulticastAddress());
        output.put("isAnyLocal", address.isAnyLocalAddress());
        output.put("isMcGlobal", address.isMCGlobal());

        ArrayNode scopes = context.objectMapper().createArrayNode();
        for (String scope : classify(address)) {
            scopes.add(scope);
        }
        output.set("scopes", scopes);
        return pretty(context, output);
    }

    private static java.util.List<String> classify(InetAddress address) {
        java.util.List<String> tags = new java.util.ArrayList<>();
        if (address.isLoopbackAddress()) {
            tags.add("loopback");
        }
        if (address.isLinkLocalAddress()) {
            tags.add("link-local");
        }
        if (address.isMulticastAddress()) {
            tags.add("multicast");
        }
        if (address.isAnyLocalAddress()) {
            tags.add("any-local");
        }
        if (address instanceof Inet4Address ipv4) {
            byte[] bytes = ipv4.getAddress();
            int b0 = bytes[0] & 0xff;
            int b1 = bytes[1] & 0xff;
            if (b0 == 10) {
                tags.add("private-rfc1918");
            } else if (b0 == 172 && b1 >= 16 && b1 <= 31) {
                tags.add("private-rfc1918");
            } else if (b0 == 192 && b1 == 168) {
                tags.add("private-rfc1918");
            } else if (b0 == 100 && b1 >= 64 && b1 <= 127) {
                tags.add("cgnat-rfc6598");
            } else if (b0 == 169 && b1 == 254) {
                tags.add("link-local-rfc3927");
            } else if (b0 == 198 && (b1 == 18 || b1 == 19)) {
                tags.add("benchmark-rfc2544");
            } else if (b0 >= 224 && b0 < 240) {
                tags.add("multicast");
            } else if (b0 >= 240) {
                tags.add("reserved");
            } else if (b0 == 127) {
                tags.add("loopback-rfc1122");
            } else if (b0 == 0) {
                tags.add("this-network");
            } else {
                tags.add("public-unicast");
            }
        } else if (address instanceof Inet6Address) {
            byte[] bytes = address.getAddress();
            int b0 = bytes[0] & 0xff;
            if (b0 == 0xfc || b0 == 0xfd) {
                tags.add("unique-local-rfc4193");
            } else if ((b0 & 0xfe) == 0xfe && (bytes[1] & 0xc0) == 0x80) {
                tags.add("link-local-rfc4291");
            } else if (b0 == 0xff) {
                tags.add("multicast-rfc4291");
            } else if (allZeros(bytes, 0, 15) && bytes[15] == 0x01) {
                tags.add("loopback-rfc4291");
            } else if (allZeros(bytes, 0, 16)) {
                tags.add("unspecified");
            } else {
                tags.add("public-unicast");
            }
        }
        if (tags.isEmpty()) {
            tags.add("unknown");
        }
        return tags;
    }

    private static boolean allZeros(byte[] data, int start, int end) {
        for (int index = start; index < end; index++) {
            if (data[index] != 0) {
                return false;
            }
        }
        return true;
    }
}
