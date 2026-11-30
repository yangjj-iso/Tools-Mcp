package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;

/** RFC 6238 TOTP code generator. */
public final class OtpTotpGenerateTool extends AbstractToolPlugin {

    public OtpTotpGenerateTool() {
        super(
                "otp_totp_generate",
                "Generate an RFC 6238 TOTP code. Defaults: base32 secret, SHA1, 30s step, 6 digits, time=now.",
                schema(
                        requiredString("secret"),
                        optionalString("secretFormat"),
                        optionalString("hash"),
                        optionalInteger("digits"),
                        optionalInteger("stepSeconds"),
                        optionalInteger("timestampSeconds")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        byte[] secret = OtpUtil.decodeSecret(requiredText(arguments, "secret"),
                optionalText(arguments, "secretFormat", "base32"));
        String macAlg = OtpUtil.macAlgorithm(optionalText(arguments, "hash", "SHA1"));
        int digits = clamp(optionalInt(arguments, "digits", 6), 4, 10);
        int step = clamp(optionalInt(arguments, "stepSeconds", 30), 1, 3600);
        long timestamp = optionalLongValue(arguments, "timestampSeconds", Instant.now().getEpochSecond());
        long counter = timestamp / step;
        String otp = OtpUtil.hotp(secret, counter, digits, macAlg);

        ObjectNode out = context.objectMapper().createObjectNode();
        out.put("algorithm", "TOTP-" + macAlg.replace("Hmac", ""));
        out.put("digits", digits);
        out.put("stepSeconds", step);
        out.put("timestampSeconds", timestamp);
        out.put("counter", counter);
        out.put("otp", otp);
        out.put("expiresInSeconds", step - (timestamp % step));
        return pretty(context, out);
    }

    private static long optionalLongValue(JsonNode args, String name, long fallback) {
        JsonNode v = args.get(name);
        return v == null || v.isNull() ? fallback : v.asLong();
    }
}
