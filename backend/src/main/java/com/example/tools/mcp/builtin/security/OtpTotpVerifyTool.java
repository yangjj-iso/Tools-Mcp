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

/** Verify a TOTP code with a configurable forward/backward window. */
public final class OtpTotpVerifyTool extends AbstractToolPlugin {

    public OtpTotpVerifyTool() {
        super(
                "otp_totp_verify",
                "Verify an RFC 6238 TOTP code, scanning a configurable ±window of steps around the current time.",
                schema(
                        requiredString("secret"),
                        requiredString("otp"),
                        optionalString("secretFormat"),
                        optionalString("hash"),
                        optionalInteger("digits"),
                        optionalInteger("stepSeconds"),
                        optionalInteger("window"),
                        optionalInteger("timestampSeconds")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        byte[] secret = OtpUtil.decodeSecret(requiredText(arguments, "secret"),
                optionalText(arguments, "secretFormat", "base32"));
        String target = requiredText(arguments, "otp").trim();
        String macAlg = OtpUtil.macAlgorithm(optionalText(arguments, "hash", "SHA1"));
        int digits = clamp(optionalInt(arguments, "digits", target.length() == 0 ? 6 : target.length()), 4, 10);
        int step = clamp(optionalInt(arguments, "stepSeconds", 30), 1, 3600);
        int window = clamp(optionalInt(arguments, "window", 1), 0, 30);
        long timestamp = optionalLongValue(arguments, "timestampSeconds", Instant.now().getEpochSecond());
        long counter = timestamp / step;

        boolean valid = false;
        int matchedOffset = 0;
        for (int delta = -window; delta <= window; delta++) {
            String candidate = OtpUtil.hotp(secret, counter + delta, digits, macAlg);
            if (constantTimeEquals(candidate, target)) {
                valid = true;
                matchedOffset = delta;
                break;
            }
        }
        ObjectNode out = context.objectMapper().createObjectNode();
        out.put("algorithm", "TOTP-" + macAlg.replace("Hmac", ""));
        out.put("valid", valid);
        out.put("window", window);
        out.put("matchedOffsetSteps", valid ? matchedOffset : 0);
        out.put("counter", counter);
        return pretty(context, out);
    }

    private static long optionalLongValue(JsonNode args, String name, long fallback) {
        JsonNode v = args.get(name);
        return v == null || v.isNull() ? fallback : v.asLong();
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        int r = 0;
        for (int i = 0; i < a.length(); i++) {
            r |= a.charAt(i) ^ b.charAt(i);
        }
        return r == 0;
    }
}
