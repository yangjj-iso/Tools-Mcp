package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Decode PEM-encoded blocks and report their types/payload sizes. */
public final class PemDecodeTool extends AbstractToolPlugin {

    private static final Pattern PEM = Pattern.compile(
            "-----BEGIN ([A-Z0-9 ]+)-----([\\s\\S]*?)-----END \\1-----",
            Pattern.MULTILINE
    );

    public PemDecodeTool() {
        super(
                "pem_decode",
                "Identify and decode each PEM block in the input.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        Matcher matcher = PEM.matcher(input);

        ObjectNode output = context.objectMapper().createObjectNode();
        ArrayNode blocks = context.objectMapper().createArrayNode();
        int count = 0;
        while (matcher.find()) {
            ObjectNode block = context.objectMapper().createObjectNode();
            String label = matcher.group(1).trim();
            String body = matcher.group(2).replaceAll("\\s+", "");
            block.put("label", label);
            block.put("base64", body);
            try {
                byte[] decoded = Base64.getDecoder().decode(body);
                block.put("bytes", decoded.length);
                block.put("hexPreview", java.util.HexFormat.of().formatHex(decoded, 0, Math.min(decoded.length, 32)));
            } catch (IllegalArgumentException ex) {
                block.put("error", "Invalid base64: " + ex.getMessage());
            }
            blocks.add(block);
            count++;
        }
        output.put("count", count);
        output.set("blocks", blocks);
        return pretty(context, output);
    }
}
