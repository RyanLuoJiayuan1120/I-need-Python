package net.luojiayuan.ineedpython;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.luojiayuan.ineedpython.config.ConfigSupport;
import net.luojiayuan.ineedpython.config.INeedPythonConfig;
import net.luojiayuan.ineedpython.datapack.DatapackPythonLoader;
import net.luojiayuan.ineedpython.runtime.EventData;
import java.util.Set;
import net.luojiayuan.ineedpython.runtime.EventNames;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Platform-neutral bootstrap and global state of the datapack Python runtime. */
public final class INeedPythonRuntime {

    public static final String MOD_ID = "ineedpython";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final AtomicInteger WORKER = new AtomicInteger();

    private static ExecutorService asyncExecutor;
    private static MinecraftServer server;
    private static DatapackPythonLoader loader;
    private static INeedPythonConfig config;

    private INeedPythonRuntime() {
    }

    public static synchronized void start(MinecraftServer minecraftServer, Path gameDir) {
        if (loader != null) {
            return;
        }
        server = minecraftServer;
        config = ConfigSupport.load(gameDir);
        asyncExecutor = Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "ineedpython-worker-" + WORKER.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
        loader = new DatapackPythonLoader(gameDir, () -> server, asyncExecutor, config);
        if (config.enabled) {
            loader.rebuild();
            loader.dispatch(EventNames.SERVER_STARTED, EventData.simple(EventNames.SERVER_STARTED, "server"));
            LOGGER.info("[ineedpython] datapack Python runtime started (gameDir={})", gameDir);
        } else {
            LOGGER.info("[ineedpython] datapack Python is disabled in config; not loading scripts");
        }
    }

    public static synchronized void stop() {
        if (loader == null) {
            return;
        }
        loader.dispatch(EventNames.SERVER_STOPPING, EventData.simple(EventNames.SERVER_STOPPING, "server"));
        loader.close();
        loader = null;
        server = null;
        if (asyncExecutor != null) {
            asyncExecutor.shutdownNow();
            asyncExecutor = null;
        }
    }

    public static synchronized void tick() {
        if (loader != null) {
            loader.tick();
        }
    }

    public static synchronized void markDatapacksChanged() {
        if (loader != null) {
            loader.markDirty();
        }
    }

    public static void dispatch(String event, EventData data) {
        DatapackPythonLoader current;
        synchronized (INeedPythonRuntime.class) {
            current = loader;
        }
        if (current != null) {
            current.dispatch(event, data);
        }
    }

    public static synchronized List<String> describeNamespaces() {
        if (loader == null) {
            return List.of("The datapack Python runtime is not running.");
        }
        return loader.describeNamespaces();
    }

    public static synchronized String describeNamespace(String namespace) {
        if (loader == null) {
            return "The datapack Python runtime is not running.";
        }
        return loader.describeNamespace(namespace);
    }

    public static synchronized List<String> errors(String namespace) {
        if (loader == null) {
            return List.of("The datapack Python runtime is not running.");
        }
        return loader.errors(namespace);
    }

    public static synchronized void setNamespaceEnabled(String namespace, boolean enabled) {
        if (loader != null) {
            loader.setEnabled(namespace, enabled);
        }
    }

    public static synchronized Set<String> commandNames() {
        return loader == null ? Set.of() : loader.commandNames();
    }

    public static synchronized boolean runCommand(String name, String rawArgs) {
        return loader != null && loader.runCommand(name, rawArgs);
    }

    public static synchronized boolean allowedToRun(String name, CommandSourceStack source) {
        int permission = loader == null ? 0 : loader.commandPermission(name);
        if (permission <= 0) {
            return true;
        }
        try {
            return source.getEntity() instanceof ServerPlayer player
                    && source.getServer().getPlayerList().isOp(player.nameAndId());
        } catch (Throwable t) {
            return false;
        }
    }

    public static synchronized void reloadNow() {
        if (loader != null) {
            loader.reloadNow();
        }
    }

    public static synchronized INeedPythonConfig config() {
        return config;
    }

    public static ExecutorService asyncExecutor() {
        return asyncExecutor;
    }

    public static MinecraftServer server() {
        return server;
    }

    public static synchronized boolean isRunning() {
        return loader != null;
    }
}
