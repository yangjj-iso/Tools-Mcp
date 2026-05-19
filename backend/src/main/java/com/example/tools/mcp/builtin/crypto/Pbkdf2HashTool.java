package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Compute a PBKDF2-HMAC-SHA256 hash, returning salt/iterations/hash. */
public final class Pbkdf2HashTool extends AbstractToolPlugin {

    private static final SecureRandom RANDOM = new SecureRandom();

    public Pbkdf2HashTool() {
        super(
                "pbkdf2_hash",
                "Derive a PBKDF2 hash. Returns base64 salt, iterations, key length, and derived hash.",
                schema(
                        requiredString("password"),
                        optionalString("algorithm"),
                        optionalInteger("iterations"),
                        optionalInteger("keyLengthBits"),
                        optionalString("saltBase64")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String password = required(arguments, "password").asText();
        String algorithm = normalize(optionalText(arguments, "algorithm", "PBKDF2WithHmacSHA256"));
        int iterations = clamp(optionalInt(arguments, "iterations", 210_000), 1_000, 2_000_000);
        int keyLength = clamp(optionalInt(arguments, "keyLengthBits", 256), 64, 1024);
        String saltInput = optionalText(arguments, "saltBase64", "");

        byte[] salt;
        if (saltInput.isBlank()) {
            salt = new byte[16];
            RANDOM.nextBytes(salt);
        } else {
            salt = Base64.getDecoder().decode(saltInput);
        }
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(algorithm);
            byte[] hash = factory.generateSecret(new PBEKeySpec(password.toCharArray(), salt, iterations, keyLength))
                    .getEncoded();
            ObjectNode output = context.objectMapper().createObjectNode();
            output.put("algorithm", algorithm);
            output.put("iterations", iterations);
            output.put("keyLengthBits", keyLength);
            output.put("saltBase64", Base64.getEncoder().encodeToString(salt));
            output.put("hashBase64", Base64.getEncoder().encodeToString(hash));
            output.put("encoded", encoded(algorithm, iterations, salt, hash));
            return pretty(context, output);
        } catch (Exception ex) {
            throw new IllegalStateException("PBKDF2 failed: " + ex.getMessage(), ex);
        }
    }

    static String encoded(String algorithm, int iterations, byte[] salt, byte[] hash) {
        return "$" + algorithm + "$" + iterations + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    static String normalize(String input) {
        return switch (input.toUpperCase()) {
            case "SHA1", "PBKDF2WITHHMACSHA1" -> "PBKDF2WithHmacSHA1";
            case "SHA256", "PBKDF2WITHHMACSHA256" -> "PBKDF2WithHmacSHA256";
            case "SHA512", "PBKDF2WITHHMACSHA512" -> "PBKDF2WithHmacSHA512";
            default -> throw new IllegalArgumentException("algorithm must be PBKDF2WithHmacSHA1/256/512");
        };
    }
}
