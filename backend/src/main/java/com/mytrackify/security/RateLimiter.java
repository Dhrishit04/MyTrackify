package com.mytrackify.security;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory fixed-window rate limiter keyed by "subject:action"
 * (e.g. admin email + FLAG, or login email + LOGIN). Windows reset every minute.
 *
 * ponytail: in-memory, single-node. For horizontal scaling, replace with Redis.
 */
@Component
public class RateLimiter {

    private static final int DEFAULT_MAX = 10;
    private static final int FLAG_MAX = 50;
    private static final long WINDOW_MS = 60_000;
    /** Keys are attacker-influenced (login emails) — cap the map so it can't grow unbounded. */
    private static final int MAX_KEYS = 10_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public boolean allowRequest(String subject, String action) {
        long now = System.currentTimeMillis();
        if (windows.size() > MAX_KEYS) {
            windows.values().removeIf(w -> now - w.start > WINDOW_MS);
        }
        Window window = windows.compute(subject + ":" + action, (k, existing) -> {
            if (existing == null || now - existing.start > WINDOW_MS) {
                return new Window(now, new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });
        return window.count.get() <= ("FLAG".equals(action) ? FLAG_MAX : DEFAULT_MAX);
    }

    private record Window(long start, AtomicInteger count) {}
}
