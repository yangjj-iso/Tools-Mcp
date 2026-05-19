package com.example.tools.mcp.builtin.encoding;

import java.util.Locale;

/** Minimal RFC 4648 Base32 implementation. */
final class Base32 {

    private static final char[] ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();
    private static final int[] DECODE = new int[128];

    static {
        for (int index = 0; index < DECODE.length; index++) {
            DECODE[index] = -1;
        }
        for (int index = 0; index < ALPHABET.length; index++) {
            DECODE[ALPHABET[index]] = index;
        }
    }

    private Base32() {
    }

    static String encode(byte[] data) {
        StringBuilder out = new StringBuilder((data.length + 4) / 5 * 8);
        int bitBuffer = 0;
        int bitsInBuffer = 0;
        for (byte value : data) {
            bitBuffer = (bitBuffer << 8) | (value & 0xff);
            bitsInBuffer += 8;
            while (bitsInBuffer >= 5) {
                int shift = bitsInBuffer - 5;
                int index = (bitBuffer >> shift) & 0x1f;
                bitBuffer &= (1 << shift) - 1;
                bitsInBuffer -= 5;
                out.append(ALPHABET[index]);
            }
        }
        if (bitsInBuffer > 0) {
            int index = (bitBuffer << (5 - bitsInBuffer)) & 0x1f;
            out.append(ALPHABET[index]);
        }
        while (out.length() % 8 != 0) {
            out.append('=');
        }
        return out.toString();
    }

    static byte[] decode(String value) {
        String cleaned = value.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        int padding = 0;
        while (cleaned.endsWith("=")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
            padding++;
        }
        if (padding > 6) {
            throw new IllegalArgumentException("Invalid base32 padding");
        }
        byte[] out = new byte[cleaned.length() * 5 / 8];
        int bitBuffer = 0;
        int bitsInBuffer = 0;
        int offset = 0;
        for (int index = 0; index < cleaned.length(); index++) {
            char ch = cleaned.charAt(index);
            int symbol = ch < DECODE.length ? DECODE[ch] : -1;
            if (symbol < 0) {
                throw new IllegalArgumentException("Invalid base32 character: " + ch);
            }
            bitBuffer = (bitBuffer << 5) | symbol;
            bitsInBuffer += 5;
            if (bitsInBuffer >= 8) {
                int shift = bitsInBuffer - 8;
                int byteValue = (bitBuffer >> shift) & 0xff;
                bitBuffer &= (1 << shift) - 1;
                bitsInBuffer -= 8;
                out[offset++] = (byte) byteValue;
            }
        }
        if (offset != out.length) {
            byte[] trimmed = new byte[offset];
            System.arraycopy(out, 0, trimmed, 0, offset);
            return trimmed;
        }
        return out;
    }
}
