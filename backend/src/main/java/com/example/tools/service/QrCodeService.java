package com.example.tools.service;

import com.example.tools.model.QrCodeRequest;
import com.example.tools.model.QrCodeResponse;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;
import javax.imageio.ImageIO;

public class QrCodeService {

    public QrCodeResponse generate(QrCodeRequest request) {
        String content = request.content();
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("二维码内容不能为空");
        }
        int size = clamp(request.size(), 160, 1024, 320);
        int margin = clamp(request.margin(), 0, 10, 2);
        Color dark = parseColor(request.darkColor(), new Color(17, 24, 39));
        Color light = parseColor(request.lightColor(), Color.WHITE);

        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
            hints.put(EncodeHintType.MARGIN, margin);

            BitMatrix matrix = new MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints);
            BufferedImage image = createImage(matrix, dark, light);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            String pngDataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
            String svg = createSvg(matrix, dark, light);
            return new QrCodeResponse(pngDataUrl, svg);
        } catch (Exception ex) {
            throw new IllegalArgumentException("二维码生成失败: " + ex.getMessage(), ex);
        }
    }

    private BufferedImage createImage(BitMatrix matrix, Color dark, Color light) {
        int width = matrix.getWidth();
        int height = matrix.getHeight();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int darkRgb = dark.getRGB();
        int lightRgb = light.getRGB();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, matrix.get(x, y) ? darkRgb : lightRgb);
            }
        }
        return image;
    }

    private String createSvg(BitMatrix matrix, Color dark, Color light) {
        int width = matrix.getWidth();
        int height = matrix.getHeight();
        String darkHex = toHex(dark);
        String lightHex = toHex(light);

        StringBuilder svg = new StringBuilder(width * height / 2);
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
                .append(width)
                .append(' ')
                .append(height)
                .append("\" shape-rendering=\"crispEdges\">");
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"")
                .append(lightHex)
                .append("\"/>");
        svg.append("<g fill=\"")
                .append(darkHex)
                .append("\">");
        for (int y = 0; y < height; y++) {
            int runStart = -1;
            for (int x = 0; x < width; x++) {
                if (matrix.get(x, y)) {
                    if (runStart < 0) {
                        runStart = x;
                    }
                } else if (runStart >= 0) {
                    appendRect(svg, runStart, y, x - runStart);
                    runStart = -1;
                }
            }
            if (runStart >= 0) {
                appendRect(svg, runStart, y, width - runStart);
            }
        }
        svg.append("</g></svg>");
        return svg.toString();
    }

    private void appendRect(StringBuilder svg, int x, int y, int width) {
        svg.append("<rect x=\"")
                .append(x)
                .append("\" y=\"")
                .append(y)
                .append("\" width=\"")
                .append(width)
                .append("\" height=\"1\"/>");
    }

    private Color parseColor(String value, Color fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String normalized = value.trim();
        if (normalized.startsWith("#")) {
            normalized = normalized.substring(1);
        }
        if (normalized.length() == 3) {
            normalized = "" + normalized.charAt(0) + normalized.charAt(0)
                    + normalized.charAt(1) + normalized.charAt(1)
                    + normalized.charAt(2) + normalized.charAt(2);
        }
        if (normalized.length() != 6) {
            throw new IllegalArgumentException("颜色格式不正确");
        }
        try {
            return new Color(Integer.parseInt(normalized, 16));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("颜色格式不正确", ex);
        }
    }

    private String toHex(Color color) {
        return String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
    }

    private int clamp(Integer value, int min, int max, int defaultValue) {
        int candidate = value == null ? defaultValue : value;
        return Math.max(min, Math.min(max, candidate));
    }
}
