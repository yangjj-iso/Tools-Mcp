package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** RFC 4226 HOTP counter-based OTP generator. */
public final class OtpHotpGenerateTool extends AbstractToolPlugin {

    public OtpHotpGenerateTool() {
        super(
                "otp_hotp_generate",
                "Generate an RFC 4226 HOTP code for a given counter. Defaults: base32 secret, SHA1, 6 digits.",
                schema(
                        requiredString("secret"),
                        requiredString("counter"),
                        optionalString("secretFormat"),
                        optionalString("hash"),
                        optionalInteger("digits")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        byte[] secret = OtpUtil.decodeSecret(requiredText(arguments, "secret"),
                optionalText(arguments, "secretFormat", "base32"));
        long counter;
        try {
            counter = Long.parseLong(requiredText(arguments, "counter"));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("counter must be a long integer");
        }
        String macAlg = OtpUtil.macAlgorithm(optionalText(arguments, "hash", "SHA1"));
        int digits = clamp(optionalInt(arguments, "digits", 6), 4, 10);
        String otp = OtpUtil.hotp(secret, counter, digits, macAlg);

        ObjectNode out = context.objectMapper().createObjectNode();
        out.put("algorithm", "HOTP-" + macAlg.replace("Hmac", ""));
        out.put("counter", counter);
        out.put("digits", digits);
        out.put("otp", otp);
        return pretty(context, out);
    }
}
