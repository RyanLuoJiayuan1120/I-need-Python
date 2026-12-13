package net.luojiayuan.ineedpython.runtime;

/** Tick-driven delayed or repeating task created through {@code ctx.scheduler}. */
public final class ScheduledTask {

    private final Object callable;
    private final int interval;
    private int remaining;

    private ScheduledTask(Object callable, int delay, int interval) {
        this.callable = callable;
        this.interval = interval;
        this.remaining = delay;
    }

    public static ScheduledTask after(int ticks, Object callable) {
        return new ScheduledTask(callable, Math.max(0, ticks), 0);
    }

    public static ScheduledTask every(int ticks, Object callable) {
        int period = Math.max(1, ticks);
        return new ScheduledTask(callable, period, period);
    }

    public Object callable() {
        return callable;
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
