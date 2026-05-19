package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Convert text between common naming case styles. */
public final class CaseConvertTool extends AbstractToolPlugin {

    public CaseConvertTool() {
        super(
                "case_convert",
                "Convert text between camel, pascal, snake, kebab, screaming_snake, train, dot, lower, upper, title.",
                schema(
                        requiredString("input"),
                        requiredString("style"),
                        optionalString("locale")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        String style = requiredText(arguments, "style").toLowerCase(Locale.ROOT);
        Locale locale = parseLocale(optionalText(arguments, "locale", "en"));
        List<String> tokens = tokenize(input);
        return switch (style) {
            case "camel", "lower_camel", "camelcase" -> join(tokens, locale, true, false, "");
            case "pascal", "upper_camel", "pascalcase" -> join(tokens, locale, true, true, "");
            case "snake", "snake_case" -> join(tokens, locale, false, false, "_");
            case "kebab", "kebab-case", "dash" -> join(tokens, locale, false, false, "-");
            case "screaming_snake", "constant", "macro" -> joinUpper(tokens, locale, "_");
            case "screaming_kebab", "cobol" -> joinUpper(tokens, locale, "-");
            case "train", "train-case" -> joinTitleCase(tokens, locale, "-");
            case "dot", "dot.case" -> join(tokens, locale, false, false, ".");
            case "path", "path/case" -> join(tokens, locale, false, false, "/");
            case "lower" -> input.toLowerCase(locale);
            case "upper" -> input.toUpperCase(locale);
            case "title", "title case" -> joinTitleCase(tokens, locale, " ");
            case "space" -> join(tokens, locale, false, false, " ");
            default -> throw new IllegalArgumentException("unknown style: " + style);
        };
    }

    private static List<String> tokenize(String input) {
        String normalized = Normalizer.normalize(input == null ? "" : input, Normalizer.Form.NFKC);
        List<String> tokens = new ArrayList<>();
        StringBuilder buf = new StringBuilder();
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            boolean isLetterOrDigit = Character.isLetterOrDigit(c);
            if (!isLetterOrDigit) {
                flush(buf, tokens);
                continue;
            }
            if (buf.length() > 0) {
                char last = buf.charAt(buf.length() - 1);
                boolean lastLower = Character.isLowerCase(last) || Character.isDigit(last);
                boolean curUpper = Character.isUpperCase(c);
                boolean nextLower = (i + 1 < normalized.length()) && Character.isLowerCase(normalized.charAt(i + 1));
                boolean lastLetter = Character.isLetter(last);
                boolean curLetter = Character.isLetter(c);
                if ((lastLower && curUpper) || (lastLetter ^ curLetter)) {
                    flush(buf, tokens);
                } else if (Character.isUpperCase(last) && curUpper && nextLower) {
                    flush(buf, tokens);
                }
            }
            buf.append(c);
        }
        flush(buf, tokens);
        return tokens;
    }

    private static void flush(StringBuilder buf, List<String> tokens) {
        if (buf.length() > 0) {
            tokens.add(buf.toString());
            buf.setLength(0);
        }
    }

    private static String join(List<String> tokens, Locale locale, boolean camelCase, boolean firstUpper,
                               String separator) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            String t = tokens.get(i).toLowerCase(locale);
            if (sb.length() > 0) {
                sb.append(separator);
            }
            if (camelCase && (i > 0 || firstUpper) && !t.isEmpty()) {
                sb.append(Character.toUpperCase(t.charAt(0)));
                sb.append(t.substring(1));
            } else {
                sb.append(t);
            }
        }
        return sb.toString();
    }

    private static String joinUpper(List<String> tokens, Locale locale, String separator) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            if (i > 0) {
                sb.append(separator);
            }
            sb.append(tokens.get(i).toUpperCase(locale));
        }
        return sb.toString();
    }

    private static String joinTitleCase(List<String> tokens, Locale locale, String separator) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            String t = tokens.get(i).toLowerCase(locale);
            if (sb.length() > 0) {
                sb.append(separator);
            }
            if (!t.isEmpty()) {
                sb.append(Character.toUpperCase(t.charAt(0)));
                sb.append(t.substring(1));
            }
        }
        return sb.toString();
    }

    private static Locale parseLocale(String tag) {
        try {
            return Locale.forLanguageTag(tag);
        } catch (Exception ex) {
            return Locale.ROOT;
        }
    }
}
