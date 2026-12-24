package com.tvd12.ezyfoxserver.wrapper;

import com.tvd12.ezyfoxserver.setting.EzyIpConnectionLimitSetting;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class EzyIpConnectionLimiter {

    private final boolean enable;
    private final int maxConnections;
    private final int maxNewConnectionsPerSecond;
    private final Set<String> ignoredIps;
    private final Map<String, Counter> counters = new ConcurrentHashMap<>();
    private final AtomicLong lastCleanUpTime = new AtomicLong();

    private static final long WINDOW_TIME = 1000L;

    public EzyIpConnectionLimiter(EzyIpConnectionLimitSetting setting) {
        this.enable = setting != null && setting.isEnable();
        this.maxConnections = setting != null ? setting.getMaxConnections() : 0;
        this.maxNewConnectionsPerSecond = setting != null
            ? setting.getMaxNewConnectionsPerSecond()
            : 0;
        this.ignoredIps = setting != null && setting.getIgnoredIps() != null
            ? Collections.unmodifiableSet(new HashSet<>(setting.getIgnoredIps()))
            : Collections.emptySet();
    }

    public static String getIp(SocketAddress address) {
        if (!(address instanceof InetSocketAddress)) {
            return null;
        }
        InetSocketAddress inetSocketAddress = (InetSocketAddress) address;
        InetAddress inetAddress = inetSocketAddress.getAddress();
        return inetAddress != null
            ? inetAddress.getHostAddress()
            : inetSocketAddress.getHostString();
    }

    public boolean isLimited(String ip) {
        return enable && ip != null && !ignoredIps.contains(ip);
    }

    public boolean tryAcquire(String ip) {
        if (!isLimited(ip)) {
            return true;
        }
        long now = System.currentTimeMillis();
        cleanUpIfNeeded(now);
        boolean[] acquired = new boolean[1];
        counters.compute(ip, (key, value) -> {
            Counter counter = value != null ? value : new Counter();
            acquired[0] = counter.tryAcquire(
                now,
                maxConnections,
                maxNewConnectionsPerSecond
            );
            return counter;
        });
        return acquired[0];
    }

    public void release(String ip) {
        if (!isLimited(ip)) {
            return;
        }
        long now = System.currentTimeMillis();
        counters.computeIfPresent(ip, (key, counter) -> {
            counter.release();
            return counter.isRemovable(now) ? null : counter;
        });
    }

    public int getConnectionCount(String ip) {
        Counter counter = counters.get(ip);
        return counter != null ? counter.connections : 0;
    }

    public int getTrackedIpCount() {
        return counters.size();
    }

    public void clear() {
        counters.clear();
    }

    private void cleanUpIfNeeded(long now) {
        long lastTime = lastCleanUpTime.getAndUpdate(
            time -> now - time >= WINDOW_TIME ? now : time
        );
        if (now - lastTime < WINDOW_TIME) {
            return;
        }
        for (String ip : counters.keySet()) {
            counters.computeIfPresent(ip, (key, counter) ->
                counter.isRemovable(now) ? null : counter
            );
        }
    }

    private static class Counter {
        private int connections;
        private int newConnections;
        private long windowStartTime;

        private boolean tryAcquire(
            long now,
            int maxConnections,
            int maxNewConnectionsPerSecond
        ) {
            if (now - windowStartTime >= WINDOW_TIME) {
                windowStartTime = now;
                newConnections = 0;
            }
            if (maxNewConnectionsPerSecond > 0
                && newConnections >= maxNewConnectionsPerSecond
            ) {
                return false;
            }
            ++newConnections;
            if (maxConnections > 0 && connections >= maxConnections) {
                return false;
            }
            ++connections;
            return true;
        }

        private void release() {
            if (connections > 0) {
                --connections;
            }
        }

        private boolean isRemovable(long now) {
            return connections <= 0 && now - windowStartTime >= WINDOW_TIME;
        }
    }
}
