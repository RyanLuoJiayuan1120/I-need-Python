package net.luojiayuan.ineedpython;

import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.luojiayuan.ineedpython.datapack.DatapackPythonLoader;
import net.luojiayuan.ineedpython.runtime.EventData;
import net.luojiayuan.ineedpython.runtime.EventNames;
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

    private INeedPythonRuntime() {
    }

    public static synchronized void start(MinecraftServer minecraftServer, Path gameDir) {
        if (loader != null) {
            return;
        }
        server = minecraftServer;
        asyncExecutor = Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "ineedpython-worker-" + WORKER.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
        loader = new DatapackPythonLoader(gameDir, () -> server, asyncExecutor);
        loader.rebuild();
        loader.dispatch(EventNames.SERVER_STARTED, EventData.simple(EventNames.SERVER_STARTED, "server"));
        LOGGER.info("[ineedpython] datapack Python runtime started (gameDir={})", gameDir);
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
