package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.Inet6Address;
import java.net.InetAddress;

/** Expand an IPv6 address to its full 8-group form. */
public final class Ipv6ExpandTool extends AbstractToolPlugin {

    public Ipv6ExpandTool() {
        super(
                "ipv6_expand",
                "Expand an IPv6 address (e.g. 2001:db8::1) into its full 8-group / 32-hex-digit form.",
                schema(requiredString("address"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String address = requiredText(arguments, "address");
        try {
            InetAddress inet = InetAddress.getByName(address);
            if (!(inet instanceof Inet6Address)) {
                throw new IllegalArgumentException("address is not an IPv6 address: " + address);
            }
            byte[] bytes = inet.getAddress();
            StringBuilder full = new StringBuilder();
            StringBuilder compact = new StringBuilder();
            for (int i = 0; i < 16; i += 2) {
                int group = ((bytes[i] & 0xFF) << 8) | (bytes[i + 1] & 0xFF);
                if (i > 0) {
                    full.append(':');
                    compact.append(':');
                }
                full.append(String.format("%04x", group));
                compact.append(Integer.toHexString(group));
            }
            ObjectNode out = context.objectMapper().createObjectNode();
            out.put("input", address);
            out.put("expanded", full.toString());
            out.put("compact", compact.toString());
            out.put("hostAddress", inet.getHostAddress());
            return pretty(context, out);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("invalid IPv6 address: " + address, ex);
        }
    }
}
