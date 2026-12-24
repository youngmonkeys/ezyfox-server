package com.tvd12.ezyfoxserver.util;

import org.slf4j.Logger;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class EzyThrottledLogger {

    private final Logger logger;
    private final long intervalMillis;
    private final int maxLogsPerInterval;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public static final long DEFAULT_INTERVAL_MILLIS = 1000L;
    public static final int DEFAULT_MAX_LOGS_PER_INTERVAL = 10;
    private static final String PLACEHOLDER = "{}";

    public EzyThrottledLogger(Logger logger) {
        this(logger, DEFAULT_INTERVAL_MILLIS, DEFAULT_MAX_LOGS_PER_INTERVAL);
    }

    public EzyThrottledLogger(
        Logger logger,
        long intervalMillis,
        int maxLogsPerInterval
    ) {
        this.logger = logger;
        this.intervalMillis = intervalMillis;
        this.maxLogsPerInterval = maxLogsPerInterval;
    }

    public void info(String format, Object... args) {
        log(format, args, true);
    }

    public void infoWithoutStackTrace(String format, Object... args) {
        log(format, args, false);
    }

    private void log(String format, Object[] args, boolean stackTrace) {
        if (!logger.isInfoEnabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        Window window = windows.computeIfAbsent(format, key -> new Window());
        int suppressedCount = 0;
        long suppressedDuration = 0;
        synchronized (window) {
            if (now - window.startTime >= intervalMillis) {
                suppressedCount = window.suppressedCount;
                suppressedDuration = now - window.startTime;
                window.startTime = now;
                window.count = 0;
                window.suppressedCount = 0;
            }
            if (window.count >= maxLogsPerInterval) {
                ++window.suppressedCount;
                return;
            }
            ++window.count;
        }
        if (suppressedCount > 0) {
            logger.info(
                "suppressed {} log(s) in the last {} ms like: {}",
                suppressedCount,
                suppressedDuration,
                format
            );
        }
        if (stackTrace || !hasUnconsumedThrowable(format, args)) {
            logger.info(format, args);
        } else {
            Object[] newArgs = args.clone();
            newArgs[newArgs.length - 1] = newArgs[newArgs.length - 1].toString();
            logger.info(format + " (error: {})", newArgs);
        }
    }

    private static boolean hasUnconsumedThrowable(String format, Object[] args) {
        if (args == null
            || args.length == 0
            || !(args[args.length - 1] instanceof Throwable)
        ) {
            return false;
        }
        return countPlaceholders(format) < args.length;
    }

    private static int countPlaceholders(String format) {
        int count = 0;
        int index = format.indexOf(PLACEHOLDER);
        while (index >= 0) {
            ++count;
            index = format.indexOf(PLACEHOLDER, index + PLACEHOLDER.length());
        }
        return count;
    }

    private static class Window {
        private long startTime;
        private int count;
        private int suppressedCount;
    }
}
