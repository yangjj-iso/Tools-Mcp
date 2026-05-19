package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Connect to host:port via TLS and report the certificate chain. */
public final class TlsInspectTool extends AbstractToolPlugin {

    public TlsInspectTool() {
        super(
                "tls_inspect",
                "Open a TLS connection and return the negotiated session and certificate chain.",
                schema(
                        requiredString("host"),
                        optionalInteger("port"),
                        optionalInteger("timeoutMs"),
                        optionalString("sni")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String host = requiredText(arguments, "host");
        int port = clamp(optionalInt(arguments, "port", 443), 1, 65535);
        int timeoutMs = clamp(optionalInt(arguments, "timeoutMs", 5000), 200, 30000);
        String sni = optionalText(arguments, "sni", host);

        SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
        try (Socket plain = new Socket();
             SSLSocket socket = (SSLSocket) factory.createSocket()) {
            plain.close();
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            socket.setSoTimeout(timeoutMs);
            SSLParameters params = socket.getSSLParameters();
            params.setServerNames(List.of(new SNIHostName(sni)));
            socket.setSSLParameters(params);
            socket.startHandshake();

            ObjectNode output = context.objectMapper().createObjectNode();
            output.put("host", host);
            output.put("port", port);
            output.put("sni", sni);
            output.put("protocol", socket.getSession().getProtocol());
            output.put("cipherSuite", socket.getSession().getCipherSuite());

            ArrayNode chain = context.objectMapper().createArrayNode();
            for (Certificate cert : socket.getSession().getPeerCertificates()) {
                if (cert instanceof X509Certificate x509) {
                    chain.add(describeCertificate(context, x509));
                }
            }
            output.set("certificateChain", chain);
            return pretty(context, output);
        } catch (IOException ex) {
            throw new IllegalStateException("TLS inspect failed: " + ex.getMessage(), ex);
        } catch (Exception ex) {
            throw new IllegalStateException("TLS inspect failed: " + ex.getMessage(), ex);
        }
    }

    private static ObjectNode describeCertificate(ToolContext context, X509Certificate certificate) throws Exception {
        ObjectNode node = context.objectMapper().createObjectNode();
        node.put("subject", certificate.getSubjectX500Principal().getName());
        node.put("issuer", certificate.getIssuerX500Principal().getName());
        node.put("serialNumber", certificate.getSerialNumber().toString(16));
        node.put("signatureAlgorithm", certificate.getSigAlgName());
        node.put("notBefore", formatInstant(certificate.getNotBefore().toInstant()));
        node.put("notAfter", formatInstant(certificate.getNotAfter().toInstant()));
        node.put("sha256Fingerprint", fingerprint("SHA-256", certificate.getEncoded()));
        node.put("sha1Fingerprint", fingerprint("SHA-1", certificate.getEncoded()));

        ArrayNode sans = context.objectMapper().createArrayNode();
        var altNames = certificate.getSubjectAlternativeNames();
        if (altNames != null) {
            for (var entry : altNames) {
                if (entry.size() >= 2 && entry.get(1) != null) {
                    sans.add(entry.get(1).toString());
                }
            }
        }
        node.set("subjectAlternativeNames", sans);
        return node;
    }

    private static String fingerprint(String algorithm, byte[] data) throws Exception {
        MessageDigest digest = MessageDigest.getInstance(algorithm);
        byte[] bytes = digest.digest(data);
        return formatColonHex(bytes);
    }

    private static String formatColonHex(byte[] data) {
        String hex = HexFormat.of().formatHex(data).toUpperCase();
        StringBuilder out = new StringBuilder(hex.length() + (hex.length() / 2) - 1);
        for (int index = 0; index < hex.length(); index += 2) {
            if (index > 0) {
                out.append(':');
            }
            out.append(hex, index, index + 2);
        }
        return out.toString();
    }

    private static String formatInstant(Instant instant) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(instant.atOffset(ZoneOffset.UTC));
    }
}
