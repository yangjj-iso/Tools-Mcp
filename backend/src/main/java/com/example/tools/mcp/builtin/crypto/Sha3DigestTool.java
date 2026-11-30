package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/** SHA-3 family digests (SHA3-224/256/384/512). */
public final class Sha3DigestTool extends AbstractToolPlugin {

    public Sha3DigestTool() {
        super(
                "sha3_digest",
                "Compute a SHA-3 family digest (SHA3-224/256/384/512). Inputs may be utf8/hex/base64.",
                schema(
                        requiredString("input"),
                        optionalString("algorithm"),
                        optionalString("inputFormat")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        String inputFormat = optionalText(arguments, "inputFormat", "utf8").toLowerCase(Locale.ROOT);
        String requested = optionalText(arguments, "algorithm", "SHA3-256").toUpperCase(Locale.ROOT);
        String algorithm = switch (requested) {
            case "SHA3-224", "SHA3_224" -> "SHA3-224";
            case "SHA3-256", "SHA3_256" -> "SHA3-256";
            case "SHA3-384", "SHA3_384" -> "SHA3-384";
            case "SHA3-512", "SHA3_512" -> "SHA3-512";
            default -> throw new IllegalArgumentException("algorithm must be SHA3-224/256/384/512");
        };
        byte[] data = switch (inputFormat) {
            case "utf8", "string" -> input.getBytes(StandardCharsets.UTF_8);
            case "hex" -> HexFormat.of().parseHex(input.replaceAll("\\s+", ""));
            case "base64" -> Base64.getDecoder().decode(input);
            default -> throw new IllegalArgumentException("inputFormat must be utf8, hex, or base64");
        };
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] out = digest.digest(data);
            ObjectNode result = context.objectMapper().createObjectNode();
            result.put("algorithm", algorithm);
            result.put("hex", HexFormat.of().formatHex(out));
            result.put("base64", Base64.getEncoder().encodeToString(out));
            return pretty(context, result);
        } catch (Exception ex) {
            throw new IllegalStateException(algorithm + " unavailable: " + ex.getMessage(), ex);
        }
    }
}
