package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

/** Generate an RSA key pair and return PEM-encoded keys. */
public final class RsaKeygenTool extends AbstractToolPlugin {

    public RsaKeygenTool() {
        super(
                "rsa_keygen",
                "Generate an RSA key pair (2048/3072/4096 bits) and emit PKCS#8/SPKI PEM.",
                schema(optionalInteger("bits"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        int bits = optionalInt(arguments, "bits", 2048);
        if (bits != 2048 && bits != 3072 && bits != 4096) {
            throw new IllegalArgumentException("bits must be 2048, 3072, or 4096");
        }
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(bits);
            KeyPair pair = generator.generateKeyPair();
            ObjectNode output = context.objectMapper().createObjectNode();
            output.put("algorithm", "RSA");
            output.put("bits", bits);
            output.put("privateKeyPem", pem("PRIVATE KEY", pair.getPrivate().getEncoded()));
            output.put("publicKeyPem", pem("PUBLIC KEY", pair.getPublic().getEncoded()));
            return pretty(context, output);
        } catch (Exception ex) {
            throw new IllegalStateException("RSA keygen failed: " + ex.getMessage(), ex);
        }
    }

    private static String pem(String label, byte[] der) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der);
        return "-----BEGIN " + label + "-----\n" + body + "\n-----END " + label + "-----\n";
    }
}
