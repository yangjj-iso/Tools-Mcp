package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Scan text for common secret patterns. */
public final class SecretScanTool extends AbstractToolPlugin {

    private record Rule(String id, String description, Pattern pattern) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule("aws_access_key_id", "AWS access key id", Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b")),
            new Rule("aws_secret_access_key", "AWS secret access key",
                    Pattern.compile("(?<![A-Za-z0-9/+=])[A-Za-z0-9/+=]{40}(?![A-Za-z0-9/+=])")),
            new Rule("github_pat", "GitHub personal access token",
                    Pattern.compile("\\bghp_[A-Za-z0-9]{36}\\b")),
            new Rule("github_oauth", "GitHub OAuth token",
                    Pattern.compile("\\bgho_[A-Za-z0-9]{36}\\b")),
            new Rule("github_user_token", "GitHub user-to-server token",
                    Pattern.compile("\\bghu_[A-Za-z0-9]{36}\\b")),
            new Rule("github_server_token", "GitHub server-to-server token",
                    Pattern.compile("\\bghs_[A-Za-z0-9]{36}\\b")),
            new Rule("github_refresh", "GitHub refresh token",
                    Pattern.compile("\\bghr_[A-Za-z0-9]{36}\\b")),
            new Rule("slack_bot_token", "Slack token",
                    Pattern.compile("\\bxox[abprs]-[A-Za-z0-9-]{10,}\\b")),
            new Rule("google_api_key", "Google API key",
                    Pattern.compile("\\bAIza[0-9A-Za-z_\\-]{35}\\b")),
            new Rule("stripe_live_key", "Stripe live secret key",
                    Pattern.compile("\\bsk_live_[0-9a-zA-Z]{24,}\\b")),
            new Rule("stripe_test_key", "Stripe test secret key",
                    Pattern.compile("\\bsk_test_[0-9a-zA-Z]{24,}\\b")),
            new Rule("private_key_pem", "Private key in PEM format",
                    Pattern.compile("-----BEGIN (?:RSA |EC |DSA |OPENSSH |PGP |ENCRYPTED )?PRIVATE KEY-----")),
            new Rule("jwt", "JSON Web Token",
                    Pattern.compile("\\beyJ[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]+\\b")),
            new Rule("generic_password",
                    "Generic password assignment",
                    Pattern.compile("(?i)\\b(password|passwd|pwd)\\s*[:=]\\s*[\"']?([^\"'\\s]{6,})")),
            new Rule("generic_token",
                    "Generic token assignment",
                    Pattern.compile("(?i)\\b(token|secret|api[_-]?key)\\s*[:=]\\s*[\"']?([A-Za-z0-9_\\-]{12,})")),
            new Rule("basic_auth_uri", "Basic-auth credentials embedded in URL",
                    Pattern.compile("(?i)\\bhttps?://[A-Za-z0-9_.~%-]+:[A-Za-z0-9_.~%-]+@"))
    );

    public SecretScanTool() {
        super(
                "secret_scan",
                "Scan text for AWS/GitHub/Slack/Google/Stripe/private-key/JWT/credential patterns.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String text = required(arguments, "input").asText();
        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("scannedLength", text.length());
        ArrayNode findings = context.objectMapper().createArrayNode();
        int totalMatches = 0;
        for (Rule rule : RULES) {
            Matcher matcher = rule.pattern().matcher(text);
            while (matcher.find()) {
                ObjectNode hit = context.objectMapper().createObjectNode();
                hit.put("rule", rule.id());
                hit.put("description", rule.description());
                hit.put("start", matcher.start());
                hit.put("end", matcher.end());
                hit.put("preview", redact(matcher.group()));
                findings.add(hit);
                totalMatches++;
                if (totalMatches >= 200) {
                    break;
                }
            }
            if (totalMatches >= 200) {
                break;
            }
        }
        output.put("matches", totalMatches);
        output.set("findings", findings);
        return pretty(context, output);
    }

    private static String redact(String value) {
        if (value.length() <= 8) {
            return "***";
        }
        return value.substring(0, 4) + "..." + value.substring(value.length() - 4);
    }
}
