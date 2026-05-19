package com.example.tools.mcp.builtin.ops;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Heuristic user-agent parser (browser / OS / device family). */
public final class UserAgentParseTool extends AbstractToolPlugin {

    private record Browser(String name, Pattern pattern) {
    }

    private static final List<Browser> BROWSERS = List.of(
            new Browser("Edge", Pattern.compile("(?i)edg/(\\d+[\\d.]*)")),
            new Browser("Chrome", Pattern.compile("(?i)chrome/(\\d+[\\d.]*)")),
            new Browser("Firefox", Pattern.compile("(?i)firefox/(\\d+[\\d.]*)")),
            new Browser("Safari", Pattern.compile("(?i)version/(\\d+[\\d.]*) safari")),
            new Browser("Opera", Pattern.compile("(?i)opr/(\\d+[\\d.]*)|opera/(\\d+[\\d.]*)")),
            new Browser("IE", Pattern.compile("(?i)msie (\\d+[\\d.]*)|trident/.*rv:(\\d+[\\d.]*)")),
            new Browser("curl", Pattern.compile("(?i)curl/(\\d+[\\d.]*)")),
            new Browser("wget", Pattern.compile("(?i)wget/(\\d+[\\d.]*)")),
            new Browser("Python", Pattern.compile("(?i)python-requests/(\\d+[\\d.]*)|python/(\\d+[\\d.]*)")),
            new Browser("Java", Pattern.compile("(?i)java/(\\d+[\\d._]*)"))
    );

    public UserAgentParseTool() {
        super(
                "user_agent_parse",
                "Heuristically parse a user-agent string into browser, OS, and device hints.",
                schema(requiredString("userAgent"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String ua = requiredText(arguments, "userAgent");
        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("userAgent", ua);
        ObjectNode browser = context.objectMapper().createObjectNode();
        ObjectNode os = context.objectMapper().createObjectNode();
        ObjectNode device = context.objectMapper().createObjectNode();

        boolean matched = false;
        for (Browser entry : BROWSERS) {
            Matcher matcher = entry.pattern().matcher(ua);
            if (matcher.find()) {
                browser.put("name", entry.name());
                String version = null;
                for (int group = 1; group <= matcher.groupCount(); group++) {
                    if (matcher.group(group) != null) {
                        version = matcher.group(group);
                        break;
                    }
                }
                if (version != null) {
                    browser.put("version", version);
                }
                matched = true;
                break;
            }
        }
        if (!matched) {
            browser.put("name", "unknown");
        }

        if (ua.matches("(?is).*windows nt 10\\.0.*")) {
            os.put("name", "Windows");
            os.put("version", "10/11");
        } else if (ua.matches("(?is).*windows nt 6\\.3.*")) {
            os.put("name", "Windows");
            os.put("version", "8.1");
        } else if (ua.contains("Mac OS X")) {
            Matcher m = Pattern.compile("mac os x ([\\d_.]+)", Pattern.CASE_INSENSITIVE).matcher(ua);
            os.put("name", "macOS");
            if (m.find()) {
                os.put("version", m.group(1).replace('_', '.'));
            }
        } else if (ua.contains("Android")) {
            Matcher m = Pattern.compile("android ([\\d.]+)", Pattern.CASE_INSENSITIVE).matcher(ua);
            os.put("name", "Android");
            if (m.find()) {
                os.put("version", m.group(1));
            }
        } else if (ua.contains("iPhone OS") || ua.contains("iOS")) {
            Matcher m = Pattern.compile("os ([\\d_]+)", Pattern.CASE_INSENSITIVE).matcher(ua);
            os.put("name", "iOS");
            if (m.find()) {
                os.put("version", m.group(1).replace('_', '.'));
            }
        } else if (ua.contains("Linux")) {
            os.put("name", "Linux");
        } else {
            os.put("name", "unknown");
        }

        if (ua.contains("iPhone")) {
            device.put("family", "iPhone");
        } else if (ua.contains("iPad")) {
            device.put("family", "iPad");
        } else if (ua.contains("Android") && ua.contains("Mobile")) {
            device.put("family", "Android Phone");
        } else if (ua.contains("Android")) {
            device.put("family", "Android Tablet");
        } else if (ua.contains("Windows") || ua.contains("Macintosh") || ua.contains("Linux")) {
            device.put("family", "Desktop");
        } else {
            device.put("family", "unknown");
        }
        device.put("isBot", ua.toLowerCase().matches(".*\\b(bot|crawler|spider|slurp|bingpreview)\\b.*"));

        output.set("browser", browser);
        output.set("os", os);
        output.set("device", device);
        return pretty(context, output);
    }
}
