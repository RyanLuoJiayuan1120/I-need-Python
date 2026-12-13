package net.luojiayuan.ineedpython.runtime;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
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
import org.graalvm.polyglot.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One datapack namespace: Python host, handlers, scheduler tasks and failure state. */
public final class NamespaceRuntime implements AutoCloseable {

    private static final int MAX_RECENT_ERRORS = 5;

    private final String namespace;
    private final ScriptManifest manifest;
    private final Path scriptDir;
    private final Path stateDir;
    private final ExecutorService asyncExecutor;
    private final Logger logger;
    private final PythonHost host;
    private final PythonContext ctx;
    private final Map<String, List<Handler>> handlers = new LinkedHashMap<>();
    private final Map<String, CommandHandler> commands = new LinkedHashMap<>();
    private final List<ScheduledTask> scheduledTasks = new CopyOnWriteArrayList<>();
    private final Deque<String> recentErrors = new ArrayDeque<>();
    private final int maxConsecutiveFailures;
    private final long callbackTimeoutMillis;

    private final AtomicInteger consecutiveFailures = new AtomicInteger();
    private volatile boolean disabled;
    private long tickCounter;
    private boolean closed;
    private int loadedScripts;
    private int handlerTotal;

    private record CommandHandler(Object callable, int permission) {
    }

    private NamespaceRuntime(String namespace, ScriptManifest manifest, Path scriptDir, Path stateDir,
                             ExecutorService asyncExecutor, Logger logger, PythonHost host,
                             int maxConsecutiveFailures, long callbackTimeoutMillis) {
        this.namespace = namespace;
        this.manifest = manifest;
        this.scriptDir = scriptDir.toAbsolutePath().normalize();
        this.stateDir = stateDir.toAbsolutePath().normalize();
        this.asyncExecutor = asyncExecutor;
        this.logger = logger;
        this.host = host;
        this.maxConsecutiveFailures = Math.max(1, maxConsecutiveFailures);
        this.callbackTimeoutMillis = Math.max(1L, callbackTimeoutMillis);
        this.ctx = new PythonContext(namespace,
                new CommandsApi(INeedPythonRuntime::server, logger),
                new FilesApi(this.scriptDir, this.stateDir),
                new SchedulerApi(this),
                new PythonLogger(logger));
    }

    public static NamespaceRuntime create(String namespace, ScriptManifest manifest, Path scriptDir,
                                          Path stateDir, ExecutorService asyncExecutor,
                                          String runtimeModuleSource, int maxConsecutiveFailures,
                                          int callbackTimeoutMillis) {
        Logger logger = LoggerFactory.getLogger("ineedpython/" + namespace);
        PythonHost host = PythonRuntime.createHost(PythonHostOptions.builder(namespace)
                .logger(logger)
                .addPath(scriptDir.toString())
                .build());
        NamespaceRuntime runtime = new NamespaceRuntime(namespace, manifest, scriptDir, stateDir,
                asyncExecutor, logger, host, maxConsecutiveFailures, callbackTimeoutMillis);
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
                recordError("load " + relative + ": " + t);
            }
        }
        this.loadedScripts = loaded;
        rebuildHandlers();
        rebuildCommands();
        this.handlerTotal = countHandlers();
        logger.info("[{}] ready: {} script(s), {} handler(s)", namespace, loaded, handlerTotal);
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
                recordError("handlers " + event + ": " + t);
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

    private void rebuildCommands() {
        commands.clear();
        Value list;
        try {
            list = (Value) host.eval("__import__('ineedpython').get_commands()");
        } catch (Throwable t) {
            recordError("commands: " + t);
            return;
        }
        if (list == null || !list.hasArrayElements()) {
            return;
        }
        long size = list.getArraySize();
        for (long i = 0; i < size; i++) {
            Value entry = list.getArrayElement(i);
            if (entry == null || !entry.hasArrayElements() || entry.getArraySize() < 3) {
                continue;
            }
            String name = entry.getArrayElement(0).asString();
            int permission = entry.getArrayElement(1).asInt();
            Object callable = entry.getArrayElement(2);
            if (name == null || !name.matches("[a-z0-9_-]{1,32}") || name.equals("ineedpython")) {
                logger.warn("[{}] ignored invalid command name '{}'", namespace, name);
                continue;
            }
            commands.put(name, new CommandHandler(callable, permission));
        }
    }

    public java.util.Set<String> commandNames() {
        return java.util.Set.copyOf(commands.keySet());
    }

    public boolean hasCommand(String name) {
        return commands.containsKey(name);
    }

    public int commandPermission(String name) {
        CommandHandler handler = commands.get(name);
        return handler == null ? 0 : handler.permission();
    }

    public boolean invokeCommand(String name, String rawArgs) {
        CommandHandler handler = commands.get(name);
        if (handler == null || closed || disabled) {
            return false;
        }
        java.util.List<String> args = rawArgs == null || rawArgs.isBlank()
                ? java.util.List.of()
                : java.util.List.of(rawArgs.trim().split("\\s+"));
        try {
            host.invoke(handler.callable(), ctx, args);
            return true;
        } catch (Throwable t) {
            recordError("command " + name + ": " + t);
            logger.error("[{}] command /{} failed: {}", namespace, name, t.toString());
            return true;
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
                invokePlain(task.task(), "scheduled task");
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

    private void invokePlain(Runnable task, String label) {
        invoke(task::run, label);
    }

    private void invoke(Runnable action, String label) {
        long start = System.nanoTime();
        try {
            action.run();
            consecutiveFailures.set(0);
        } catch (Throwable t) {
            int failures = consecutiveFailures.incrementAndGet();
            String message = label + ": " + t;
            recordError(message);
            logger.error("[{}] callback '{}' failed ({}/{}): {}", namespace, label,
                    failures, maxConsecutiveFailures, t.toString());
            if (failures >= maxConsecutiveFailures) {
                disabled = true;
                logger.error("[{}] circuit breaker tripped after {} consecutive failures; "
                        + "namespace disabled until /ineedpython enable or reload", namespace, failures);
            }
        } finally {
            long millis = (System.nanoTime() - start) / 1_000_000L;
            if (millis > callbackTimeoutMillis) {
                logger.warn("[{}] callback '{}' took {}ms (> {}ms)", namespace, label, millis,
                        callbackTimeoutMillis);
            }
        }
    }

    private void recordError(String message) {
        synchronized (recentErrors) {
            recentErrors.addLast(message);
            while (recentErrors.size() > MAX_RECENT_ERRORS) {
                recentErrors.removeFirst();
            }
        }
    }

    public void scheduleAfter(int ticks, Runnable task) {
        if (!closed) {
            scheduledTasks.add(ScheduledTask.after(ticks, task));
        }
    }

    public void scheduleEvery(int ticks, Runnable task) {
        if (!closed) {
            scheduledTasks.add(ScheduledTask.every(ticks, task));
        }
    }

    public void runAsync(Runnable task) {
        if (closed) {
            return;
        }
        asyncExecutor.execute(() -> {
            try {
                task.run();
            } catch (Throwable t) {
                recordError("async: " + t);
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

    public String statusLine() {
        return String.format("[%s] scripts=%d handlers=%d failures=%d disabled=%s",
                namespace, loadedScripts, handlerTotal, consecutiveFailures.get(), disabled);
    }

    public List<String> errors() {
        synchronized (recentErrors) {
            return List.copyOf(recentErrors);
        }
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
        commands.clear();
        try {
            host.close();
        } catch (Throwable t) {
            logger.warn("[{}] failed to close the Python host: {}", namespace, t.toString());
        }
    }
}
