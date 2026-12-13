package net.luojiayuan.ineedpython.runtime;

/** Tick-driven delayed or repeating task created through {@code ctx.scheduler}. */
public final class ScheduledTask {

    private final Runnable task;
    private final int interval;
    private int remaining;

    private ScheduledTask(Runnable task, int delay, int interval) {
        this.task = task;
        this.interval = interval;
        this.remaining = delay;
    }

    public static ScheduledTask after(int ticks, Runnable task) {
        return new ScheduledTask(task, Math.max(0, ticks), 0);
    }

    public static ScheduledTask every(int ticks, Runnable task) {
        int period = Math.max(1, ticks);
        return new ScheduledTask(task, period, period);
    }

    public Runnable task() {
        return task;
    }

    public boolean periodic() {
        return interval > 0;
    }

    public boolean tickDue() {
        if (--remaining <= 0) {
            if (interval > 0) {
                remaining = interval;
            }
            return true;
        }
        return false;
    }
}
