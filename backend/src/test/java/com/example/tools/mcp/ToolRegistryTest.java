package com.example.tools.mcp;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.spi.ToolContext;
import com.example.tools.spi.ToolPlugin;
import com.example.tools.spi.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ToolRegistryTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ToolContext context = new ToolContext(objectMapper);

    @Test
    void callsBuiltinToolsThroughRegistry() throws Exception {
        ToolRegistry registry = ToolRegistry.withBuiltinTools(objectMapper);
        ObjectNode args = objectMapper.createObjectNode();
        args.put("input", "hello");
        args.put("algorithm", "SHA-256");

        String output = registry.call("hash_digest", args, context);

        assertTrue(output.matches("[0-9a-f]{64}"));
        assertTrue(registry.specs().stream().anyMatch(spec -> "json_format".equals(spec.name())));
    }

    @Test
    void rejectsDuplicateToolNames() {
        ToolRegistry registry = new ToolRegistry();
        registry.register(new EchoPlugin("echo"));

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> registry.register(new EchoPlugin("echo"))
        );

        assertEquals("Duplicate tool name: echo", error.getMessage());
    }

    @Test
    void loadsExternalPluginJarsWithServiceLoader(@TempDir Path tempDir) throws Exception {
        Path pluginDir = tempDir.resolve("plugins");
        Files.createDirectories(pluginDir);
        createExternalPluginJar(pluginDir);

        try (ToolRegistry registry = new ToolRegistry()) {
            int loaded = registry.loadExternalPlugins(pluginDir);
            ObjectNode args = objectMapper.createObjectNode();
            args.put("input", "from jar");

            assertEquals(1, loaded);
            assertEquals("from jar", registry.call("external_echo", args, context));
        }
    }

    private void createExternalPluginJar(Path pluginDir) throws Exception {
        Path sourceRoot = pluginDir.resolve("src");
        Path classesRoot = pluginDir.resolve("classes");
        Path packageDir = sourceRoot.resolve("testplugin");
        Files.createDirectories(packageDir);
        Files.createDirectories(classesRoot);

        Path source = packageDir.resolve("ExternalEchoPlugin.java");
        Files.writeString(source, """
                package testplugin;

                import com.example.tools.spi.ToolContext;
                import com.example.tools.spi.ToolPlugin;
                import com.example.tools.spi.ToolSpec;
                import com.fasterxml.jackson.databind.JsonNode;
                import static com.example.tools.spi.ToolSchemas.requiredString;
                import static com.example.tools.spi.ToolSchemas.schema;

                public class ExternalEchoPlugin implements ToolPlugin {
                    @Override
                    public ToolSpec spec() {
                        return new ToolSpec("external_echo", "External echo test.", schema(requiredString("input")));
                    }

                    @Override
                    public String call(JsonNode arguments, ToolContext context) {
                        return arguments.path("input").asText();
                    }
                }
                """);

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("JDK compiler is required for this test");
        }
        int result = compiler.run(
                null,
                null,
                null,
                "-classpath",
                System.getProperty("java.class.path"),
                "-d",
                classesRoot.toString(),
                source.toString()
        );
        assertEquals(0, result);

        Path serviceFile = classesRoot.resolve("META-INF/services/com.example.tools.spi.ToolPlugin");
        Files.createDirectories(serviceFile.getParent());
        Files.writeString(serviceFile, "testplugin.ExternalEchoPlugin" + System.lineSeparator());
        createJar(classesRoot, pluginDir.resolve("external-echo-plugin.jar"));
    }

    private void createJar(Path classesRoot, Path jarPath) throws IOException {
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jarPath))) {
            try (var files = Files.walk(classesRoot)) {
                for (Path file : files.filter(Files::isRegularFile).toList()) {
                    String entryName = classesRoot.relativize(file).toString().replace(File.separatorChar, '/');
                    out.putNextEntry(new JarEntry(entryName));
                    Files.copy(file, out);
                    out.closeEntry();
                }
            }
        }
    }

    private static final class EchoPlugin implements ToolPlugin {

        private final String name;

        private EchoPlugin(String name) {
            this.name = name;
        }

        @Override
        public ToolSpec spec() {
            return new ToolSpec(name, "Echo test.", schema(requiredString("input")));
        }

        @Override
        public String call(JsonNode arguments, ToolContext context) {
            return arguments.path("input").asText();
        }
    }
}
