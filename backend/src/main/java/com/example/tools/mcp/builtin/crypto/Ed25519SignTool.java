package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/** Sign a message with an Ed25519 PKCS#8 PEM private key. */
public final class Ed25519SignTool extends AbstractToolPlugin {

    public Ed25519SignTool() {
        super(
                "ed25519_sign",
                "Sign a UTF-8 message with an Ed25519 PKCS#8 PEM private key. Returns base64 signature.",
                schema(
                        requiredString("message"),
                        requiredString("privateKeyPem")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String message = required(arguments, "message").asText();
        String pem = requiredText(arguments, "privateKeyPem");
        try {
            String body = pem.replaceAll("-----[^-]+-----", "").replaceAll("\\s+", "");
            byte[] decoded = Base64.getDecoder().decode(body);
            PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(decoded);
            PrivateKey key = KeyFactory.getInstance("Ed25519").generatePrivate(spec);
            Signature signature = Signature.getInstance("Ed25519");
            signature.initSign(key);
            signature.update(message.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signature.sign());
        } catch (Exception ex) {
            throw new IllegalStateException("Ed25519 sign failed: " + ex.getMessage(), ex);
        }
    }
}
