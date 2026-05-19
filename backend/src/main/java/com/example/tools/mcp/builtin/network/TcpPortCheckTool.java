package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.optionalBoolean;
import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.requiredInteger;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Check whether a single TCP port is reachable and optionally grab the banner. */
public final class TcpPortCheckTool extends AbstractToolPlugin {

    public TcpPortCheckTool() {
        super(
                "tcp_port_check",
                "Probe a single TCP port and optionally read the banner.",
                schema(
                        requiredString("host"),
                        requiredInteger("port"),
                        optionalInteger("timeoutMs"),
                        optionalBoolean("readBanner")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String host = requiredText(arguments, "host");
        int port = required(arguments, "port").asInt();
        if (port <= 0 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535");
        }
        int timeoutMs = clamp(optionalInt(arguments, "timeoutMs", 1500), 100, 15000);
        boolean readBanner = optionalBooleanValue(arguments, "readBanner", false);

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("host", host);
        output.put("port", port);
        output.put("timeoutMs", timeoutMs);

        long start = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            long elapsed = (System.nanoTime() - start) / 1_000_000L;
            output.put("open", true);
            output.put("elapsedMs", elapsed);
            if (readBanner) {
                output.put("banner", readBanner(socket, timeoutMs));
            }
        } catch (IOException ex) {
            long elapsed = (System.nanoTime() - start) / 1_000_000L;
            output.put("open", false);
            output.put("elapsedMs", elapsed);
            output.put("error", ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
        return pretty(context, output);
    }

    private static String readBanner(Socket socket, int timeoutMs) {
        try {
            socket.setSoTimeout(timeoutMs);
            InputStream stream = socket.getInputStream();
            byte[] buffer = new byte[512];
            int read = stream.read(buffer);
            if (read <= 0) {
                return "";
            }
            String banner = new String(buffer, 0, read, StandardCharsets.UTF_8);
            return banner.replace("\r", "").trim();
        } catch (IOException ex) {
            return "";
        }
    }
}
