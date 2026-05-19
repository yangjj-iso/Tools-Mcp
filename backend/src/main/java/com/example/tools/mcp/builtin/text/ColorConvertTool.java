package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Convert between hex / rgb / hsl / hsv color forms. */
public final class ColorConvertTool extends AbstractToolPlugin {

    private static final Pattern HEX_RGB = Pattern.compile("^#?([0-9a-fA-F]{3,8})$");
    private static final Pattern RGB_FN =
            Pattern.compile("^rgba?\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)\\s*(?:,\\s*([\\d.]+)\\s*)?\\)$",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern HSL_FN =
            Pattern.compile("^hsla?\\(\\s*([\\d.]+)\\s*,\\s*([\\d.]+)%\\s*,\\s*([\\d.]+)%\\s*(?:,\\s*([\\d.]+)\\s*)?\\)$",
                    Pattern.CASE_INSENSITIVE);

    public ColorConvertTool() {
        super(
                "color_convert",
                "Convert a color between hex (#rrggbb / #rgb / #rrggbbaa), rgb()/rgba(), hsl()/hsla(), and HSV.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input").trim();
        int r;
        int g;
        int b;
        double alpha = 1.0;
        Matcher hex = HEX_RGB.matcher(input);
        Matcher rgb = RGB_FN.matcher(input);
        Matcher hsl = HSL_FN.matcher(input);

        if (hex.matches()) {
            String s = hex.group(1);
            switch (s.length()) {
                case 3 -> {
                    r = Integer.parseInt(repeat(s.charAt(0)), 16);
                    g = Integer.parseInt(repeat(s.charAt(1)), 16);
                    b = Integer.parseInt(repeat(s.charAt(2)), 16);
                }
                case 4 -> {
                    r = Integer.parseInt(repeat(s.charAt(0)), 16);
                    g = Integer.parseInt(repeat(s.charAt(1)), 16);
                    b = Integer.parseInt(repeat(s.charAt(2)), 16);
                    alpha = Integer.parseInt(repeat(s.charAt(3)), 16) / 255.0;
                }
                case 6 -> {
                    r = Integer.parseInt(s.substring(0, 2), 16);
                    g = Integer.parseInt(s.substring(2, 4), 16);
                    b = Integer.parseInt(s.substring(4, 6), 16);
                }
                case 8 -> {
                    r = Integer.parseInt(s.substring(0, 2), 16);
                    g = Integer.parseInt(s.substring(2, 4), 16);
                    b = Integer.parseInt(s.substring(4, 6), 16);
                    alpha = Integer.parseInt(s.substring(6, 8), 16) / 255.0;
                }
                default -> throw new IllegalArgumentException("invalid hex color length: " + s.length());
            }
        } else if (rgb.matches()) {
            r = clamp(Integer.parseInt(rgb.group(1)), 0, 255);
            g = clamp(Integer.parseInt(rgb.group(2)), 0, 255);
            b = clamp(Integer.parseInt(rgb.group(3)), 0, 255);
            if (rgb.group(4) != null) {
                alpha = clampDouble(Double.parseDouble(rgb.group(4)), 0, 1);
            }
        } else if (hsl.matches()) {
            double h = Double.parseDouble(hsl.group(1));
            double s = Double.parseDouble(hsl.group(2)) / 100.0;
            double l = Double.parseDouble(hsl.group(3)) / 100.0;
            int[] rgbArr = hslToRgb(h, s, l);
            r = rgbArr[0];
            g = rgbArr[1];
            b = rgbArr[2];
            if (hsl.group(4) != null) {
                alpha = clampDouble(Double.parseDouble(hsl.group(4)), 0, 1);
            }
        } else {
            throw new IllegalArgumentException("unsupported color form: " + input);
        }

        ObjectNode out = context.objectMapper().createObjectNode();
        out.put("input", input);
        out.put("hex", String.format("#%02x%02x%02x", r, g, b));
        out.put("hexa", String.format("#%02x%02x%02x%02x", r, g, b, (int) Math.round(alpha * 255)));
        out.put("rgb", String.format("rgb(%d, %d, %d)", r, g, b));
        out.put("rgba", String.format(Locale.ROOT, "rgba(%d, %d, %d, %.3f)", r, g, b, alpha));
        double[] hsv = rgbToHsv(r, g, b);
        double[] hslArr = rgbToHsl(r, g, b);
        out.put("hsl", String.format(Locale.ROOT, "hsl(%.1f, %.1f%%, %.1f%%)", hslArr[0], hslArr[1] * 100, hslArr[2] * 100));
        out.put("hsla", String.format(Locale.ROOT, "hsla(%.1f, %.1f%%, %.1f%%, %.3f)", hslArr[0], hslArr[1] * 100,
                hslArr[2] * 100, alpha));
        out.put("hsv", String.format(Locale.ROOT, "hsv(%.1f, %.1f%%, %.1f%%)", hsv[0], hsv[1] * 100, hsv[2] * 100));
        out.put("alpha", alpha);
        return pretty(context, out);
    }

    private static String repeat(char c) {
        return new String(new char[]{c, c});
    }

    private static double clampDouble(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int[] hslToRgb(double h, double s, double l) {
        h = ((h % 360) + 360) % 360;
        double c = (1 - Math.abs(2 * l - 1)) * s;
        double x = c * (1 - Math.abs(((h / 60.0) % 2) - 1));
        double m = l - c / 2.0;
        double r1;
        double g1;
        double b1;
        if (h < 60) {
            r1 = c;
            g1 = x;
            b1 = 0;
        } else if (h < 120) {
            r1 = x;
            g1 = c;
            b1 = 0;
        } else if (h < 180) {
            r1 = 0;
            g1 = c;
            b1 = x;
        } else if (h < 240) {
            r1 = 0;
            g1 = x;
            b1 = c;
        } else if (h < 300) {
            r1 = x;
            g1 = 0;
            b1 = c;
        } else {
            r1 = c;
            g1 = 0;
            b1 = x;
        }
        return new int[]{
                (int) Math.round((r1 + m) * 255),
                (int) Math.round((g1 + m) * 255),
                (int) Math.round((b1 + m) * 255)
        };
    }

    private static double[] rgbToHsl(int r, int g, int b) {
        double rf = r / 255.0;
        double gf = g / 255.0;
        double bf = b / 255.0;
        double max = Math.max(rf, Math.max(gf, bf));
        double min = Math.min(rf, Math.min(gf, bf));
        double l = (max + min) / 2.0;
        double s;
        double h = 0;
        if (max == min) {
            s = 0;
        } else {
            double d = max - min;
            s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
            if (max == rf) {
                h = (gf - bf) / d + (gf < bf ? 6 : 0);
            } else if (max == gf) {
                h = (bf - rf) / d + 2;
            } else {
                h = (rf - gf) / d + 4;
            }
            h *= 60;
        }
        return new double[]{h, s, l};
    }

    private static double[] rgbToHsv(int r, int g, int b) {
        double rf = r / 255.0;
        double gf = g / 255.0;
        double bf = b / 255.0;
        double max = Math.max(rf, Math.max(gf, bf));
        double min = Math.min(rf, Math.min(gf, bf));
        double v = max;
        double d = max - min;
        double s = max == 0 ? 0 : d / max;
        double h = 0;
        if (max != min) {
            if (max == rf) {
                h = (gf - bf) / d + (gf < bf ? 6 : 0);
            } else if (max == gf) {
                h = (bf - rf) / d + 2;
            } else {
                h = (rf - gf) / d + 4;
            }
            h *= 60;
        }
        return new double[]{h, s, v};
    }
}
