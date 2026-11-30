package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

/** Generate an Ed25519 key pair and return PEM-encoded keys (PKCS#8 / SPKI). */
public final class Ed25519KeygenTool extends AbstractToolPlugin {

    public Ed25519KeygenTool() {
        super(
                "ed25519_keygen",
                "Generate an Ed25519 key pair and emit PKCS#8 / SPKI PEM.",
                schema()
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("Ed25519");
            KeyPair pair = generator.generateKeyPair();
            ObjectNode output = context.objectMapper().createObjectNode();
            output.put("algorithm", "Ed25519");
            output.put("privateKeyPem", pem("PRIVATE KEY", pair.getPrivate().getEncoded()));
            output.put("publicKeyPem", pem("PUBLIC KEY", pair.getPublic().getEncoded()));
            return pretty(context, output);
        } catch (Exception ex) {
            throw new IllegalStateException("Ed25519 keygen failed: " + ex.getMessage(), ex);
        }
    }

    private static String pem(String label, byte[] der) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der);
        return "-----BEGIN " + label + "-----\n" + body + "\n-----END " + label + "-----\n";
    }
}
