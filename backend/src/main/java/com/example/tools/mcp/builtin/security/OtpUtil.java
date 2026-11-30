package com.example.tools.mcp.builtin.security;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Shared helpers for RFC 4226 / 6238 OTP generation. */
final class OtpUtil {

    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private OtpUtil() {
    }

    static byte[] decodeSecret(String value, String format) {
        String normalized = (format == null ? "base32" : format).toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "base32" -> base32Decode(value);
            case "base64" -> Base64.getDecoder().decode(value);
            case "hex" -> HexFormat.of().parseHex(value.replaceAll("\\s+", ""));
            case "utf8", "string" -> value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            default -> throw new IllegalArgumentException("secretFormat must be base32, base64, hex, or utf8");
        };
    }

    static String macAlgorithm(String hash) {
        String h = (hash == null ? "SHA1" : hash).toUpperCase(Locale.ROOT);
        return switch (h) {
            case "SHA1", "SHA-1" -> "HmacSHA1";
            case "SHA256", "SHA-256" -> "HmacSHA256";
            case "SHA512", "SHA-512" -> "HmacSHA512";
            default -> throw new IllegalArgumentException("hash must be SHA1, SHA256, or SHA512");
        };
    }

    static String hotp(byte[] secret, long counter, int digits, String macAlg) {
        try {
            byte[] counterBytes = ByteBuffer.allocate(Long.BYTES).putLong(counter).array();
            Mac mac = Mac.getInstance(macAlg);
            mac.init(new SecretKeySpec(secret, macAlg));
            byte[] hmac = mac.doFinal(counterBytes);
            int offset = hmac[hmac.length - 1] & 0x0F;
            int binary = ((hmac[offset] & 0x7F) << 24)
                    | ((hmac[offset + 1] & 0xFF) << 16)
                    | ((hmac[offset + 2] & 0xFF) << 8)
                    | (hmac[offset + 3] & 0xFF);
            int modulus = (int) Math.pow(10, digits);
            int otp = binary % modulus;
            return String.format("%0" + digits + "d", otp);
        } catch (Exception ex) {
            throw new IllegalStateException("HOTP generation failed: " + ex.getMessage(), ex);
        }
    }

    private static byte[] base32Decode(String input) {
        String s = input.toUpperCase(Locale.ROOT).replaceAll("\\s+", "").replaceAll("=+$", "");
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int buffer = 0;
        int bits = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int v = BASE32_ALPHABET.indexOf(c);
            if (v < 0) {
                throw new IllegalArgumentException("invalid base32 character: " + c);
            }
            buffer = (buffer << 5) | v;
            bits += 5;
            if (bits >= 8) {
                bits -= 8;
                out.write((buffer >> bits) & 0xFF);
            }
        }
        return out.toByteArray();
    }
}
