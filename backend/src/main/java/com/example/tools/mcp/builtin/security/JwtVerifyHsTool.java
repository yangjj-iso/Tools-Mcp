package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Verify a JWT signed with HS256, HS384, or HS512. */
public final class JwtVerifyHsTool extends AbstractToolPlugin {

    public JwtVerifyHsTool() {
        super(
                "jwt_verify_hs",
                "Verify a JWT signed with HS256/HS384/HS512 using a shared secret.",
                schema(
                        requiredString("token"),
                        requiredString("secret"),
                        optionalString("algorithm")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String token = requiredText(arguments, "token");
        String secret = requiredText(arguments, "secret");
        String algorithm = optionalText(arguments, "algorithm", "");
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("JWT must have three dot-separated parts");
        }
        ObjectNode header;
        ObjectNode payload;
        try {
            header = (ObjectNode) context.objectMapper().readTree(
                    new String(Base64.getUrlDecoder().decode(pad(parts[0])), StandardCharsets.UTF_8));
            payload = (ObjectNode) context.objectMapper().readTree(
                    new String(Base64.getUrlDecoder().decode(pad(parts[1])), StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid JWT structure: " + ex.getMessage(), ex);
        }
        String headerAlg = header.path("alg").asText("");
        if (algorithm.isBlank()) {
            algorithm = headerAlg;
        }
        String macAlgorithm = switch (algorithm.toUpperCase()) {
            case "HS256" -> "HmacSHA256";
            case "HS384" -> "HmacSHA384";
            case "HS512" -> "HmacSHA512";
            default -> throw new IllegalArgumentException("algorithm must be HS256, HS384, or HS512");
        };
        byte[] signature;
        try {
            signature = Base64.getUrlDecoder().decode(pad(parts[2]));
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid signature encoding: " + ex.getMessage(), ex);
        }
        byte[] expected;
        try {
            Mac mac = Mac.getInstance(macAlgorithm);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), macAlgorithm));
            expected = mac.doFinal((parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC failed: " + ex.getMessage(), ex);
        }
        boolean valid = java.security.MessageDigest.isEqual(signature, expected);

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("algorithm", algorithm);
        output.put("headerAlgorithm", headerAlg);
        output.put("signatureValid", valid);
        if (!headerAlg.equalsIgnoreCase(algorithm)) {
            output.put("algorithmMismatch", true);
        }
        long now = System.currentTimeMillis() / 1000L;
        long exp = payload.path("exp").asLong(0);
        long nbf = payload.path("nbf").asLong(0);
        if (exp > 0) {
            output.put("expired", now > exp);
            output.put("expiresAtEpoch", exp);
        }
        if (nbf > 0) {
            output.put("notBeforeReached", now >= nbf);
            output.put("notBeforeEpoch", nbf);
        }
        output.set("header", header);
        output.set("payload", payload);
        return pretty(context, output);
    }

    private static String pad(String value) {
        int remainder = value.length() % 4;
        if (remainder == 0) {
            return value;
        }
        if (remainder == 1) {
            throw new IllegalArgumentException("Invalid Base64URL length");
        }
        return value + "=".repeat(4 - remainder);
    }
}
