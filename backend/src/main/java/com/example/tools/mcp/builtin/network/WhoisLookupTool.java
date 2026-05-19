package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Query a WHOIS server over TCP/43. */
public final class WhoisLookupTool extends AbstractToolPlugin {

    private static final String DEFAULT_SERVER = "whois.iana.org";

    public WhoisLookupTool() {
        super(
                "whois_lookup",
                "Query a WHOIS server over TCP/43 and return the raw response.",
                schema(
                        requiredString("query"),
                        optionalString("server"),
                        optionalInteger("timeoutMs")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String query = requiredText(arguments, "query");
        String server = optionalText(arguments, "server", DEFAULT_SERVER);
        int timeoutMs = clamp(optionalInt(arguments, "timeoutMs", 5000), 500, 30000);

        String response = request(server, query, timeoutMs);

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("query", query);
        output.put("server", server);
        output.put("response", response);
        return pretty(context, output);
    }

    private static String request(String server, String query, int timeoutMs) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(server, 43), timeoutMs);
            socket.setSoTimeout(timeoutMs);
            OutputStream out = socket.getOutputStream();
            out.write((query + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder body = new StringBuilder();
                int bytes = 0;
                String line;
                while ((line = reader.readLine()) != null && bytes < 65536) {
                    body.append(line).append('\n');
                    bytes += line.length() + 1;
                }
                return body.toString();
            }
        } catch (IOException ex) {
            throw new IllegalStateException("WHOIS query failed: " + ex.getMessage(), ex);
        }
    }
}
