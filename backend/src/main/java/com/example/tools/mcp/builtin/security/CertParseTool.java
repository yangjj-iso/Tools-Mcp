package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.ByteArrayInputStream;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HexFormat;

/** Parse an X.509 certificate from PEM or base64 DER. */
public final class CertParseTool extends AbstractToolPlugin {

    public CertParseTool() {
        super(
                "cert_parse",
                "Parse an X.509 certificate from PEM or base64 DER and report key fields.",
                schema(requiredString("input"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        byte[] derBytes = decode(input);
        try {
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            X509Certificate cert = (X509Certificate) factory.generateCertificate(new ByteArrayInputStream(derBytes));
            ObjectNode output = context.objectMapper().createObjectNode();
            output.put("subject", cert.getSubjectX500Principal().getName());
            output.put("issuer", cert.getIssuerX500Principal().getName());
            output.put("serialNumber", cert.getSerialNumber().toString(16));
            output.put("version", cert.getVersion());
            output.put("signatureAlgorithm", cert.getSigAlgName());
            output.put("notBefore", formatInstant(cert.getNotBefore().toInstant()));
            output.put("notAfter", formatInstant(cert.getNotAfter().toInstant()));
            output.put("expired", cert.getNotAfter().toInstant().isBefore(Instant.now()));
            output.put("publicKeyAlgorithm", cert.getPublicKey().getAlgorithm());
            output.put("publicKeyFormat", cert.getPublicKey().getFormat());
            output.put("sha256Fingerprint", colonHex(fingerprint("SHA-256", cert.getEncoded())));
            output.put("sha1Fingerprint", colonHex(fingerprint("SHA-1", cert.getEncoded())));

            ArrayNode sans = context.objectMapper().createArrayNode();
            var altNames = cert.getSubjectAlternativeNames();
            if (altNames != null) {
                for (var entry : altNames) {
                    if (entry.size() >= 2 && entry.get(1) != null) {
                        sans.add(entry.get(1).toString());
                    }
                }
            }
            output.set("subjectAlternativeNames", sans);

            ArrayNode keyUsage = context.objectMapper().createArrayNode();
            boolean[] usage = cert.getKeyUsage();
            if (usage != null) {
                String[] names = {
                        "digitalSignature", "nonRepudiation", "keyEncipherment", "dataEncipherment",
                        "keyAgreement", "keyCertSign", "cRLSign", "encipherOnly", "decipherOnly"
                };
                for (int index = 0; index < usage.length && index < names.length; index++) {
                    if (usage[index]) {
                        keyUsage.add(names[index]);
                    }
                }
            }
            output.set("keyUsage", keyUsage);
            return pretty(context, output);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Failed to parse certificate: " + ex.getMessage(), ex);
        }
    }

    private static byte[] decode(String input) {
        String trimmed = input.trim();
        if (trimmed.contains("-----BEGIN")) {
            int start = trimmed.indexOf("-----BEGIN");
            int header = trimmed.indexOf("-----", start + 10);
            int footer = trimmed.indexOf("-----END");
            if (header < 0 || footer < 0) {
                throw new IllegalArgumentException("Malformed PEM input");
            }
            String body = trimmed.substring(header + 5, footer).replaceAll("\\s+", "");
            return Base64.getDecoder().decode(body);
        }
        return Base64.getDecoder().decode(trimmed.replaceAll("\\s+", ""));
    }

    private static byte[] fingerprint(String algorithm, byte[] data) throws Exception {
        MessageDigest digest = MessageDigest.getInstance(algorithm);
        return digest.digest(data);
    }

    private static String colonHex(byte[] data) {
        String hex = HexFormat.of().formatHex(data).toUpperCase();
        StringBuilder out = new StringBuilder(hex.length() + hex.length() / 2);
        for (int index = 0; index < hex.length(); index += 2) {
            if (index > 0) out.append(':');
            out.append(hex, index, index + 2);
        }
        return out.toString();
    }

    private static String formatInstant(Instant instant) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(instant.atOffset(ZoneOffset.UTC));
    }
}
