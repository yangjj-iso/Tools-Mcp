package com.example.tools.mcp.builtin.crypto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/** Helpers for decoding AES key material from user-supplied formats. */
final class AesKeys {

    private AesKeys() {
    }

    static byte[] decode(String value, String format) {
        String normalized = format == null ? "utf8" : format.toLowerCase(Locale.ROOT);
        byte[] raw = switch (normalized) {
            case "base64" -> Base64.getDecoder().decode(value);
            case "hex" -> HexFormat.of().parseHex(value.replaceAll("\\s+", ""));
            case "utf8", "string", "passphrase" -> sha256(value);
            default -> throw new IllegalArgumentException("keyFormat must be base64, hex, or utf8");
        };
        if (raw.length == 16 || raw.length == 24 || raw.length == 32) {
            return raw;
        }
        if (normalized.equals("base64") || normalized.equals("hex")) {
            throw new IllegalArgumentException("AES key must be 16, 24, or 32 bytes (got " + raw.length + ")");
        }
        return raw;
    }

    private static byte[] sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable: " + ex.getMessage(), ex);
        }
    }
}
