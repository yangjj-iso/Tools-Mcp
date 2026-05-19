package com.example.tools.mcp.builtin.network;

import static com.example.tools.spi.ToolSchemas.optionalArray;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import javax.naming.Context;
import javax.naming.NamingEnumeration;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;

/** Extended DNS lookup via JNDI DNS context. */
public final class DnsLookupTool extends AbstractToolPlugin {

    private static final List<String> DEFAULT_TYPES = List.of("A", "AAAA", "MX", "TXT", "CNAME", "NS");
    private static final List<String> SUPPORTED_TYPES = List.of(
            "A", "AAAA", "MX", "TXT", "CNAME", "NS", "PTR", "SRV", "SOA", "CAA"
    );

    public DnsLookupTool() {
        super(
                "dns_lookup",
                "Resolve DNS records via JNDI (A, AAAA, MX, TXT, CNAME, NS, PTR, SRV, SOA, CAA).",
                schema(
                        requiredString("host"),
                        optionalArray("types"),
                        optionalString("server")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String host = requiredText(arguments, "host");
        List<String> requestedTypes = optionalStringList(arguments, "types");
        if (requestedTypes.isEmpty()) {
            requestedTypes = DEFAULT_TYPES;
        }
        String server = optionalText(arguments, "server", "");

        for (String type : requestedTypes) {
            if (!SUPPORTED_TYPES.contains(type.toUpperCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Unsupported DNS type: " + type);
            }
        }

        Hashtable<String, String> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
        if (!server.isBlank()) {
            env.put(Context.PROVIDER_URL, "dns://" + server);
        }
        env.put("com.sun.jndi.dns.timeout.initial", "2000");
        env.put("com.sun.jndi.dns.timeout.retries", "2");

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("host", host);
        if (!server.isBlank()) {
            output.put("server", server);
        }
        ObjectNode records = context.objectMapper().createObjectNode();
        try {
            DirContext dir = new InitialDirContext(env);
            try {
                String[] typesArray = requestedTypes.stream().map(s -> s.toUpperCase(Locale.ROOT)).toArray(String[]::new);
                Attributes attrs = dir.getAttributes(host, typesArray);
                for (String type : typesArray) {
                    Attribute attr = attrs.get(type);
                    ArrayNode values = context.objectMapper().createArrayNode();
                    if (attr != null) {
                        NamingEnumeration<?> enumeration = attr.getAll();
                        while (enumeration.hasMore()) {
                            values.add(String.valueOf(enumeration.next()));
                        }
                    }
                    records.set(type, values);
                }
            } finally {
                dir.close();
            }
        } catch (javax.naming.NamingException ex) {
            throw new IllegalStateException("DNS lookup failed: " + ex.getMessage(), ex);
        }
        output.set("records", records);
        return pretty(context, output);
    }
}
