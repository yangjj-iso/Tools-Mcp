package com.example.tools.mcp;

import static com.example.tools.spi.ToolSchemas.optionalBoolean;
import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredArray;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.model.ExtractedValue;
import com.example.tools.model.NetworkResolveRequest;
import com.example.tools.model.QrCodeRequest;
import com.example.tools.service.JsonToolService;
import com.example.tools.service.NetworkToolService;
import com.example.tools.service.QrCodeService;
import com.example.tools.spi.ToolContext;
import com.example.tools.spi.ToolPlugin;
import com.example.tools.spi.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class BuiltinToolPlugins {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private BuiltinToolPlugins() {
    }

    static List<ToolPlugin> create(ObjectMapper objectMapper) {
        JsonToolService jsonToolService = new JsonToolService(objectMapper);
        QrCodeService qrCodeService = new QrCodeService();
        NetworkToolService networkToolService = new NetworkToolService();

        List<ToolPlugin> plugins = new ArrayList<>();
        plugins.add(new JsonFormatTool(jsonToolService));
        plugins.add(new JsonCompactTool(jsonToolService));
        plugins.add(new JsonValidateTool());
        plugins.add(new JsonExtractTool(jsonToolService));
        plugins.add(new JsonMaskTool());
        plugins.add(new JsonDiffTool());
        plugins.add(new Base64EncodeTool());
        plugins.add(new Base64DecodeTool());
        plugins.add(new HexEncodeTool());
        plugins.add(new HexDecodeTool());
        plugins.add(new UrlEncodeTool());
        plugins.add(new UrlDecodeTool());
        plugins.add(new UrlParseTool());
        plugins.add(new HashDigestTool());
        plugins.add(new HmacDigestTool());
        plugins.add(new JwtParseTool());
        plugins.add(new UuidGenerateTool());
        plugins.add(new RandomStringTool());
        plugins.add(new TimestampConvertTool());
        plugins.add(new RegexTestTool());
        plugins.add(new TextProcessTool());
        plugins.add(new QrGenerateTool(qrCodeService));
        plugins.add(new DnsResolveTool(networkToolService));

        // Network tools
        plugins.add(new com.example.tools.mcp.builtin.network.TcpPortCheckTool());
        plugins.add(new com.example.tools.mcp.builtin.network.TcpPortScanTool());
        plugins.add(new com.example.tools.mcp.builtin.network.HttpRequestTool());
        plugins.add(new com.example.tools.mcp.builtin.network.TlsInspectTool());
        plugins.add(new com.example.tools.mcp.builtin.network.DnsLookupTool());
        plugins.add(new com.example.tools.mcp.builtin.network.WhoisLookupTool());
        plugins.add(new com.example.tools.mcp.builtin.network.IpInfoTool());
        plugins.add(new com.example.tools.mcp.builtin.network.CidrCalcTool());
        plugins.add(new com.example.tools.mcp.builtin.network.PingHostTool());
        plugins.add(new com.example.tools.mcp.builtin.network.UrlSafetyCheckTool());
        plugins.add(new com.example.tools.mcp.builtin.network.Ipv6ExpandTool());
        plugins.add(new com.example.tools.mcp.builtin.network.Ipv6CompressTool());
        plugins.add(new com.example.tools.mcp.builtin.network.SubnetSplitTool());

        // Security tools
        plugins.add(new com.example.tools.mcp.builtin.security.PasswordStrengthTool());
        plugins.add(new com.example.tools.mcp.builtin.security.PasswordGenerateTool());
        plugins.add(new com.example.tools.mcp.builtin.security.SecretScanTool());
        plugins.add(new com.example.tools.mcp.builtin.security.EntropyCalcTool());
        plugins.add(new com.example.tools.mcp.builtin.security.PemDecodeTool());
        plugins.add(new com.example.tools.mcp.builtin.security.CertParseTool());
        plugins.add(new com.example.tools.mcp.builtin.security.JwtVerifyHsTool());
        plugins.add(new com.example.tools.mcp.builtin.security.CommandSafetyCheckTool());
        plugins.add(new com.example.tools.mcp.builtin.security.SqlInjectionCheckTool());
        plugins.add(new com.example.tools.mcp.builtin.security.OtpTotpGenerateTool());
        plugins.add(new com.example.tools.mcp.builtin.security.OtpTotpVerifyTool());
        plugins.add(new com.example.tools.mcp.builtin.security.OtpHotpGenerateTool());

        // Crypto tools
        plugins.add(new com.example.tools.mcp.builtin.crypto.AesGcmEncryptTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.AesGcmDecryptTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.RsaKeygenTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.RsaSignTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.RsaVerifyTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.Pbkdf2HashTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.Pbkdf2VerifyTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.Ed25519KeygenTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.Ed25519SignTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.Ed25519VerifyTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.HkdfDeriveTool());
        plugins.add(new com.example.tools.mcp.builtin.crypto.Sha3DigestTool());

        // Encoding/forensics tools
        plugins.add(new com.example.tools.mcp.builtin.encoding.Base32EncodeTool());
        plugins.add(new com.example.tools.mcp.builtin.encoding.Base32DecodeTool());
        plugins.add(new com.example.tools.mcp.builtin.encoding.UnicodeEscapeTool());
        plugins.add(new com.example.tools.mcp.builtin.encoding.UnicodeUnescapeTool());
        plugins.add(new com.example.tools.mcp.builtin.encoding.Rot13Tool());
        plugins.add(new com.example.tools.mcp.builtin.encoding.CaesarCipherTool());
        plugins.add(new com.example.tools.mcp.builtin.encoding.MorseEncodeTool());
        plugins.add(new com.example.tools.mcp.builtin.encoding.MorseDecodeTool());

        // Ops tools
        plugins.add(new com.example.tools.mcp.builtin.ops.CronParseTool());
        plugins.add(new com.example.tools.mcp.builtin.ops.LogSummarizeTool());
        plugins.add(new com.example.tools.mcp.builtin.ops.UserAgentParseTool());
        plugins.add(new com.example.tools.mcp.builtin.ops.EnvfileParseTool());
        plugins.add(new com.example.tools.mcp.builtin.ops.RetryPlanTool());

        // Data tools
        plugins.add(new com.example.tools.mcp.builtin.data.CsvToJsonTool());
        plugins.add(new com.example.tools.mcp.builtin.data.JsonToCsvTool());
        plugins.add(new com.example.tools.mcp.builtin.data.XmlFormatTool());

        // Text & dev tools
        plugins.add(new com.example.tools.mcp.builtin.text.SemverCheckTool());
        plugins.add(new com.example.tools.mcp.builtin.text.SemverCompareTool());
        plugins.add(new com.example.tools.mcp.builtin.text.CaseConvertTool());
        plugins.add(new com.example.tools.mcp.builtin.text.SlugMakeTool());
        plugins.add(new com.example.tools.mcp.builtin.text.HtmlEscapeTool());
        plugins.add(new com.example.tools.mcp.builtin.text.HtmlUnescapeTool());
        plugins.add(new com.example.tools.mcp.builtin.text.IdnEncodeTool());
        plugins.add(new com.example.tools.mcp.builtin.text.IdnDecodeTool());
        plugins.add(new com.example.tools.mcp.builtin.text.ColorConvertTool());
        plugins.add(new com.example.tools.mcp.builtin.text.DiffTextTool());

        return List.copyOf(plugins);
    }

    private abstract static class BaseTool implements ToolPlugin {

        private final ToolSpec spec;

        BaseTool(String name, String description, ObjectNode inputSchema) {
            this.spec = new ToolSpec(name, description, inputSchema);
        }

        @Override
        public ToolSpec spec() {
            return spec;
        }

        protected JsonNode required(JsonNode args, String name) {
            JsonNode value = args.get(name);
            if (value == null || value.isNull()) {
                throw new IllegalArgumentException("Missing required argument: " + name);
            }
            return value;
        }

        protected String requiredText(JsonNode args, String name) {
            String value = required(args, name).asText();
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("Missing required argument: " + name);
            }
            return value;
        }

        protected String optionalText(JsonNode args, String name, String fallback) {
            JsonNode value = args.get(name);
            return value == null || value.isNull() || value.asText().isBlank() ? fallback : value.asText();
        }

        protected int optionalInt(JsonNode args, String name, int fallback) {
            JsonNode value = args.get(name);
            return value == null || value.isNull() ? fallback : value.asInt();
        }

        protected boolean optionalBooleanValue(JsonNode args, String name, boolean fallback) {
            JsonNode value = args.get(name);
            return value == null || value.isNull() ? fallback : value.asBoolean();
        }

        protected JsonNode parseJson(ToolContext context, String input) {
            try {
                return context.objectMapper().readTree(input);
            } catch (Exception ex) {
                throw new IllegalArgumentException("Invalid JSON: " + ex.getMessage(), ex);
            }
        }

        protected String pretty(ToolContext context, Object value) {
            return context.pretty(value);
        }
    }

    private static final class JsonFormatTool extends BaseTool {

        private final JsonToolService jsonToolService;

        private JsonFormatTool(JsonToolService jsonToolService) {
            super("json_format", "Format JSON with indentation.", schema(requiredString("input")));
            this.jsonToolService = jsonToolService;
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            return jsonToolService.formatJson(requiredText(arguments, "input"), true);
        }
    }

    private static final class JsonCompactTool extends BaseTool {

        private final JsonToolService jsonToolService;

        private JsonCompactTool(JsonToolService jsonToolService) {
            super("json_compact", "Compact JSON into one line.", schema(requiredString("input")));
            this.jsonToolService = jsonToolService;
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            return jsonToolService.formatJson(requiredText(arguments, "input"), false);
        }
    }

    private static final class JsonValidateTool extends BaseTool {

        private JsonValidateTool() {
            super("json_validate", "Validate JSON and return a structured validation result.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            ObjectNode output = context.objectMapper().createObjectNode();
            try {
                JsonNode node = context.objectMapper().readTree(requiredText(arguments, "input"));
                output.put("valid", true);
                output.put("type", node.getNodeType().name().toLowerCase(Locale.ROOT));
            } catch (Exception ex) {
                output.put("valid", false);
                output.put("error", ex.getMessage());
            }
            return pretty(context, output);
        }
    }

    private static final class JsonExtractTool extends BaseTool {

        private final JsonToolService jsonToolService;

        private JsonExtractTool(JsonToolService jsonToolService) {
            super(
                    "json_extract",
                    "Extract JSON values by simple paths such as user.name or items[0].title.",
                    schema(requiredString("input"), requiredArray("paths"))
            );
            this.jsonToolService = jsonToolService;
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            String input = requiredText(arguments, "input");
            JsonNode pathsNode = required(arguments, "paths");
            List<String> paths = new ArrayList<>();
            if (pathsNode.isArray()) {
                pathsNode.forEach(item -> paths.add(item.asText()));
            } else {
                paths.add(pathsNode.asText());
            }
            List<ExtractedValue> values = jsonToolService.extractJson(input, paths);
            return pretty(context, values);
        }
    }

    private static final class JsonMaskTool extends BaseTool {

        private JsonMaskTool() {
            super("json_mask", "Mask sensitive JSON fields by exact field names.", schema(requiredString("input"), requiredArray("fields")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            JsonNode root = parseJson(context, requiredText(arguments, "input"));
            JsonNode fieldsNode = required(arguments, "fields");
            List<String> fields = new ArrayList<>();
            if (fieldsNode.isArray()) {
                fieldsNode.forEach(item -> fields.add(item.asText()));
            } else {
                fields.add(fieldsNode.asText());
            }
            return pretty(context, mask(context, root, fields));
        }

        private JsonNode mask(ToolContext context, JsonNode node, List<String> fields) {
            if (node.isArray()) {
                ArrayNode output = context.objectMapper().createArrayNode();
                node.forEach(child -> output.add(mask(context, child, fields)));
                return output;
            }
            if (node.isObject()) {
                ObjectNode output = context.objectMapper().createObjectNode();
                node.fields().forEachRemaining(entry -> {
                    if (fields.contains(entry.getKey())) {
                        output.put(entry.getKey(), "***");
                    } else {
                        output.set(entry.getKey(), mask(context, entry.getValue(), fields));
                    }
                });
                return output;
            }
            return node;
        }
    }

    private static final class JsonDiffTool extends BaseTool {

        private JsonDiffTool() {
            super("json_diff", "Compare two JSON documents and return changed paths.", schema(requiredString("left"), requiredString("right")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            JsonNode left = parseJson(context, requiredText(arguments, "left"));
            JsonNode right = parseJson(context, requiredText(arguments, "right"));
            List<String> diffs = new ArrayList<>();
            diff("$", left, right, diffs);
            return diffs.isEmpty() ? "JSON values are equal" : String.join(System.lineSeparator(), diffs);
        }

        private void diff(String path, JsonNode left, JsonNode right, List<String> diffs) {
            if (left == null && right == null) {
                return;
            }
            if (left == null || right == null || !left.getNodeType().equals(right.getNodeType())) {
                diffs.add(path + ": " + toInline(left) + " -> " + toInline(right));
                return;
            }
            if (left.equals(right)) {
                return;
            }
            if (left.isObject()) {
                List<String> names = new ArrayList<>();
                left.fieldNames().forEachRemaining(names::add);
                right.fieldNames().forEachRemaining(name -> {
                    if (!names.contains(name)) {
                        names.add(name);
                    }
                });
                for (String name : names) {
                    diff(path + "." + name, left.get(name), right.get(name), diffs);
                }
                return;
            }
            if (left.isArray()) {
                int max = Math.max(left.size(), right.size());
                for (int index = 0; index < max; index++) {
                    diff(path + "[" + index + "]", left.get(index), right.get(index), diffs);
                }
                return;
            }
            diffs.add(path + ": " + toInline(left) + " -> " + toInline(right));
        }

        private String toInline(JsonNode node) {
            if (node == null || node.isNull()) {
                return "null";
            }
            return node.isValueNode() ? node.asText() : node.toString();
        }
    }

    private static final class Base64EncodeTool extends BaseTool {

        private Base64EncodeTool() {
            super("base64_encode", "Encode UTF-8 text as Base64.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            return Base64.getEncoder().encodeToString(requiredText(arguments, "input").getBytes(StandardCharsets.UTF_8));
        }
    }

    private static final class Base64DecodeTool extends BaseTool {

        private Base64DecodeTool() {
            super("base64_decode", "Decode Base64 into UTF-8 text.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            return new String(Base64.getDecoder().decode(requiredText(arguments, "input")), StandardCharsets.UTF_8);
        }
    }

    private static final class UrlEncodeTool extends BaseTool {

        private UrlEncodeTool() {
            super("url_encode", "URL encode text with UTF-8.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            return URLEncoder.encode(requiredText(arguments, "input"), StandardCharsets.UTF_8);
        }
    }

    private static final class UrlDecodeTool extends BaseTool {

        private UrlDecodeTool() {
            super("url_decode", "URL decode text with UTF-8.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            return URLDecoder.decode(requiredText(arguments, "input"), StandardCharsets.UTF_8);
        }
    }

    private static final class HexEncodeTool extends BaseTool {

        private HexEncodeTool() {
            super("hex_encode", "Encode UTF-8 text as lowercase hexadecimal.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            return HEX.formatHex(requiredText(arguments, "input").getBytes(StandardCharsets.UTF_8));
        }
    }

    private static final class HexDecodeTool extends BaseTool {

        private HexDecodeTool() {
            super("hex_decode", "Decode hexadecimal into UTF-8 text.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            String input = requiredText(arguments, "input").replaceAll("\\s+", "");
            if (input.length() % 2 != 0) {
                throw new IllegalArgumentException("Hex input length must be even");
            }
            try {
                return new String(HEX.parseHex(input), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Invalid hex input: " + ex.getMessage(), ex);
            }
        }
    }

    private static final class UrlParseTool extends BaseTool {

        private UrlParseTool() {
            super("url_parse", "Parse a URL into components and query parameters.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            String input = requiredText(arguments, "input");
            try {
                URI uri = new URI(input);
                ObjectNode output = context.objectMapper().createObjectNode();
                output.put("scheme", nullable(uri.getScheme()));
                output.put("userInfo", nullable(uri.getUserInfo()));
                output.put("host", nullable(uri.getHost()));
                output.put("port", uri.getPort());
                output.put("path", nullable(uri.getPath()));
                output.put("query", nullable(uri.getQuery()));
                output.put("fragment", nullable(uri.getFragment()));
                output.set("queryParameters", parseQuery(context, uri.getRawQuery()));
                return pretty(context, output);
            } catch (Exception ex) {
                throw new IllegalArgumentException("Invalid URL: " + ex.getMessage(), ex);
            }
        }

        private ObjectNode parseQuery(ToolContext context, String rawQuery) {
            ObjectNode parameters = context.objectMapper().createObjectNode();
            if (rawQuery == null || rawQuery.isBlank()) {
                return parameters;
            }
            for (String pair : rawQuery.split("&", -1)) {
                if (pair.isEmpty()) {
                    continue;
                }
                String[] parts = pair.split("=", 2);
                String key = decodeQueryComponent(parts[0]);
                String value = parts.length == 2 ? decodeQueryComponent(parts[1]) : "";
                JsonNode existing = parameters.get(key);
                ArrayNode values;
                if (existing instanceof ArrayNode arrayNode) {
                    values = arrayNode;
                } else {
                    values = context.objectMapper().createArrayNode();
                    parameters.set(key, values);
                }
                values.add(value);
            }
            return parameters;
        }

        private String decodeQueryComponent(String value) {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        }

        private String nullable(String value) {
            return value == null ? "" : value;
        }
    }

    private static final class HashDigestTool extends BaseTool {

        private HashDigestTool() {
            super("hash_digest", "Calculate MD5, SHA-1, or SHA-256 digest.", schema(requiredString("input"), optionalString("algorithm")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            String algorithm = optionalText(arguments, "algorithm", "SHA-256")
                    .toUpperCase(Locale.ROOT)
                    .replace("SHA1", "SHA-1")
                    .replace("SHA256", "SHA-256");
            if (!List.of("MD5", "SHA-1", "SHA-256").contains(algorithm)) {
                throw new IllegalArgumentException("algorithm must be MD5, SHA-1, or SHA-256");
            }
            try {
                MessageDigest digest = MessageDigest.getInstance(algorithm);
                byte[] bytes = digest.digest(requiredText(arguments, "input").getBytes(StandardCharsets.UTF_8));
                StringBuilder output = new StringBuilder(bytes.length * 2);
                for (byte value : bytes) {
                    output.append(String.format("%02x", value));
                }
                return output.toString();
            } catch (Exception ex) {
                throw new IllegalArgumentException("Hash failed: " + ex.getMessage(), ex);
            }
        }
    }

    private static final class HmacDigestTool extends BaseTool {

        private HmacDigestTool() {
            super(
                    "hmac_digest",
                    "Calculate HMAC digest with SHA-1, SHA-256, or SHA-512.",
                    schema(requiredString("input"), requiredString("secret"), optionalString("algorithm"))
            );
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            String algorithm = normalizeHmacAlgorithm(optionalText(arguments, "algorithm", "HmacSHA256"));
            try {
                Mac mac = Mac.getInstance(algorithm);
                mac.init(new SecretKeySpec(requiredText(arguments, "secret").getBytes(StandardCharsets.UTF_8), algorithm));
                return HEX.formatHex(mac.doFinal(requiredText(arguments, "input").getBytes(StandardCharsets.UTF_8)));
            } catch (Exception ex) {
                throw new IllegalArgumentException("HMAC failed: " + ex.getMessage(), ex);
            }
        }

        private String normalizeHmacAlgorithm(String input) {
            String value = input.replace("-", "").replace("_", "").toUpperCase(Locale.ROOT);
            return switch (value) {
                case "SHA1", "HMACSHA1" -> "HmacSHA1";
                case "SHA256", "HMACSHA256" -> "HmacSHA256";
                case "SHA512", "HMACSHA512" -> "HmacSHA512";
                default -> throw new IllegalArgumentException("algorithm must be HmacSHA1, HmacSHA256, or HmacSHA512");
            };
        }
    }

    private static final class UuidGenerateTool extends BaseTool {

        private UuidGenerateTool() {
            super("uuid_generate", "Generate one or more random UUID values.", schema(optionalInteger("count"), optionalBoolean("upperCase")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            int count = clamp(optionalInt(arguments, "count", 1), 1, 1000);
            boolean upperCase = optionalBooleanValue(arguments, "upperCase", false);
            if (count == 1) {
                return formatUuid(UUID.randomUUID(), upperCase);
            }
            ArrayNode values = context.objectMapper().createArrayNode();
            for (int index = 0; index < count; index++) {
                values.add(formatUuid(UUID.randomUUID(), upperCase));
            }
            return pretty(context, values);
        }

        private String formatUuid(UUID uuid, boolean upperCase) {
            String value = uuid.toString();
            return upperCase ? value.toUpperCase(Locale.ROOT) : value;
        }
    }

    private static final class RandomStringTool extends BaseTool {

        private RandomStringTool() {
            super(
                    "random_string",
                    "Generate secure random strings with common character sets.",
                    schema(optionalInteger("length"), optionalInteger("count"), optionalString("charset"))
            );
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            int length = clamp(optionalInt(arguments, "length", 32), 1, 4096);
            int count = clamp(optionalInt(arguments, "count", 1), 1, 1000);
            String alphabet = alphabet(optionalText(arguments, "charset", "alphanumeric"));
            if (count == 1) {
                return randomString(length, alphabet);
            }
            ArrayNode values = context.objectMapper().createArrayNode();
            for (int index = 0; index < count; index++) {
                values.add(randomString(length, alphabet));
            }
            return pretty(context, values);
        }

        private String randomString(int length, String alphabet) {
            StringBuilder output = new StringBuilder(length);
            for (int index = 0; index < length; index++) {
                output.append(alphabet.charAt(SECURE_RANDOM.nextInt(alphabet.length())));
            }
            return output.toString();
        }

        private String alphabet(String charset) {
            return switch (charset.toLowerCase(Locale.ROOT)) {
                case "numeric", "digits" -> "0123456789";
                case "hex" -> "0123456789abcdef";
                case "lower", "lowercase" -> "abcdefghijklmnopqrstuvwxyz";
                case "upper", "uppercase" -> "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
                case "alpha", "letters" -> "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
                case "base64url" -> "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_";
                case "ascii" -> "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!#$%&()*+,-./:;<=>?@[]^_{|}~";
                case "alphanumeric" -> "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
                default -> throw new IllegalArgumentException("charset must be alphanumeric, numeric, hex, lower, upper, alpha, base64url, or ascii");
            };
        }
    }

    private static final class TimestampConvertTool extends BaseTool {

        private TimestampConvertTool() {
            super(
                    "timestamp_convert",
                    "Convert Unix timestamp to datetime, or ISO local datetime to timestamp.",
                    schema(requiredString("input"), optionalString("mode"), optionalString("zone"))
            );
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            String mode = optionalText(arguments, "mode", "to_datetime");
            ZoneId zone = ZoneId.of(optionalText(arguments, "zone", "Asia/Shanghai"));
            if ("to_timestamp".equals(mode)) {
                LocalDateTime dateTime = LocalDateTime.parse(requiredText(arguments, "input"));
                return String.valueOf(dateTime.atZone(zone).toInstant().getEpochSecond());
            }
            long raw = Long.parseLong(requiredText(arguments, "input"));
            Instant instant = raw < 10_000_000_000L ? Instant.ofEpochSecond(raw) : Instant.ofEpochMilli(raw);
            return DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(LocalDateTime.ofInstant(instant, zone));
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class JwtParseTool extends BaseTool {

        private JwtParseTool() {
            super("jwt_parse", "Decode a JWT header and payload without verifying its signature.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            String token = requiredText(arguments, "input");
            String[] parts = token.split("\\.", -1);
            if (parts.length < 2 || parts.length > 3) {
                throw new IllegalArgumentException("JWT must have two or three dot-separated parts");
            }
            ObjectNode output = context.objectMapper().createObjectNode();
            output.set("header", decodeJsonPart(context, parts[0], "header"));
            output.set("payload", decodeJsonPart(context, parts[1], "payload"));
            output.put("signaturePresent", parts.length == 3 && !parts[2].isBlank());
            return pretty(context, output);
        }

        private JsonNode decodeJsonPart(ToolContext context, String value, String label) {
            try {
                String decoded = new String(Base64.getUrlDecoder().decode(padBase64Url(value)), StandardCharsets.UTF_8);
                return context.objectMapper().readTree(decoded);
            } catch (Exception ex) {
                throw new IllegalArgumentException("Invalid JWT " + label + ": " + ex.getMessage(), ex);
            }
        }

        private String padBase64Url(String value) {
            int remainder = value.length() % 4;
            if (remainder == 0) {
                return value;
            }
            if (remainder == 1) {
                throw new IllegalArgumentException("Invalid Base64URL length");
            }
            return value + "=".repeat(4 - remainder);
        }
    }

    private static final class RegexTestTool extends BaseTool {

        private RegexTestTool() {
            super(
                    "regex_test",
                    "Run a regular expression and return matches.",
                    schema(requiredString("input"), requiredString("pattern"), optionalBoolean("caseInsensitive"))
            );
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            String input = requiredText(arguments, "input");
            String patternText = requiredText(arguments, "pattern");
            boolean caseInsensitive = optionalBooleanValue(arguments, "caseInsensitive", false);
            try {
                Pattern pattern = Pattern.compile(patternText, caseInsensitive ? Pattern.CASE_INSENSITIVE : 0);
                var matcher = pattern.matcher(input);
                ArrayNode matches = context.objectMapper().createArrayNode();
                while (matcher.find()) {
                    ObjectNode item = context.objectMapper().createObjectNode();
                    item.put("start", matcher.start());
                    item.put("end", matcher.end());
                    item.put("match", matcher.group());
                    matches.add(item);
                }
                return pretty(context, matches);
            } catch (PatternSyntaxException ex) {
                throw new IllegalArgumentException("Invalid regex: " + ex.getMessage(), ex);
            }
        }
    }

    private static final class TextProcessTool extends BaseTool {

        private TextProcessTool() {
            super(
                    "text_process",
                    "Process text: trim_lines, remove_empty_lines, unique_lines, sort_lines, upper, lower, stats.",
                    schema(requiredString("input"), optionalString("operation"))
            );
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            String input = requiredText(arguments, "input");
            String operation = optionalText(arguments, "operation", "trim_lines");
            return switch (operation) {
                case "trim_lines" -> input.lines().map(String::trim).reduce((a, b) -> a + System.lineSeparator() + b).orElse("");
                case "remove_empty_lines" -> input.lines().filter(line -> !line.isBlank()).reduce((a, b) -> a + System.lineSeparator() + b).orElse("");
                case "unique_lines" -> String.join(System.lineSeparator(), input.lines().distinct().toList());
                case "sort_lines" -> String.join(System.lineSeparator(), input.lines().sorted().toList());
                case "upper" -> input.toUpperCase(Locale.ROOT);
                case "lower" -> input.toLowerCase(Locale.ROOT);
                case "stats" -> textStats(context, input);
                default -> throw new IllegalArgumentException("Unsupported text operation: " + operation);
            };
        }

        private String textStats(ToolContext context, String input) {
            ObjectNode output = context.objectMapper().createObjectNode();
            output.put("characters", input.length());
            output.put("charactersNoWhitespace", input.replaceAll("\\s", "").length());
            output.put("lines", input.isEmpty() ? 0 : input.split("\\R", -1).length);
            output.put("words", input.isBlank() ? 0 : input.trim().split("\\s+").length);
            return pretty(context, output);
        }
    }

    private static final class QrGenerateTool extends BaseTool {

        private final QrCodeService qrCodeService;

        private QrGenerateTool(QrCodeService qrCodeService) {
            super(
                    "qr_generate",
                    "Generate QR code as PNG data URL and SVG.",
                    schema(requiredString("content"), optionalInteger("size"), optionalInteger("margin"), optionalString("darkColor"), optionalString("lightColor"))
            );
            this.qrCodeService = qrCodeService;
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            QrCodeRequest request = new QrCodeRequest(
                    requiredText(arguments, "content"),
                    optionalInt(arguments, "size", 320),
                    optionalInt(arguments, "margin", 2),
                    optionalText(arguments, "darkColor", "#111827"),
                    optionalText(arguments, "lightColor", "#ffffff")
            );
            return pretty(context, qrCodeService.generate(request));
        }
    }

    private static final class DnsResolveTool extends BaseTool {

        private final NetworkToolService networkToolService;

        private DnsResolveTool(NetworkToolService networkToolService) {
            super("dns_resolve", "Resolve a host name or IP address locally.", schema(requiredString("host")));
            this.networkToolService = networkToolService;
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            return pretty(context, networkToolService.resolve(new NetworkResolveRequest(requiredText(arguments, "host"))));
        }
    }
}
