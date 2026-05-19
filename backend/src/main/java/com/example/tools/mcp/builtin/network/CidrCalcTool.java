package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/** Compute network ranges, masks, and membership for IPv4/IPv6 CIDR blocks. */
public final class CidrCalcTool extends AbstractToolPlugin {

    public CidrCalcTool() {
        super(
                "cidr_calc",
                "Compute network/broadcast/mask/host counts for a CIDR and optionally test membership of an IP.",
                schema(
                        requiredString("cidr"),
                        optionalString("contains")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String cidr = requiredText(arguments, "cidr");
        String testAddress = optionalText(arguments, "contains", "");

        int slash = cidr.indexOf('/');
        if (slash < 0) {
            throw new IllegalArgumentException("CIDR must include a prefix length: " + cidr);
        }
        String addressPart = cidr.substring(0, slash);
        int prefix;
        try {
            prefix = Integer.parseInt(cidr.substring(slash + 1));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid prefix in CIDR: " + cidr, ex);
        }
        InetAddress address;
        try {
            address = InetAddress.getByName(addressPart);
        } catch (UnknownHostException ex) {
            throw new IllegalArgumentException("Invalid address in CIDR: " + ex.getMessage(), ex);
        }
        byte[] raw = address.getAddress();
        int totalBits = raw.length * 8;
        if (prefix < 0 || prefix > totalBits) {
            throw new IllegalArgumentException("Prefix must be between 0 and " + totalBits);
        }

        byte[] mask = buildMask(totalBits, prefix);
        byte[] network = and(raw, mask);
        byte[] broadcast = or(network, not(mask));

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("input", cidr);
        output.put("version", raw.length == 4 ? 4 : 6);
        output.put("prefix", prefix);
        output.put("mask", inetToString(mask, raw.length));
        output.put("network", inetToString(network, raw.length));
        output.put("broadcast", inetToString(broadcast, raw.length));
        output.put("firstHost", firstHost(network, raw.length, prefix));
        output.put("lastHost", lastHost(broadcast, raw.length, prefix));
        BigInteger totalAddresses = BigInteger.ONE.shiftLeft(totalBits - prefix);
        output.put("totalAddresses", totalAddresses.toString());
        BigInteger usable = usableCount(totalAddresses, raw.length);
        output.put("usableHosts", usable.toString());

        if (!testAddress.isBlank()) {
            try {
                InetAddress probe = InetAddress.getByName(testAddress);
                byte[] probeBytes = probe.getAddress();
                if (probeBytes.length != raw.length) {
                    output.put("contains", false);
                    output.put("containsReason", "Address family mismatch");
                } else {
                    byte[] probeNetwork = and(probeBytes, mask);
                    output.put("contains", Arrays.equals(probeNetwork, network));
                }
            } catch (UnknownHostException ex) {
                output.put("contains", false);
                output.put("containsReason", ex.getMessage());
            }
        }
        return pretty(context, output);
    }

    private static byte[] buildMask(int totalBits, int prefix) {
        byte[] mask = new byte[totalBits / 8];
        for (int index = 0; index < mask.length; index++) {
            int bitIndex = index * 8;
            if (bitIndex + 8 <= prefix) {
                mask[index] = (byte) 0xff;
            } else if (bitIndex >= prefix) {
                mask[index] = 0;
            } else {
                int bits = prefix - bitIndex;
                mask[index] = (byte) ((0xff << (8 - bits)) & 0xff);
            }
        }
        return mask;
    }

    private static byte[] and(byte[] a, byte[] b) {
        byte[] out = new byte[a.length];
        for (int index = 0; index < a.length; index++) {
            out[index] = (byte) ((a[index] & b[index]) & 0xff);
        }
        return out;
    }

    private static byte[] or(byte[] a, byte[] b) {
        byte[] out = new byte[a.length];
        for (int index = 0; index < a.length; index++) {
            out[index] = (byte) ((a[index] | b[index]) & 0xff);
        }
        return out;
    }

    private static byte[] not(byte[] data) {
        byte[] out = new byte[data.length];
        for (int index = 0; index < data.length; index++) {
            out[index] = (byte) (~data[index] & 0xff);
        }
        return out;
    }

    private static String inetToString(byte[] bytes, int length) {
        try {
            byte[] padded = Arrays.copyOfRange(bytes, 0, length);
            return InetAddress.getByAddress(padded).getHostAddress();
        } catch (UnknownHostException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String firstHost(byte[] network, int length, int prefix) {
        if (length == 4 && prefix < 31) {
            byte[] copy = Arrays.copyOf(network, length);
            copy[length - 1] = (byte) (copy[length - 1] + 1);
            return inetToString(copy, length);
        }
        return inetToString(network, length);
    }

    private static String lastHost(byte[] broadcast, int length, int prefix) {
        if (length == 4 && prefix < 31) {
            byte[] copy = Arrays.copyOf(broadcast, length);
            copy[length - 1] = (byte) (copy[length - 1] - 1);
            return inetToString(copy, length);
        }
        return inetToString(broadcast, length);
    }

    private static BigInteger usableCount(BigInteger total, int addrLength) {
        if (addrLength == 4) {
            if (total.compareTo(BigInteger.valueOf(2)) <= 0) {
                return total;
            }
            return total.subtract(BigInteger.valueOf(2));
        }
        return total;
    }
}
