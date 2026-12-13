package net.luojiayuan.ineedpython;

import net.luojiayuan.jython.mod.runtime.PythonHost;
import net.luojiayuan.jython.mod.runtime.PythonRuntime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Platform-neutral bootstrap for the datapack Python runtime.
 *
 * <p>M1 scope: prove that the extension mod can create a Python host from the
 * runtime API exposed by jython-mod. Datapack scanning, namespaces and the
 * script API follow in M2.</p>
 */
public final class INeedPythonRuntime {

    public static final String MOD_ID = "ineedpython";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static PythonHost host;

    private INeedPythonRuntime() {
    }

    /** Starts the runtime once the logical server is available. */
    public static synchronized void start(String platform) {
        if (host != null) {
            return;
        }
        try {
            host = PythonRuntime.createHost(MOD_ID, LOGGER);
            Object result = host.eval("20 + 22");
            LOGGER.info("[ineedpython] Python runtime ready on {} (20 + 22 = {})",
                    platform, String.valueOf(result));
        } catch (Throwable t) {
            LOGGER.error("[ineedpython] Failed to start the Python runtime", t);
            if (host != null) {
                host.close();
                host = null;
            }
        }
    }

    /** Closes the runtime when the logical server stops. */
    public static synchronized void stop() {
        if (host == null) {
            return;
        }
        try {
            host.close();
        } finally {
            host = null;
        }
    }

    public static synchronized boolean isRunning() {
        return host != null;
    }
}
