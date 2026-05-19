package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Verify a PBKDF2 hash encoded by {@link Pbkdf2HashTool}. */
public final class Pbkdf2VerifyTool extends AbstractToolPlugin {

    public Pbkdf2VerifyTool() {
        super(
                "pbkdf2_verify",
                "Verify a password against an encoded PBKDF2 hash ($algorithm$iterations$salt$hash).",
                schema(
                        requiredString("password"),
                        requiredString("encoded")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String password = required(arguments, "password").asText();
        String encoded = requiredText(arguments, "encoded");
        String[] parts = encoded.split("\\$");
        if (parts.length != 5 || !parts[0].isEmpty()) {
            throw new IllegalArgumentException("encoded must be $algorithm$iterations$salt$hash");
        }
        String algorithm = Pbkdf2HashTool.normalize(parts[1]);
        int iterations = Integer.parseInt(parts[2]);
        byte[] salt = Base64.getDecoder().decode(padBase64(parts[3]));
        byte[] expected = Base64.getDecoder().decode(padBase64(parts[4]));
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(algorithm);
            byte[] hash = factory.generateSecret(
                    new PBEKeySpec(password.toCharArray(), salt, iterations, expected.length * 8)
            ).getEncoded();
            ObjectNode output = context.objectMapper().createObjectNode();
            output.put("valid", MessageDigest.isEqual(hash, expected));
            output.put("algorithm", algorithm);
            output.put("iterations", iterations);
            return pretty(context, output);
        } catch (Exception ex) {
            throw new IllegalStateException("PBKDF2 verify failed: " + ex.getMessage(), ex);
        }
    }

    private static String padBase64(String value) {
        int remainder = value.length() % 4;
        if (remainder == 0) {
            return value;
        }
        return value + "=".repeat(4 - remainder);
    }
}
