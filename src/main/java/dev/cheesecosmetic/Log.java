package dev.cheesecosmetic;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Log {
    public static final Logger LOGGER = LoggerFactory.getLogger("cheesecosmetic");
    private static final Set<String> ONCE = ConcurrentHashMap.newKeySet();

    private Log() {
    }

    public static void warnOnce(String key, String message, Object... args) {
        if (ONCE.add(key)) LOGGER.warn(message, args);
    }

    public static void info(String message, Object... args) {
        LOGGER.info(message, args);
    }

    public static void warn(String message, Object... args) {
        LOGGER.warn(message, args);
    }

    public static void debug(String message, Object... args) {
        LOGGER.debug(message, args);
    }

    public static void resetOnce() {
        ONCE.clear();
    }
}
