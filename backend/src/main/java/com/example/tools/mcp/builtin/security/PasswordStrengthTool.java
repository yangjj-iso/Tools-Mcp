package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Heuristic password strength evaluator. */
public final class PasswordStrengthTool extends AbstractToolPlugin {

    private static final Set<String> COMMON = Set.of(
            "password", "123456", "12345678", "qwerty", "admin", "letmein", "welcome",
            "root", "iloveyou", "abc123", "password1", "passw0rd", "111111", "000000",
            "monkey", "dragon", "sunshine", "master"
    );

    public PasswordStrengthTool() {
        super(
                "password_strength",
                "Estimate password strength (entropy, character classes, common patterns).",
                schema(requiredString("password"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String password = required(arguments, "password").asText();
        if (password == null) {
            password = "";
        }
        int length = password.length();
        ObjectNode classes = context.objectMapper().createObjectNode();
        boolean lower = false, upper = false, digit = false, symbol = false, whitespace = false;
        for (int index = 0; index < password.length(); index++) {
            char ch = password.charAt(index);
            if (Character.isLowerCase(ch)) {
                lower = true;
            } else if (Character.isUpperCase(ch)) {
                upper = true;
            } else if (Character.isDigit(ch)) {
                digit = true;
            } else if (Character.isWhitespace(ch)) {
                whitespace = true;
            } else {
                symbol = true;
            }
        }
        classes.put("lower", lower);
        classes.put("upper", upper);
        classes.put("digit", digit);
        classes.put("symbol", symbol);
        classes.put("whitespace", whitespace);

        int charsetSize = 0;
        if (lower) charsetSize += 26;
        if (upper) charsetSize += 26;
        if (digit) charsetSize += 10;
        if (symbol) charsetSize += 32;
        if (whitespace) charsetSize += 1;
        double entropyBits = charsetSize == 0 ? 0 : length * (Math.log(charsetSize) / Math.log(2));

        ArrayNode issues = context.objectMapper().createArrayNode();
        int score = 0;
        if (length >= 16) score += 30;
        else if (length >= 12) score += 22;
        else if (length >= 10) score += 16;
        else if (length >= 8) score += 10;
        else issues.add("too_short");
        score += classesScore(classes);
        if (entropyBits >= 80) score += 20;
        else if (entropyBits >= 60) score += 12;
        else if (entropyBits >= 40) score += 6;
        else issues.add("low_entropy");

        if (COMMON.contains(password.toLowerCase(Locale.ROOT))) {
            score = 0;
            issues.add("common_password");
        }
        if (isAllSame(password)) {
            issues.add("all_repeated_characters");
            score = Math.min(score, 10);
        }
        if (isSequential(password)) {
            issues.add("sequential_characters");
            score = Math.min(score, 20);
        }
        Map<Character, Integer> histogram = histogram(password);
        if (length > 0 && histogram.size() <= Math.max(1, length / 6)) {
            issues.add("low_uniqueness");
            score = Math.min(score, 30);
        }

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("length", length);
        output.set("charClasses", classes);
        output.put("charsetSize", charsetSize);
        output.put("entropyBits", round2(entropyBits));
        output.put("score", clamp(score, 0, 100));
        output.put("rating", rating(score));
        output.set("issues", issues);
        return pretty(context, output);
    }

    private static int classesScore(ObjectNode classes) {
        int score = 0;
        if (classes.path("lower").asBoolean()) score += 10;
        if (classes.path("upper").asBoolean()) score += 10;
        if (classes.path("digit").asBoolean()) score += 10;
        if (classes.path("symbol").asBoolean()) score += 15;
        return score;
    }

    private static String rating(int score) {
        if (score >= 80) return "excellent";
        if (score >= 60) return "strong";
        if (score >= 40) return "fair";
        if (score >= 20) return "weak";
        return "very_weak";
    }

    private static boolean isAllSame(String input) {
        if (input.length() < 2) {
            return false;
        }
        char first = input.charAt(0);
        for (int index = 1; index < input.length(); index++) {
            if (input.charAt(index) != first) {
                return false;
            }
        }
        return true;
    }

    private static boolean isSequential(String input) {
        if (input.length() < 4) {
            return false;
        }
        int ascending = 1;
        int descending = 1;
        for (int index = 1; index < input.length(); index++) {
            char prev = input.charAt(index - 1);
            char current = input.charAt(index);
            if (current == prev + 1) {
                ascending++;
                descending = 1;
            } else if (current == prev - 1) {
                descending++;
                ascending = 1;
            } else {
                ascending = 1;
                descending = 1;
            }
            if (ascending >= 4 || descending >= 4) {
                return true;
            }
        }
        return false;
    }

    private static Map<Character, Integer> histogram(String input) {
        Map<Character, Integer> map = new HashMap<>();
        for (int index = 0; index < input.length(); index++) {
            map.merge(input.charAt(index), 1, Integer::sum);
        }
        return map;
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
