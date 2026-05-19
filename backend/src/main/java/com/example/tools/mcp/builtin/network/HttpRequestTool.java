package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.optionalBoolean;
import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalObject;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

/** Perform a single HTTP request with bounded timeout and response size. */
public final class HttpRequestTool extends AbstractToolPlugin {

    private static final int MAX_BODY_BYTES = 1024 * 1024;

    public HttpRequestTool() {
        super(
                "http_request",
                "Perform an HTTP request and return status, headers, and body (max 1 MiB).",
                schema(
                        requiredString("url"),
                        optionalString("method"),
                        optionalObject("headers"),
                        optionalString("body"),
                        optionalInteger("timeoutMs"),
                        optionalBoolean("followRedirects")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        URI uri = parseUri(requiredText(arguments, "url"));
        String method = optionalText(arguments, "method", "GET").toUpperCase(Locale.ROOT);
        int timeoutMs = clamp(optionalInt(arguments, "timeoutMs", 5000), 100, 30000);
        boolean followRedirects = optionalBooleanValue(arguments, "followRedirects", true);

        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofMillis(timeoutMs));

        JsonNode headers = arguments.get("headers");
        if (headers != null && headers.isObject()) {
            headers.fields().forEachRemaining(entry -> {
                String value = entry.getValue().isNull() ? "" : entry.getValue().asText();
                builder.header(entry.getKey(), value);
            });
        }

        BodyPublisher bodyPublisher = bodyPublisher(arguments);
        builder.method(method, bodyPublisher);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(timeoutMs))
                .followRedirects(followRedirects ? Redirect.NORMAL : Redirect.NEVER)
                .build();

        long start = System.nanoTime();
        try {
            HttpResponse<byte[]> response = client.send(builder.build(), BodyHandlers.ofByteArray());
            long elapsed = (System.nanoTime() - start) / 1_000_000L;
            return pretty(context, render(context, response, elapsed));
        } catch (Exception ex) {
            throw new IllegalStateException("HTTP request failed: " + ex.getMessage(), ex);
        }
    }

    private static URI parseUri(String value) {
        try {
            URI uri = URI.create(value);
            if (uri.getScheme() == null || !(uri.getScheme().equals("http") || uri.getScheme().equals("https"))) {
                throw new IllegalArgumentException("url scheme must be http or https");
            }
            return uri;
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid url: " + ex.getMessage(), ex);
        }
    }

    private static BodyPublisher bodyPublisher(JsonNode arguments) {
        JsonNode body = arguments.get("body");
        if (body == null || body.isNull() || body.asText().isEmpty()) {
            return BodyPublishers.noBody();
        }
        return BodyPublishers.ofString(body.asText(), StandardCharsets.UTF_8);
    }

    private static ObjectNode render(ToolContext context, HttpResponse<byte[]> response, long elapsedMs) {
        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("status", response.statusCode());
        output.put("elapsedMs", elapsedMs);
        output.put("finalUrl", response.uri().toString());

        ObjectNode headersNode = context.objectMapper().createObjectNode();
        HttpHeaders headers = response.headers();
        headers.map().forEach((name, values) -> {
            ArrayNode array = context.objectMapper().createArrayNode();
            for (String value : values) {
                array.add(value);
            }
            headersNode.set(name, array);
        });
        output.set("headers", headersNode);

        byte[] body = response.body() == null ? new byte[0] : response.body();
        boolean truncated = body.length > MAX_BODY_BYTES;
        byte[] effective = truncated ? slice(body, MAX_BODY_BYTES) : body;
        output.put("bodyLength", body.length);
        output.put("truncated", truncated);

        String contentType = firstHeader(headers, "content-type").toLowerCase(Locale.ROOT);
        boolean textual = contentType.startsWith("text/")
                || contentType.contains("json")
                || contentType.contains("xml")
                || contentType.contains("javascript")
                || contentType.contains("yaml")
                || contentType.contains("plain")
                || contentType.contains("html");
        if (textual) {
            output.put("body", new String(effective, StandardCharsets.UTF_8));
        } else {
            output.put("bodyBase64", java.util.Base64.getEncoder().encodeToString(effective));
        }
        return output;
    }

    private static byte[] slice(byte[] data, int length) {
        byte[] out = new byte[length];
        System.arraycopy(data, 0, out, 0, length);
        return out;
    }

    private static String firstHeader(HttpHeaders headers, String name) {
        List<String> values = headers.allValues(name);
        return values.isEmpty() ? "" : values.get(0);
    }
}
