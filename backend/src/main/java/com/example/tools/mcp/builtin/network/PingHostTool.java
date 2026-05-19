package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;

/** Ping a host using InetAddress#isReachable (ICMP echo, falls back to TCP/7). */
public final class PingHostTool extends AbstractToolPlugin {

    public PingHostTool() {
        super(
                "ping_host",
                "Send N ICMP echo/TCP probes to a host and report per-attempt latency.",
                schema(
                        requiredString("host"),
                        optionalInteger("count"),
                        optionalInteger("timeoutMs")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String host = requiredText(arguments, "host");
        int count = clamp(optionalInt(arguments, "count", 4), 1, 16);
        int timeoutMs = clamp(optionalInt(arguments, "timeoutMs", 1500), 100, 10000);

        InetAddress address;
        try {
            address = InetAddress.getByName(host);
        } catch (UnknownHostException ex) {
            throw new IllegalArgumentException("Cannot resolve host: " + host, ex);
        }

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("host", host);
        output.put("address", address.getHostAddress());
        output.put("count", count);
        output.put("timeoutMs", timeoutMs);

        ArrayNode attempts = context.objectMapper().createArrayNode();
        int success = 0;
        long totalElapsed = 0;
        long minElapsed = Long.MAX_VALUE;
        long maxElapsed = Long.MIN_VALUE;
        for (int index = 0; index < count; index++) {
            ObjectNode attempt = context.objectMapper().createObjectNode();
            long start = System.nanoTime();
            boolean reachable;
            try {
                reachable = address.isReachable(timeoutMs);
            } catch (IOException ex) {
                reachable = false;
            }
            long elapsed = (System.nanoTime() - start) / 1_000_000L;
            attempt.put("seq", index + 1);
            attempt.put("reachable", reachable);
            attempt.put("elapsedMs", elapsed);
            attempts.add(attempt);
            if (reachable) {
                success++;
                totalElapsed += elapsed;
                minElapsed = Math.min(minElapsed, elapsed);
                maxElapsed = Math.max(maxElapsed, elapsed);
            }
        }
        output.set("attempts", attempts);

        ObjectNode stats = context.objectMapper().createObjectNode();
        stats.put("sent", count);
        stats.put("received", success);
        stats.put("lossPercent", success == 0 ? 100.0 : (100.0 * (count - success)) / count);
        if (success > 0) {
            stats.put("minMs", minElapsed);
            stats.put("maxMs", maxElapsed);
            stats.put("avgMs", totalElapsed / (double) success);
        }
        output.set("summary", stats);
        return pretty(context, output);
    }
}
