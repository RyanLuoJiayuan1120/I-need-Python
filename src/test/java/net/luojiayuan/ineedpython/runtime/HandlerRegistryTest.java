package net.luojiayuan.ineedpython.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HandlerRegistryTest {

    private final HandlerRegistry registry = new HandlerRegistry();
    private final Object callable = new Object();

    @Test
    void acceptsKnownEvents() {
        registry.register(EventNames.LOAD, callable, 0);
        registry.register(EventNames.TICK, callable, 20);
        assertEquals(2, registry.registrations().size());
        assertEquals(20, registry.registrations().get(1).every());
    }

    @Test
    void ignoresUnknownEventsAndInvalidCallables() {
        registry.register("unknown_event", callable, 0);
        registry.register(EventNames.LOAD, null, 0);
        registry.register(null, callable, 0);
        assertEquals(0, registry.registrations().size());
    }
}
