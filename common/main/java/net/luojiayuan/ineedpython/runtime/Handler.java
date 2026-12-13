package net.luojiayuan.ineedpython.runtime;

/** A registered Python callback plus its tick interval. */
public final class Handler {

    private final Object callable;
    private final int every;
    private int remaining;

    public Handler(Object callable, int every) {
        this.callable = callable;
        this.every = Math.max(1, every);
        this.remaining = this.every;
    }

    public Object callable() {
        return callable;
    }

    public int every() {
        return every;
    }

    /** Advances the tick counter and reports whether this handler should fire now. */
    public boolean tickDue() {
        if (--remaining <= 0) {
            remaining = every;
            return true;
        }
        return false;
    }
}
