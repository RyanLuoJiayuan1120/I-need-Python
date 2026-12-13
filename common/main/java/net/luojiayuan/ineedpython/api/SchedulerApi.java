package net.luojiayuan.ineedpython.api;

import net.luojiayuan.ineedpython.runtime.NamespaceRuntime;

/** Tick-driven scheduling exposed as {@code ctx.scheduler}. */
public final class SchedulerApi {

    private final NamespaceRuntime owner;

    public SchedulerApi(NamespaceRuntime owner) {
        this.owner = owner;
    }

    /** Runs the callback once after {@code ticks} game ticks (server thread). */
    public void after(int ticks, Runnable task) {
        owner.scheduleAfter(ticks, task);
    }

    /** Runs the callback every {@code ticks} game ticks (server thread). */
    public void every(int ticks, Runnable task) {
        owner.scheduleEvery(ticks, task);
    }

    /** Runs the callback on a background worker thread; never touches the world from there. */
    public void runAsync(Runnable task) {
        owner.runAsync(task);
    }
}
