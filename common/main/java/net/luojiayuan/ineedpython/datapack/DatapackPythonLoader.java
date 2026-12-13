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
    private final Map<String, NamespaceRuntime> namespaces = new LinkedHashMap<>();

    private volatile boolean dirty;
    private volatile boolean closed;
    private String runtimeModuleSource;

    public DatapackPythonLoader(Path gameDir, Supplier<MinecraftServer> serverSupplier,
                                ExecutorService asyncExecutor) {
        this.gameDir = gameDir.toAbsolutePath().normalize();
        this.serverSupplier = serverSupplier;
        this.asyncExecutor = asyncExecutor;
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
            try {
                loadNamespace(manager, namespace);
            } catch (Throwable t) {
                LOGGER.error("[ineedpython] failed to load datapack namespace '{}'", namespace, t);
            }
        }
        LOGGER.info("[ineedpython] loaded {} datapack Python namespace(s)", namespaces.size());
    }

    private void loadNamespace(ResourceManager manager, String namespace) throws IOException {
        Path root = gameDir.resolve("jython-datapack").resolve(namespace);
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
                serverSupplier, gameDir, asyncExecutor, runtimeModuleSource());
        namespaces.put(namespace, runtime);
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
