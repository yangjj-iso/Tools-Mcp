package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.optionalArray;
import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Scan a host for open TCP ports, bounded for safety. */
public final class TcpPortScanTool extends AbstractToolPlugin {

    private static final int MAX_PORTS = 1024;
    private static final int MAX_CONCURRENCY = 64;

    public TcpPortScanTool() {
        super(
                "tcp_port_scan",
                "Scan a host for open TCP ports (max 1024 per call, max concurrency 64).",
                schema(
                        requiredString("host"),
                        optionalInteger("startPort"),
                        optionalInteger("endPort"),
                        optionalArray("ports"),
                        optionalInteger("timeoutMs"),
                        optionalInteger("concurrency")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String host = requiredText(arguments, "host");
        int timeoutMs = clamp(optionalInt(arguments, "timeoutMs", 800), 100, 5000);
        int concurrency = clamp(optionalInt(arguments, "concurrency", 32), 1, MAX_CONCURRENCY);

        List<Integer> portList = collectPorts(arguments);
        if (portList.isEmpty()) {
            throw new IllegalArgumentException("No ports to scan. Provide 'ports' or 'startPort'/'endPort'.");
        }
        if (portList.size() > MAX_PORTS) {
            throw new IllegalArgumentException("Cannot scan more than " + MAX_PORTS + " ports per call");
        }

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("host", host);
        output.put("portsScanned", portList.size());
        output.put("timeoutMs", timeoutMs);
        output.put("concurrency", concurrency);

        ArrayNode open = context.objectMapper().createArrayNode();
        ArrayNode closed = context.objectMapper().createArrayNode();
        ArrayNode filtered = context.objectMapper().createArrayNode();

        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        try {
            List<Future<PortResult>> futures = new ArrayList<>(portList.size());
            for (int port : portList) {
                futures.add(executor.submit(() -> probe(host, port, timeoutMs)));
            }
            for (Future<PortResult> future : futures) {
                try {
                    PortResult result = future.get();
                    switch (result.state()) {
                        case "open" -> open.add(result.port());
                        case "filtered" -> filtered.add(result.port());
                        default -> closed.add(result.port());
                    }
                } catch (Exception ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Scan interrupted: " + ex.getMessage(), ex);
                }
            }
        } finally {
            executor.shutdownNow();
        }

        output.set("open", open);
        output.set("filtered", filtered);
        output.set("closedCount", context.objectMapper().getNodeFactory().numberNode(closed.size()));
        return pretty(context, output);
    }

    private static PortResult probe(String host, int port, int timeoutMs) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            return new PortResult(port, "open");
        } catch (java.net.SocketTimeoutException ex) {
            return new PortResult(port, "filtered");
        } catch (IOException ex) {
            return new PortResult(port, "closed");
        }
    }

    private static List<Integer> collectPorts(JsonNode arguments) {
        Set<Integer> ports = new LinkedHashSet<>();
        JsonNode portsArray = arguments.get("ports");
        if (portsArray != null && portsArray.isArray()) {
            for (JsonNode value : portsArray) {
                int port = value.asInt();
                ensureValidPort(port);
                ports.add(port);
            }
        }
        JsonNode startNode = arguments.get("startPort");
        JsonNode endNode = arguments.get("endPort");
        if (startNode != null && endNode != null && !startNode.isNull() && !endNode.isNull()) {
            int start = startNode.asInt();
            int end = endNode.asInt();
            ensureValidPort(start);
            ensureValidPort(end);
            if (start > end) {
                throw new IllegalArgumentException("startPort must be <= endPort");
            }
            for (int port = start; port <= end; port++) {
                ports.add(port);
            }
        }
        List<Integer> result = new ArrayList<>(ports);
        Collections.sort(result);
        return result;
    }

    private static void ensureValidPort(int port) {
        if (port <= 0 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535");
        }
    }

    private record PortResult(int port, String state) {
    }
}
