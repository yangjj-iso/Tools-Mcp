package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

/** Heuristic-based safety analysis of a URL. */
public final class UrlSafetyCheckTool extends AbstractToolPlugin {

    private static final Pattern IP_HOST = Pattern.compile("^\\d{1,3}(?:\\.\\d{1,3}){3}$");
    private static final Pattern HEX_HOST = Pattern.compile("^0[xX][0-9a-fA-F]+$");
    private static final Pattern PUNYCODE = Pattern.compile("(?i)xn--");
    private static final Pattern SUSPICIOUS_TLD = Pattern.compile("(?i)\\.(zip|review|country|kim|cricket|science|work|party|click|gq|tk|ml|cf)$");

    public UrlSafetyCheckTool() {
        super(
                "url_safety_check",
                "Heuristically assess a URL for phishing/malicious indicators (IP host, punycode, deep subdomain, etc.).",
                schema(requiredString("url"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "url");
        URI uri;
        try {
            uri = new URI(input);
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("Invalid URL: " + ex.getMessage(), ex);
        }
        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("url", input);
        output.put("scheme", emptyIfNull(uri.getScheme()));
        output.put("host", emptyIfNull(uri.getHost()));
        output.put("port", uri.getPort());
        output.put("path", emptyIfNull(uri.getPath()));

        ArrayNode findings = context.objectMapper().createArrayNode();
        int score = 0;

        String scheme = uri.getScheme();
        if (scheme == null) {
            score += 30;
            findings.add(finding(context, "missing_scheme", "URL has no scheme", "high"));
        } else if (!scheme.equalsIgnoreCase("https")) {
            score += scheme.equalsIgnoreCase("http") ? 10 : 25;
            findings.add(finding(context, "non_https_scheme",
                    "Scheme is '" + scheme + "' rather than https", scheme.equalsIgnoreCase("http") ? "low" : "high"));
        }

        String userInfo = uri.getUserInfo();
        if (userInfo != null && !userInfo.isEmpty()) {
            score += 40;
            findings.add(finding(context, "userinfo_in_url", "Credentials embedded in URL: " + userInfo, "high"));
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            score += 30;
            findings.add(finding(context, "missing_host", "URL has no host", "high"));
        } else {
            if (IP_HOST.matcher(host).matches()) {
                score += 25;
                findings.add(finding(context, "ip_host", "Host is a raw IPv4 address", "medium"));
            }
            if (HEX_HOST.matcher(host).matches()) {
                score += 35;
                findings.add(finding(context, "hex_host", "Host appears to be a hex-encoded value", "high"));
            }
            if (PUNYCODE.matcher(host).find()) {
                score += 15;
                findings.add(finding(context, "punycode", "Host uses punycode (possible IDN homograph)", "medium"));
            }
            int labelCount = host.split("\\.").length;
            if (labelCount >= 5) {
                score += 10;
                findings.add(finding(context, "deep_subdomain",
                        "Host has " + labelCount + " labels (deep subdomain)", "low"));
            }
            if (SUSPICIOUS_TLD.matcher(host).find()) {
                score += 15;
                findings.add(finding(context, "suspicious_tld", "Suspicious top-level domain", "medium"));
            }
            if (host.contains("@")) {
                score += 25;
                findings.add(finding(context, "host_at_symbol", "@ inside host (likely obfuscation)", "high"));
            }
        }

        if (input.length() > 200) {
            score += 5;
            findings.add(finding(context, "long_url", "URL length is " + input.length(), "low"));
        }
        if (input.matches(".*%[0-9a-fA-F]{2}.*%[0-9a-fA-F]{2}.*")) {
            String decoded = java.net.URLDecoder.decode(input, java.nio.charset.StandardCharsets.UTF_8);
            if (!decoded.equals(input) && decoded.contains("://")) {
                score += 30;
                findings.add(finding(context, "double_encoded", "URL appears double-encoded with nested scheme", "high"));
            }
        }
        String query = uri.getQuery();
        if (query != null && (query.toLowerCase().contains("redirect=") || query.toLowerCase().contains("url="))) {
            score += 15;
            findings.add(finding(context, "open_redirect", "Query parameter looks like a redirect target", "medium"));
        }

        output.put("riskScore", Math.min(100, score));
        output.put("riskLevel", riskLevel(score));
        output.set("findings", findings);
        return pretty(context, output);
    }

    private static ObjectNode finding(ToolContext context, String id, String message, String severity) {
        ObjectNode node = context.objectMapper().createObjectNode();
        node.put("id", id);
        node.put("message", message);
        node.put("severity", severity);
        return node;
    }

    private static String emptyIfNull(String value) {
        return value == null ? "" : value;
    }

    private static String riskLevel(int score) {
        if (score >= 60) {
            return "high";
        }
        if (score >= 30) {
            return "medium";
        }
        if (score > 0) {
            return "low";
        }
        return "none";
    }
}
