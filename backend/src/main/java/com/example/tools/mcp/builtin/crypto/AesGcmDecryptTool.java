package com.example.tools.mcp.builtin.crypto;

import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Decrypt AES-GCM ciphertext encoded as base64. */
public final class AesGcmDecryptTool extends AbstractToolPlugin {

    public AesGcmDecryptTool() {
        super(
                "aes_gcm_decrypt",
                "AES-256-GCM decrypt. Ciphertext and IV must be base64. Returns UTF-8 plaintext.",
                schema(
                        requiredString("ciphertextBase64"),
                        requiredString("ivBase64"),
                        requiredString("key"),
                        optionalString("keyFormat"),
                        optionalString("aad")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        byte[] ciphertext = Base64.getDecoder().decode(requiredText(arguments, "ciphertextBase64"));
        byte[] iv = Base64.getDecoder().decode(requiredText(arguments, "ivBase64"));
        byte[] key = AesKeys.decode(requiredText(arguments, "key"), optionalText(arguments, "keyFormat", "utf8"));
        byte[] aad = optionalText(arguments, "aad", "").getBytes(StandardCharsets.UTF_8);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            if (aad.length > 0) {
                cipher.updateAAD(aad);
            }
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("AES-GCM decrypt failed: " + ex.getMessage(), ex);
        }
    }
}
