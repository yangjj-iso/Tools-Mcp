package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** HKDF-Extract-and-Expand (RFC 5869) using HMAC-SHA1/256/384/512. */
public final class HkdfDeriveTool extends AbstractToolPlugin {

    public HkdfDeriveTool() {
        super(
                "hkdf_derive",
                "Derive a key using HKDF (RFC 5869). Inputs accept utf8/hex/base64 via *Format fields.",
                schema(
                        requiredString("ikm"),
                        optionalString("ikmFormat"),
                        optionalString("salt"),
                        optionalString("saltFormat"),
                        optionalString("info"),
                        optionalString("infoFormat"),
                        optionalString("hash"),
                        optionalInteger("length")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        byte[] ikm = decode(requiredText(arguments, "ikm"), optionalText(arguments, "ikmFormat", "utf8"));
        byte[] salt = decode(optionalText(arguments, "salt", ""), optionalText(arguments, "saltFormat", "utf8"));
        byte[] info = decode(optionalText(arguments, "info", ""), optionalText(arguments, "infoFormat", "utf8"));
        String hash = optionalText(arguments, "hash", "SHA-256").toUpperCase(Locale.ROOT);
        String macAlg = switch (hash) {
            case "SHA-1", "SHA1" -> "HmacSHA1";
            case "SHA-256", "SHA256" -> "HmacSHA256";
            case "SHA-384", "SHA384" -> "HmacSHA384";
            case "SHA-512", "SHA512" -> "HmacSHA512";
            default -> throw new IllegalArgumentException("hash must be SHA-1/256/384/512");
        };
        int hashLen = switch (macAlg) {
            case "HmacSHA1" -> 20;
            case "HmacSHA256" -> 32;
            case "HmacSHA384" -> 48;
            default -> 64;
        };
        int length = clamp(optionalInt(arguments, "length", hashLen), 1, 255 * hashLen);

        try {
            if (salt.length == 0) {
                salt = new byte[hashLen];
            }
            // Extract: prk = HMAC(salt, ikm)
            Mac mac = Mac.getInstance(macAlg);
            mac.init(new SecretKeySpec(salt, macAlg));
            byte[] prk = mac.doFinal(ikm);

            // Expand
            byte[] okm = new byte[length];
            byte[] t = new byte[0];
            int pos = 0;
            for (int i = 1; pos < length; i++) {
                mac.reset();
                mac.init(new SecretKeySpec(prk, macAlg));
                mac.update(t);
                mac.update(info);
                mac.update((byte) i);
                t = mac.doFinal();
                int copy = Math.min(t.length, length - pos);
                System.arraycopy(t, 0, okm, pos, copy);
                pos += copy;
            }
            ObjectNode out = context.objectMapper().createObjectNode();
            out.put("algorithm", "HKDF-" + macAlg.replace("Hmac", ""));
            out.put("length", length);
            out.put("prkBase64", Base64.getEncoder().encodeToString(prk));
            out.put("okmBase64", Base64.getEncoder().encodeToString(okm));
            out.put("okmHex", HexFormat.of().formatHex(okm));
            return pretty(context, out);
        } catch (Exception ex) {
            throw new IllegalStateException("HKDF derivation failed: " + ex.getMessage(), ex);
        }
    }

    private static byte[] decode(String value, String format) {
        if (value == null) {
            return new byte[0];
        }
        String normalized = format.toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "base64" -> value.isEmpty() ? new byte[0] : Base64.getDecoder().decode(value);
            case "hex" -> value.isEmpty() ? new byte[0] : HexFormat.of().parseHex(value.replaceAll("\\s+", ""));
            case "utf8", "string" -> value.getBytes(StandardCharsets.UTF_8);
            default -> throw new IllegalArgumentException("format must be utf8, hex, or base64");
        };
    }
}
