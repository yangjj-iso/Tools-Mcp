package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.Inet6Address;
import java.net.InetAddress;

/** Compress an IPv6 address to its canonical RFC 5952 short form. */
public final class Ipv6CompressTool extends AbstractToolPlugin {

    public Ipv6CompressTool() {
        super(
                "ipv6_compress",
                "Compress an IPv6 address to its canonical RFC 5952 short form (longest run of zeros => ::).",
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
            int[] groups = new int[8];
            for (int i = 0; i < 8; i++) {
                groups[i] = ((bytes[i * 2] & 0xFF) << 8) | (bytes[i * 2 + 1] & 0xFF);
            }
            int bestStart = -1;
            int bestLen = 0;
            int curStart = -1;
            int curLen = 0;
            for (int i = 0; i < 8; i++) {
                if (groups[i] == 0) {
                    if (curStart < 0) {
                        curStart = i;
                        curLen = 1;
                    } else {
                        curLen++;
                    }
                    if (curLen > bestLen && curLen >= 2) {
                        bestLen = curLen;
                        bestStart = curStart;
                    }
                } else {
                    curStart = -1;
                    curLen = 0;
                }
            }
            StringBuilder compressed = new StringBuilder();
            int i = 0;
            while (i < 8) {
                if (i == bestStart) {
                    compressed.append("::");
                    i += bestLen;
                    if (i >= 8) {
                        break;
                    }
                    continue;
                }
                if (compressed.length() > 0 && !compressed.toString().endsWith(":")) {
                    compressed.append(':');
                }
                compressed.append(Integer.toHexString(groups[i]));
                i++;
            }
            ObjectNode out = context.objectMapper().createObjectNode();
            out.put("input", address);
            out.put("compressed", compressed.toString());
            out.put("hostAddress", inet.getHostAddress());
            return pretty(context, out);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("invalid IPv6 address: " + address, ex);
        }
    }
}
