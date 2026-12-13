package net.luojiayuan.ineedpython.config;

import java.util.ArrayList;
import java.util.List;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;

/** Global configuration for I need Python! (config/ineedpython.json). */
@Config(name = "ineedpython")
public class INeedPythonConfig implements ConfigData {

    public boolean enabled = true;

    /** Permission level required for /ineedpython commands. */
    public int commandPermissionLevel = 2;

    /** Consecutive callback failures before a namespace is disabled. */
    public int maxConsecutiveFailures = 5;

    /** Log a warning when a single callback takes longer than this (milliseconds). */
    public int callbackTimeoutMs = 250;

    /** Namespaces the operator disabled through /ineedpython disable. */
    public List<String> disabledNamespaces = new ArrayList<>();

    /** Root directory for materialized scripts and state files. */
    public String dataRoot = "{gamedir}/jython-datapack";

    public boolean debug = false;
}
