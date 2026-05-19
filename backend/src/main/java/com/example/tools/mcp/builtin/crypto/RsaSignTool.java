package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.optionalString;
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

/** Sign data with an RSA PKCS#8 PEM private key. */
public final class RsaSignTool extends AbstractToolPlugin {

    public RsaSignTool() {
        super(
                "rsa_sign",
                "Sign a UTF-8 message with an RSA PKCS#8 PEM private key. Returns base64 signature.",
                schema(
                        requiredString("message"),
                        requiredString("privateKeyPem"),
                        optionalString("algorithm")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String message = required(arguments, "message").asText();
        String pem = requiredText(arguments, "privateKeyPem");
        String algorithm = optionalText(arguments, "algorithm", "SHA256withRSA");
        try {
            PrivateKey key = decodePrivateKey(pem);
            Signature signature = Signature.getInstance(algorithm);
            signature.initSign(key);
            signature.update(message.getBytes(StandardCharsets.UTF_8));
            byte[] sig = signature.sign();
            return Base64.getEncoder().encodeToString(sig);
        } catch (Exception ex) {
            throw new IllegalStateException("RSA sign failed: " + ex.getMessage(), ex);
        }
    }

    static PrivateKey decodePrivateKey(String pem) throws Exception {
        String body = pem.replaceAll("-----[^-]+-----", "").replaceAll("\\s+", "");
        byte[] decoded = Base64.getDecoder().decode(body);
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(decoded);
        return KeyFactory.getInstance("RSA").generatePrivate(spec);
    }
}
