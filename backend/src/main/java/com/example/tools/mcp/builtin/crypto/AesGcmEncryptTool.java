package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Encrypt a UTF-8 string with AES-GCM and return base64 ciphertext + IV. */
public final class AesGcmEncryptTool extends AbstractToolPlugin {

    private static final SecureRandom RANDOM = new SecureRandom();

    public AesGcmEncryptTool() {
        super(
                "aes_gcm_encrypt",
                "AES-256-GCM encrypt a UTF-8 plaintext. Key may be base64, hex, or UTF-8.",
                schema(
                        requiredString("plaintext"),
                        requiredString("key"),
                        optionalString("keyFormat"),
                        optionalString("aad")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String plaintext = required(arguments, "plaintext").asText();
        byte[] key = AesKeys.decode(requiredText(arguments, "key"), optionalText(arguments, "keyFormat", "utf8"));
        byte[] aad = optionalText(arguments, "aad", "").getBytes(StandardCharsets.UTF_8);
        byte[] iv = new byte[12];
        RANDOM.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            if (aad.length > 0) {
                cipher.updateAAD(aad);
            }
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            ObjectNode output = context.objectMapper().createObjectNode();
            output.put("ciphertextBase64", Base64.getEncoder().encodeToString(ciphertext));
            output.put("ivBase64", Base64.getEncoder().encodeToString(iv));
            output.put("tagBits", 128);
            output.put("algorithm", "AES/GCM/NoPadding");
            return pretty(context, output);
        } catch (Exception ex) {
            throw new IllegalStateException("AES-GCM encrypt failed: " + ex.getMessage(), ex);
        }
    }
}
