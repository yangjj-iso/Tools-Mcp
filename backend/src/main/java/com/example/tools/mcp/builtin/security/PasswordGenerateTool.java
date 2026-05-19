package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.optionalBoolean;
import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Generate strong random passwords with configurable policy. */
public final class PasswordGenerateTool extends AbstractToolPlugin {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String LOWER = "abcdefghijklmnopqrstuvwxyz";
    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String DIGITS = "0123456789";
    private static final String SYMBOLS = "!@#$%^&*()-_=+[]{};:,.<>/?";
    private static final String AMBIGUOUS = "Il1O0o";

    public PasswordGenerateTool() {
        super(
                "password_generate",
                "Generate strong random passwords with a configurable policy.",
                schema(
                        optionalInteger("length"),
                        optionalInteger("count"),
                        optionalBoolean("includeUpper"),
                        optionalBoolean("includeLower"),
                        optionalBoolean("includeDigits"),
                        optionalBoolean("includeSymbols"),
                        optionalBoolean("excludeAmbiguous"),
                        optionalString("extraChars")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        int length = clamp(optionalInt(arguments, "length", 20), 4, 4096);
        int count = clamp(optionalInt(arguments, "count", 1), 1, 100);
        boolean upper = optionalBooleanValue(arguments, "includeUpper", true);
        boolean lower = optionalBooleanValue(arguments, "includeLower", true);
        boolean digits = optionalBooleanValue(arguments, "includeDigits", true);
        boolean symbols = optionalBooleanValue(arguments, "includeSymbols", true);
        boolean excludeAmbiguous = optionalBooleanValue(arguments, "excludeAmbiguous", false);
        String extra = optionalText(arguments, "extraChars", "");

        List<String> pools = new ArrayList<>();
        if (lower) pools.add(filter(LOWER, excludeAmbiguous));
        if (upper) pools.add(filter(UPPER, excludeAmbiguous));
        if (digits) pools.add(filter(DIGITS, excludeAmbiguous));
        if (symbols) pools.add(filter(SYMBOLS, excludeAmbiguous));
        if (!extra.isBlank()) pools.add(extra);

        if (pools.isEmpty()) {
            throw new IllegalArgumentException("At least one character class must be enabled");
        }
        if (length < pools.size()) {
            throw new IllegalArgumentException("length must be >= number of enabled character classes (" + pools.size() + ")");
        }

        if (count == 1) {
            return generate(length, pools);
        }
        ArrayNode array = context.objectMapper().createArrayNode();
        for (int index = 0; index < count; index++) {
            array.add(generate(length, pools));
        }
        return pretty(context, array);
    }

    private static String filter(String input, boolean excludeAmbiguous) {
        if (!excludeAmbiguous) {
            return input;
        }
        StringBuilder sb = new StringBuilder(input.length());
        for (int index = 0; index < input.length(); index++) {
            char ch = input.charAt(index);
            if (AMBIGUOUS.indexOf(ch) < 0) {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static String generate(int length, List<String> pools) {
        List<Character> buffer = new ArrayList<>(length);
        for (String pool : pools) {
            buffer.add(pool.charAt(RANDOM.nextInt(pool.length())));
        }
        String combined = String.join("", pools);
        for (int index = pools.size(); index < length; index++) {
            buffer.add(combined.charAt(RANDOM.nextInt(combined.length())));
        }
        Collections.shuffle(buffer, RANDOM);
        StringBuilder out = new StringBuilder(length);
        for (Character ch : buffer) {
            out.append(ch);
        }
        return out.toString();
    }
}
