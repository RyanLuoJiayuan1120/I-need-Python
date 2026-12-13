package net.luojiayuan.ineedpython.runtime;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Java-side registry that the injected {@code ineedpython} Python module writes into. */
public final class HandlerRegistry {

    public record Registration(String event, Object callable, int every) {
    }

    private final Logger logger = LoggerFactory.getLogger("ineedpython/registry");
    private final List<Registration> registrations = new CopyOnWriteArrayList<>();

    public void register(String event, Object callable, int every) {
        if (event == null || event.isBlank() || callable == null) {
            logger.warn("Ignored invalid handler registration (event={})", event);
            return;
        }
        if (!EventNames.isKnown(event)) {
            logger.warn("Ignored handler for unknown event '{}'", event);
            return;
        }
        registrations.add(new Registration(event, callable, Math.max(0, every)));
    }

    public List<Registration> registrations() {
        return List.copyOf(registrations);
    }
}
