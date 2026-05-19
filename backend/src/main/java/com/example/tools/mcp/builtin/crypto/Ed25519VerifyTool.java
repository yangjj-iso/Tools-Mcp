package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/** Verify an Ed25519 signature against an SPKI PEM public key. */
public final class Ed25519VerifyTool extends AbstractToolPlugin {

    public Ed25519VerifyTool() {
        super(
                "ed25519_verify",
                "Verify a base64 Ed25519 signature for a UTF-8 message against an SPKI PEM public key.",
                schema(
                        requiredString("message"),
                        requiredString("signatureBase64"),
                        requiredString("publicKeyPem")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String message = required(arguments, "message").asText();
        String signatureBase64 = requiredText(arguments, "signatureBase64");
        String pem = requiredText(arguments, "publicKeyPem");
        ObjectNode out = context.objectMapper().createObjectNode();
        try {
            String body = pem.replaceAll("-----[^-]+-----", "").replaceAll("\\s+", "");
            byte[] decoded = Base64.getDecoder().decode(body);
            X509EncodedKeySpec spec = new X509EncodedKeySpec(decoded);
            PublicKey key = KeyFactory.getInstance("Ed25519").generatePublic(spec);
            Signature signature = Signature.getInstance("Ed25519");
            signature.initVerify(key);
            signature.update(message.getBytes(StandardCharsets.UTF_8));
            boolean valid = signature.verify(Base64.getDecoder().decode(signatureBase64));
            out.put("algorithm", "Ed25519");
            out.put("valid", valid);
        } catch (Exception ex) {
            out.put("algorithm", "Ed25519");
            out.put("valid", false);
            out.put("error", ex.getMessage());
        }
        return pretty(context, out);
    }
}
