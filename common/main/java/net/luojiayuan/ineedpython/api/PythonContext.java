package net.luojiayuan.ineedpython.api;

/** Explicit context object handed to every Python entry point as {@code ctx}. */
public final class PythonContext {

    public final String namespace;
    public final CommandsApi commands;
    public final FilesApi files;
    public final SchedulerApi scheduler;
    public final PythonLogger logger;

    public PythonContext(String namespace, CommandsApi commands, FilesApi files,
                         SchedulerApi scheduler, PythonLogger logger) {
        this.namespace = namespace;
        this.commands = commands;
        this.files = files;
        this.scheduler = scheduler;
        this.logger = logger;
    }
}
