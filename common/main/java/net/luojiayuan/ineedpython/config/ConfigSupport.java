package net.luojiayuan.ineedpython.config;

import java.nio.file.Files;
import java.nio.file.Path;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Loads, saves and mutates the global configuration. */
public final class ConfigSupport {

    private static final Logger LOGGER = LoggerFactory.getLogger("ineedpython/config");
    private static INeedPythonConfig config;

    private ConfigSupport() {
    }

    public static synchronized INeedPythonConfig load(Path gameDir) {
        if (config != null) {
            return config;
        }
        try {
            Path configFile = gameDir.resolve("config").resolve("ineedpython.json");
            boolean existed = Files.isRegularFile(configFile);
            AutoConfig.register(INeedPythonConfig.class, GsonConfigSerializer::new);
            if (existed) {
                config = AutoConfig.getConfigHolder(INeedPythonConfig.class).getConfig();
            } else {
                config = new INeedPythonConfig();
                AutoConfig.getConfigHolder(INeedPythonConfig.class).setConfig(config);
                AutoConfig.getConfigHolder(INeedPythonConfig.class).save();
            }
        } catch (Throwable t) {
            LOGGER.error("Failed to load config, using defaults", t);
            config = fallbackDefaults();
        }
        return config;
    }

    public static synchronized INeedPythonConfig get() {
        return config == null ? fallbackDefaults() : config;
    }

    public static synchronized void save() {
        try {
            AutoConfig.getConfigHolder(INeedPythonConfig.class).save();
        } catch (Throwable t) {
            LOGGER.warn("Failed to save config: {}", t.toString());
        }
    }

    public static synchronized void setNamespaceDisabled(String namespace, boolean disabled) {
        INeedPythonConfig current = get();
        if (current.disabledNamespaces == null) {
            current.disabledNamespaces = new java.util.ArrayList<>();
        }
        if (disabled) {
            if (!current.disabledNamespaces.contains(namespace)) {
                current.disabledNamespaces.add(namespace);
            }
        } else {
            current.disabledNamespaces.remove(namespace);
        }
        save();
    }

    private static INeedPythonConfig fallbackDefaults() {
        INeedPythonConfig defaults = new INeedPythonConfig();
        defaults.disabledNamespaces = new java.util.ArrayList<>();
        return defaults;
    }
}
