package net.luojiayuan.ineedpython.api;

import org.slf4j.Logger;

/** SLF4J wrapper injected into {@code ctx.logger}, supporting {@code {}} placeholders. */
public final class PythonLogger {

    private final Logger logger;

    public PythonLogger(Logger logger) {
        this.logger = logger;
    }

    public void info(String message, Object... args) {
        logger.info(message, args);
    }

    public void warn(String message, Object... args) {
        logger.warn(message, args);
    }

    public void error(String message, Object... args) {
        logger.error(message, args);
    }

    public void debug(String message, Object... args) {
        logger.debug(message, args);
    }
}
