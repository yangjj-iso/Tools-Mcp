package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigInteger;
import java.net.InetAddress;

/** Split an IPv4 or IPv6 CIDR into equal-size subnets by a deeper prefix or by a count. */
public final class SubnetSplitTool extends AbstractToolPlugin {

    public SubnetSplitTool() {
        super(
                "subnet_split",
                "Split a CIDR into smaller equal-size subnets, either by target newPrefix or by count (rounded up to a power of two).",
                schema(
                        requiredString("cidr"),
                        optionalInteger("newPrefix"),
                        optionalInteger("count"),
                        optionalInteger("limit")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String cidr = requiredText(arguments, "cidr").trim();
        int slash = cidr.indexOf('/');
        if (slash < 0) {
            throw new IllegalArgumentException("cidr must include /prefix");
        }
        InetAddress base;
        int prefix;
        try {
            base = InetAddress.getByName(cidr.substring(0, slash));
            prefix = Integer.parseInt(cidr.substring(slash + 1));
        } catch (Exception ex) {
            throw new IllegalArgumentException("invalid CIDR: " + cidr);
        }
        int totalBits = base.getAddress().length * 8;
        if (prefix < 0 || prefix > totalBits) {
            throw new IllegalArgumentException("prefix out of range for address family");
        }
        int newPrefix = optionalInt(arguments, "newPrefix", -1);
        int count = optionalInt(arguments, "count", -1);
        if (newPrefix < 0 && count < 0) {
            throw new IllegalArgumentException("provide either newPrefix or count");
        }
        if (newPrefix < 0) {
            if (count <= 0) {
                throw new IllegalArgumentException("count must be positive");
            }
            int bits = 32 - Integer.numberOfLeadingZeros(count - 1);
            if (count == 1) {
                bits = 0;
            }
            newPrefix = prefix + bits;
        }
        if (newPrefix < prefix || newPrefix > totalBits) {
            throw new IllegalArgumentException("newPrefix must satisfy " + prefix + " <= newPrefix <= " + totalBits);
        }
        int limit = clamp(optionalInt(arguments, "limit", 256), 1, 4096);

        BigInteger network = new BigInteger(1, base.getAddress());
        BigInteger mask = BigInteger.ONE.shiftLeft(totalBits).subtract(BigInteger.ONE)
                .shiftLeft(totalBits - prefix).and(BigInteger.ONE.shiftLeft(totalBits).subtract(BigInteger.ONE));
        BigInteger normalized = network.and(mask);
        BigInteger step = BigInteger.ONE.shiftLeft(totalBits - newPrefix);
        BigInteger totalSubnets = BigInteger.ONE.shiftLeft(newPrefix - prefix);
        int emitted = totalSubnets.compareTo(BigInteger.valueOf(limit)) > 0 ? limit : totalSubnets.intValue();

        ObjectNode out = context.objectMapper().createObjectNode();
        out.put("cidr", cidr);
        out.put("newPrefix", newPrefix);
        out.put("totalSubnets", totalSubnets.toString());
        out.put("emitted", emitted);
        ArrayNode subnets = out.putArray("subnets");
        for (int i = 0; i < emitted; i++) {
            BigInteger addr = normalized.add(step.multiply(BigInteger.valueOf(i)));
            byte[] bytes = bigIntegerToBytes(addr, base.getAddress().length);
            try {
                subnets.add(InetAddress.getByAddress(bytes).getHostAddress() + "/" + newPrefix);
            } catch (Exception ex) {
                throw new IllegalStateException("subnet rendering failed: " + ex.getMessage(), ex);
            }
        }
        return pretty(context, out);
    }

    private static byte[] bigIntegerToBytes(BigInteger value, int length) {
        byte[] full = value.toByteArray();
        byte[] result = new byte[length];
        if (full.length <= length) {
            System.arraycopy(full, 0, result, length - full.length, full.length);
        } else {
            System.arraycopy(full, full.length - length, result, 0, length);
        }
        return result;
    }
}
