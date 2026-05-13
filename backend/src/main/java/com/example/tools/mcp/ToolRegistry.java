package com.example.tools.mcp;

import com.example.tools.spi.ToolContext;
import com.example.tools.spi.ToolPlugin;
import com.example.tools.spi.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.stream.Stream;

public final class ToolRegistry implements AutoCloseable {

    private static final String PLUGIN_PATH_ENV = "TOOLS_MCP_PLUGINS";

    private final Map<String, ToolPlugin> plugins = new LinkedHashMap<>();
    private final List<URLClassLoader> externalClassLoaders = new ArrayList<>();

    public static ToolRegistry withBuiltinTools(ObjectMapper objectMapper) {
        ToolRegistry registry = new ToolRegistry();
        BuiltinToolPlugins.create(objectMapper).forEach(registry::register);
        return registry;
    }

    public void register(ToolPlugin plugin) {
        Objects.requireNonNull(plugin, "plugin");
        ToolSpec spec = Objects.requireNonNull(plugin.spec(), "plugin.spec()");
        if (spec.name() == null || spec.name().isBlank()) {
            throw new IllegalArgumentException("Tool name must not be blank");
        }
        if (plugins.containsKey(spec.name())) {
            throw new IllegalArgumentException("Duplicate tool name: " + spec.name());
        }
        plugins.put(spec.name(), plugin);
    }

    public List<ToolSpec> specs() {
        return plugins.values().stream().map(ToolPlugin::spec).toList();
    }

    public String call(String name, JsonNode arguments, ToolContext context) throws Exception {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Missing tool name");
        }
        ToolPlugin plugin = plugins.get(name);
        if (plugin == null) {
            throw new IllegalArgumentException("Unknown tool: " + name);
        }
        JsonNode args = arguments == null || arguments.isNull() || arguments.isMissingNode()
                ? context.objectMapper().createObjectNode()
                : arguments;
        return plugin.call(args, context);
    }

    public int loadExternalPlugins(Collection<Path> pluginDirectories) {
        int loaded = 0;
        Set<Path> uniqueDirectories = new LinkedHashSet<>(pluginDirectories);
        for (Path pluginDirectory : uniqueDirectories) {
            loaded += loadExternalPlugins(pluginDirectory);
        }
        return loaded;
    }

    public int loadExternalPlugins(Path pluginDirectory) {
        if (pluginDirectory == null || !Files.isDirectory(pluginDirectory)) {
            return 0;
        }

        List<URL> urls = pluginJarUrls(pluginDirectory);
        if (urls.isEmpty()) {
            return 0;
        }

        URLClassLoader classLoader = new URLClassLoader(urls.toArray(URL[]::new), ToolPlugin.class.getClassLoader());
        int loaded = 0;
        try {
            ServiceLoader<ToolPlugin> loader = ServiceLoader.load(ToolPlugin.class, classLoader);
            for (ToolPlugin plugin : loader) {
                register(plugin);
                loaded++;
            }
            externalClassLoaders.add(classLoader);
            return loaded;
        } catch (RuntimeException ex) {
            closeQuietly(classLoader);
            throw ex;
        } catch (ServiceConfigurationError ex) {
            closeQuietly(classLoader);
            throw new IllegalStateException("Failed to load MCP tool plugins from " + pluginDirectory + ": " + ex.getMessage(), ex);
        }
    }

    public static List<Path> defaultPluginDirectories() {
        Set<Path> directories = new LinkedHashSet<>();
        String configured = System.getenv(PLUGIN_PATH_ENV);
        if (configured != null && !configured.isBlank()) {
            for (String item : configured.split(File.pathSeparator)) {
                if (!item.isBlank()) {
                    directories.add(Path.of(item).toAbsolutePath().normalize());
                }
            }
        }

        directories.add(Path.of("plugins").toAbsolutePath().normalize());
        directories.add(Path.of("backend", "plugins").toAbsolutePath().normalize());
        Path jarDirectory = jarDirectory();
        if (jarDirectory != null) {
            directories.add(jarDirectory.resolve("plugins").toAbsolutePath().normalize());
            Path jarParent = jarDirectory.getParent();
            if (jarParent != null) {
                directories.add(jarParent.resolve("plugins").toAbsolutePath().normalize());
            }
        }
        return List.copyOf(directories);
    }

    @Override
    public void close() throws IOException {
        IOException failure = null;
        for (URLClassLoader classLoader : externalClassLoaders) {
            try {
                classLoader.close();
            } catch (IOException ex) {
                if (failure == null) {
                    failure = ex;
                } else {
                    failure.addSuppressed(ex);
                }
            }
        }
        externalClassLoaders.clear();
        if (failure != null) {
            throw failure;
        }
    }

    private static List<URL> pluginJarUrls(Path pluginDirectory) {
        try (Stream<Path> stream = Files.list(pluginDirectory)) {
            return stream
                    .filter(path -> Files.isRegularFile(path) && path.getFileName().toString().endsWith(".jar"))
                    .map(path -> {
                        try {
                            return path.toUri().toURL();
                        } catch (Exception ex) {
                            throw new IllegalArgumentException("Invalid plugin jar path: " + path, ex);
                        }
                    })
                    .toList();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to scan plugin directory " + pluginDirectory + ": " + ex.getMessage(), ex);
        }
    }

    private static Path jarDirectory() {
        try {
            URL location = ToolRegistry.class.getProtectionDomain().getCodeSource().getLocation();
            if (location == null) {
                return null;
            }
            Path path = Path.of(location.toURI()).toAbsolutePath().normalize();
            if (Files.isRegularFile(path)) {
                return path.getParent();
            }
            return path;
        } catch (Exception ex) {
            return null;
        }
    }

    private static void closeQuietly(URLClassLoader classLoader) {
        try {
            classLoader.close();
        } catch (IOException ignored) {
            // Keep plugin load errors focused on the original cause.
        }
    }
}
