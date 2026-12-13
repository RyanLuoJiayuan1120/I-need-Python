package net.luojiayuan.ineedpython.runtime;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;
import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.luojiayuan.ineedpython.api.CommandsApi;
import net.luojiayuan.ineedpython.api.FilesApi;
import net.luojiayuan.ineedpython.api.PythonContext;
import net.luojiayuan.ineedpython.api.PythonLogger;
import net.luojiayuan.ineedpython.api.SchedulerApi;
import net.luojiayuan.ineedpython.datapack.ScriptManifest;
import net.luojiayuan.jython.mod.runtime.PythonHost;
import net.luojiayuan.jython.mod.runtime.PythonHostOptions;
import net.luojiayuan.jython.mod.runtime.PythonRuntime;
import net.minecraft.server.MinecraftServer;
import org.graalvm.polyglot.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One datapack namespace: its Python host, registered handlers, scheduler tasks
 * and failure state.
 */
public final class NamespaceRuntime implements AutoCloseable {

    private static final int MAX_CONSECUTIVE_FAILURES = 5;
    private static final long SLOW_CALLBACK_MILLIS = 250L;

    private final String namespace;
    private final ScriptManifest manifest;
    private final Path scriptDir;
    private final Path stateDir;
    private final ExecutorService asyncExecutor;
    private final Logger logger;
    private final PythonHost host;
    private final PythonContext ctx;
    private final Map<String, List<Handler>> handlers = new LinkedHashMap<>();
    private final List<ScheduledTask> scheduledTasks = new CopyOnWriteArrayList<>();

    private int consecutiveFailures;
    private boolean disabled;
    private long tickCounter;
    private boolean closed;

    private NamespaceRuntime(String namespace, ScriptManifest manifest, Path scriptDir, Path stateDir,
                             ExecutorService asyncExecutor, Logger logger, PythonHost host) {
        this.namespace = namespace;
        this.manifest = manifest;
        this.scriptDir = scriptDir.toAbsolutePath().normalize();
        this.stateDir = stateDir.toAbsolutePath().normalize();
        this.asyncExecutor = asyncExecutor;
        this.logger = logger;
        this.host = host;
        this.ctx = new PythonContext(namespace,
                new CommandsApi(INeedPythonRuntime::server, logger),
                new FilesApi(this.scriptDir, this.stateDir),
                new SchedulerApi(this),
                new PythonLogger(logger));
    }

    public static NamespaceRuntime create(String namespace, ScriptManifest manifest, Path scriptDir,
                                          Path stateDir, Supplier<MinecraftServer> serverSupplier,
                                          Path gameDir, ExecutorService asyncExecutor,
                                          String runtimeModuleSource) {
        Logger logger = LoggerFactory.getLogger("ineedpython/" + namespace);
        PythonHost host = PythonRuntime.createHost(PythonHostOptions.builder(namespace)
                .logger(logger)
                .addPath(scriptDir.toString())
                .build());
        NamespaceRuntime runtime = new NamespaceRuntime(namespace, manifest, scriptDir, stateDir,
                asyncExecutor, logger, host);
        runtime.load(runtimeModuleSource);
        return runtime;
    }

    private void load(String runtimeModuleSource) {
        if (runtimeModuleSource == null || runtimeModuleSource.isBlank()) {
            logger.error("[{}] runtime module ineedpython.py is missing from the mod jar", namespace);
            return;
        }
        try {
            host.loadModule("ineedpython", runtimeModuleSource);
        } catch (Throwable t) {
            logger.error("[{}] failed to load the runtime module", namespace, t);
            return;
        }
        int loaded = 0;
        for (String script : manifest.order()) {
            String relative = script.replace('\\', '/');
            Path file = scriptDir.resolve(relative).normalize();
            if (!file.startsWith(scriptDir)) {
                logger.warn("[{}] skipped script outside the namespace: {}", namespace, script);
                continue;
            }
            if (!Files.isRegularFile(file)) {
                logger.warn("[{}] script not found: {}", namespace, script);
                continue;
            }
            try {
                host.loadModule(moduleName(relative), Files.readString(file, StandardCharsets.UTF_8));
                loaded++;
                logger.info("[{}] loaded script {}", namespace, relative);
            } catch (Throwable t) {
                logger.error("[{}] failed to load script {}", namespace, relative, t);
            }
        }
        rebuildHandlers();
        logger.info("[{}] ready: {} script(s), {} handler(s)", namespace, loaded, countHandlers());
        dispatch(EventNames.LOAD, EventData.simple(EventNames.LOAD, namespace));
    }

