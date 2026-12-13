package net.luojiayuan.ineedpython.datapack;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;
import net.luojiayuan.ineedpython.command.CommandRegistrar;
import net.luojiayuan.ineedpython.config.ConfigSupport;
import net.luojiayuan.ineedpython.config.INeedPythonConfig;
import net.luojiayuan.ineedpython.runtime.EventData;
import net.luojiayuan.ineedpython.runtime.EventNames;
import net.luojiayuan.ineedpython.runtime.NamespaceRuntime;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Scans datapack namespaces, materializes their Python files and manages hosts. */
public final class DatapackPythonLoader implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger("ineedpython");
    private static final String RUNTIME_MODULE = "/assets/ineedpython/ineedpython.py";

    private final Path gameDir;
    private final Supplier<MinecraftServer> serverSupplier;
    private final ExecutorService asyncExecutor;
    private final INeedPythonConfig config;
    private final Map<String, NamespaceRuntime> namespaces = new LinkedHashMap<>();

    private volatile boolean dirty;
    private volatile boolean closed;
    private String runtimeModuleSource;

    public DatapackPythonLoader(Path gameDir, Supplier<MinecraftServer> serverSupplier,
                                ExecutorService asyncExecutor, INeedPythonConfig config) {
        this.gameDir = gameDir.toAbsolutePath().normalize();
        this.serverSupplier = serverSupplier;
        this.asyncExecutor = asyncExecutor;
        this.config = config;
    }

    public void markDirty() {
        dirty = true;
    }

    public void tick() {
        if (closed) {
            return;
        }
        if (dirty) {
            dirty = false;
            rebuild();
        }
        MinecraftServer server = serverSupplier.get();
        if (server == null || !server.isSameThread()) {
            return;
        }
        for (NamespaceRuntime runtime : List.copyOf(namespaces.values())) {
            runtime.tick();
        }
    }

    public void dispatch(String event, EventData data) {
        for (NamespaceRuntime runtime : List.copyOf(namespaces.values())) {
            runtime.dispatch(event, data);
        }
    }

    public synchronized void rebuild() {
        if (closed) {
            return;
        }
        MinecraftServer server = serverSupplier.get();
        if (server == null) {
            dirty = true;
            return;
        }
        closeNamespaces();
        if (!config.enabled) {
            LOGGER.info("[ineedpython] datapack Python is disabled in the config");
            return;
        }
        ResourceManager manager = server.getResourceManager();
        Map<Identifier, Resource> manifests = manager.listResources("python",
                id -> id.getPath().equals("python/scripts.json"));
        if (manifests.isEmpty()) {
            LOGGER.info("[ineedpython] no datapack scripts.json found");
            return;
        }
        List<Identifier> ordered = new ArrayList<>(manifests.keySet());
        ordered.sort(Comparator.comparing(Identifier::toString));
        for (Identifier manifestId : ordered) {
            String namespace = manifestId.getNamespace();
            if (config.disabledNamespaces != null && config.disabledNamespaces.contains(namespace)) {
                LOGGER.info("[ineedpython] namespace '{}' is disabled in the config; skipping", namespace);
                continue;
            }
            try {
                loadNamespace(manager, namespace);
            } catch (Throwable t) {
                LOGGER.error("[ineedpython] failed to load datapack namespace '{}'", namespace, t);
            }
        }
        LOGGER.info("[ineedpython] loaded {} datapack Python namespace(s)", namespaces.size());
        CommandRegistrar.ensureRegistered();
    }

    private void loadNamespace(ResourceManager manager, String namespace) throws IOException {
        Path root = dataRoot().resolve(namespace);
        Path scriptDir = root.resolve("script");
        Path stateDir = root.resolve("state");
        deleteRecursively(scriptDir);
        Files.createDirectories(scriptDir);
        Files.createDirectories(stateDir);

        Map<Identifier, Resource> resources = manager.listResources("python",
                id -> id.getNamespace().equals(namespace));
        if (resources.isEmpty()) {
            LOGGER.warn("[ineedpython] namespace '{}' has a scripts.json but no python files", namespace);
            return;
        }
        for (Map.Entry<Identifier, Resource> entry : resources.entrySet()) {
            String path = entry.getKey().getPath();
            if (!path.startsWith("python/")) {
                continue;
            }
            String relative = path.substring("python/".length());
            if (relative.isEmpty() || relative.contains("..")) {
                continue;
            }
            Path target = scriptDir.resolve(relative).normalize();
            if (!target.startsWith(scriptDir)) {
                continue;
            }
            Files.createDirectories(target.getParent());
            try (InputStream in = entry.getValue().open()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }

        Path manifestFile = scriptDir.resolve("scripts.json");
        ScriptManifest manifest = ScriptManifest.parse(
                Files.isRegularFile(manifestFile)
                        ? Files.readString(manifestFile, StandardCharsets.UTF_8)
                        : "{}");

        NamespaceRuntime runtime = NamespaceRuntime.create(namespace, manifest, scriptDir, stateDir,
                asyncExecutor, runtimeModuleSource(),
                config.maxConsecutiveFailures, config.callbackTimeoutMs);
        namespaces.put(namespace, runtime);
    }

    private Path dataRoot() {
        String configured = config.dataRoot == null || config.dataRoot.isBlank()
                ? "{gamedir}/jython-datapack" : config.dataRoot;
        return gameDir.resolve(configured.replace("{gamedir}", gameDir.toString()))
                .toAbsolutePath().normalize();
    }

    private String runtimeModuleSource() {
        if (runtimeModuleSource == null) {
            try (InputStream in = DatapackPythonLoader.class.getResourceAsStream(RUNTIME_MODULE)) {
                runtimeModuleSource = in == null ? null
                        : new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                LOGGER.error("[ineedpython] failed to read bundled runtime module", e);
            }
        }
        return runtimeModuleSource;
    }

    public synchronized List<String> describeNamespaces() {
        if (namespaces.isEmpty()) {
            return List.of("No datapack Python namespaces are loaded.");
        }
        List<String> lines = new ArrayList<>();
        for (NamespaceRuntime runtime : namespaces.values()) {
            lines.add(runtime.statusLine());
        }
        return lines;
    }

    public synchronized String describeNamespace(String namespace) {
        NamespaceRuntime runtime = namespaces.get(namespace);
        return runtime == null ? "Namespace '" + namespace + "' is not loaded." : runtime.statusLine();
    }

    public synchronized List<String> errors(String namespace) {
        NamespaceRuntime runtime = namespaces.get(namespace);
        if (runtime == null) {
            return List.of("Namespace '" + namespace + "' is not loaded.");
        }
        List<String> errors = runtime.errors();
        return errors.isEmpty() ? List.of("No recent errors for namespace '" + namespace + "'.") : errors;
    }

    public synchronized void setEnabled(String namespace, boolean enabled) {
        ConfigSupport.setNamespaceDisabled(namespace, !enabled);
        NamespaceRuntime runtime = namespaces.remove(namespace);
        if (!enabled && runtime != null) {
            runtime.close();
            LOGGER.info("[ineedpython] namespace '{}' disabled at runtime", namespace);
        } else {
            markDirty();
            LOGGER.info("[ineedpython] namespace '{}' will be {} after the next reload",
                    namespace, enabled ? "enabled" : "disabled");
        }
    }

    public synchronized void reloadNow() {
        rebuild();
    }

    public synchronized java.util.Set<String> commandNames() {
        java.util.Set<String> names = new java.util.LinkedHashSet<>();
        for (NamespaceRuntime runtime : namespaces.values()) {
            names.addAll(runtime.commandNames());
        }
        return java.util.Set.copyOf(names);
    }

    public synchronized int commandPermission(String name) {
        for (NamespaceRuntime runtime : namespaces.values()) {
            if (runtime.hasCommand(name)) {
                return runtime.commandPermission(name);
            }
        }
        return 0;
    }

    public synchronized boolean runCommand(String name, String rawArgs) {
        for (NamespaceRuntime runtime : namespaces.values()) {
            if (runtime.hasCommand(name)) {
                return runtime.invokeCommand(name, rawArgs);
            }
        }
        return false;
    }

    private void closeNamespaces() {
        for (NamespaceRuntime runtime : namespaces.values()) {
            try {
                runtime.close();
            } catch (Throwable t) {
                LOGGER.warn("[ineedpython] failed to close namespace '{}': {}", runtime.namespace(), t.toString());
            }
        }
        namespaces.clear();
    }

    private static void deleteRecursively(Path path) {
        if (path == null || !Files.exists(path)) {
            return;
        }
        try (var stream = Files.walk(path)) {
            stream.sorted(Comparator.reverseOrder()).forEach(child -> {
                try {
                    Files.deleteIfExists(child);
                } catch (IOException ignored) {
                    // best effort
                }
            });
        } catch (IOException ignored) {
            // best effort
        }
    }

    @Override
    public synchronized void close() {
        closed = true;
        closeNamespaces();
    }
}
