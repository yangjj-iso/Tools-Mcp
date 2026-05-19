package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.optionalString;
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

/** Verify an RSA signature against a SPKI PEM public key. */
public final class RsaVerifyTool extends AbstractToolPlugin {

    public RsaVerifyTool() {
        super(
                "rsa_verify",
                "Verify a base64 RSA signature against a UTF-8 message and SPKI PEM public key.",
                schema(
                        requiredString("message"),
                        requiredString("signatureBase64"),
                        requiredString("publicKeyPem"),
                        optionalString("algorithm")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String message = required(arguments, "message").asText();
        byte[] sig = Base64.getDecoder().decode(requiredText(arguments, "signatureBase64"));
        String pem = requiredText(arguments, "publicKeyPem");
        String algorithm = optionalText(arguments, "algorithm", "SHA256withRSA");
        try {
            PublicKey key = decodePublicKey(pem);
            Signature signature = Signature.getInstance(algorithm);
            signature.initVerify(key);
            signature.update(message.getBytes(StandardCharsets.UTF_8));
            ObjectNode output = context.objectMapper().createObjectNode();
            output.put("valid", signature.verify(sig));
            output.put("algorithm", algorithm);
            return pretty(context, output);
        } catch (Exception ex) {
            throw new IllegalStateException("RSA verify failed: " + ex.getMessage(), ex);
        }
    }

    private static PublicKey decodePublicKey(String pem) throws Exception {
        String body = pem.replaceAll("-----[^-]+-----", "").replaceAll("\\s+", "");
        byte[] decoded = Base64.getDecoder().decode(body);
        X509EncodedKeySpec spec = new X509EncodedKeySpec(decoded);
        return KeyFactory.getInstance("RSA").generatePublic(spec);
    }
}