    private String moduleName(String relative) {
        String base = relative.replace('\\', '/');
        if (base.endsWith(".py")) {
            base = base.substring(0, base.length() - 3);
        }
        return "ineedpython_" + sanitize(namespace) + "_" + sanitize(base);
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^A-Za-z0-9_]", "_");
    }

    private void rebuildHandlers() {
        handlers.clear();
        for (String event : EventNames.ALL) {
            Value list;
            try {
                list = (Value) host.eval("__import__('ineedpython').get_handlers(\"" + event + "\")");
            } catch (Throwable t) {
                logger.warn("[{}] could not read handlers for event '{}': {}",
                        namespace, event, t.toString());
                continue;
            }
            if (list == null || !list.hasArrayElements()) {
                continue;
            }
            long size = list.getArraySize();
            for (long i = 0; i < size; i++) {
                Value entry = list.getArrayElement(i);
                if (entry == null || !entry.hasArrayElements() || entry.getArraySize() < 2) {
                    continue;
                }
                Object callable = entry.getArrayElement(0);
                int every = entry.getArrayElement(1).asInt();
                handlers.computeIfAbsent(event, key -> new ArrayList<>())
                        .add(new Handler(callable, every));
            }
        }
    }

    private int countHandlers() {
        int total = 0;
        for (List<Handler> list : handlers.values()) {
            total += list.size();
        }
        return total;
    }

    public void tick() {
        if (closed || disabled) {
            return;
        }
        tickCounter++;
        for (Handler handler : List.copyOf(handlers.getOrDefault(EventNames.TICK, List.of()))) {
            if (handler.tickDue()) {
                invokeEvent(handler.callable(), EventNames.TICK, EventData.tick(tickCounter));
            }
        }
        for (ScheduledTask task : List.copyOf(scheduledTasks)) {
            if (task.tickDue()) {
                invokePlain(task.callable(), "scheduled task");
                if (!task.periodic()) {
                    scheduledTasks.remove(task);
                }
            }
        }
    }

    public void dispatch(String event, EventData data) {
        if (closed || disabled) {
            return;
        }
        for (Handler handler : List.copyOf(handlers.getOrDefault(event, List.of()))) {
            invokeEvent(handler.callable(), event, data);
        }
    }

    private void invokeEvent(Object callable, String event, EventData data) {
        if (EventNames.isLifecycle(event)) {
            invoke(() -> host.invoke(callable, ctx), event);
        } else {
            invoke(() -> host.invoke(callable, ctx, data), event);
        }
    }

    private void invokePlain(Object callable, String label) {
        invoke(() -> host.invoke(callable), label);
    }

    private void invoke(Runnable action, String label) {
        long start = System.nanoTime();
        try {
            action.run();
            consecutiveFailures = 0;
        } catch (Throwable t) {
            consecutiveFailures++;
            logger.error("[{}] callback '{}' failed ({}/{}): {}", namespace, label,
                    consecutiveFailures, MAX_CONSECUTIVE_FAILURES, t.toString());
            if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                disabled = true;
                logger.error("[{}] circuit breaker tripped after {} consecutive failures; "
                        + "namespace disabled until /reload", namespace, consecutiveFailures);
            }
        } finally {
            long millis = (System.nanoTime() - start) / 1_000_000L;
            if (millis > SLOW_CALLBACK_MILLIS) {
                logger.warn("[{}] callback '{}' took {}ms (> {}ms)", namespace, label, millis,
                        SLOW_CALLBACK_MILLIS);
            }
        }
    }

    public void scheduleAfter(int ticks, Object callable) {
        if (!closed) {
            scheduledTasks.add(ScheduledTask.after(ticks, callable));
        }
    }

    public void scheduleEvery(int ticks, Object callable) {
        if (!closed) {
            scheduledTasks.add(ScheduledTask.every(ticks, callable));
        }
    }

    public void runAsync(Object callable) {
        if (closed) {
            return;
        }
        asyncExecutor.execute(() -> {
            try {
                host.invoke(callable);
            } catch (Throwable t) {
                logger.error("[{}] async task failed: {}", namespace, t.toString());
            }
        });
    }

    public String namespace() {
        return namespace;
    }

    public boolean isDisabled() {
        return disabled;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        dispatch(EventNames.UNLOAD, EventData.simple(EventNames.UNLOAD, namespace));
        closed = true;
        scheduledTasks.clear();
        handlers.clear();
        try {
            host.close();
        } catch (Throwable t) {
            logger.warn("[{}] failed to close the Python host: {}", namespace, t.toString());
        }
    }
}
