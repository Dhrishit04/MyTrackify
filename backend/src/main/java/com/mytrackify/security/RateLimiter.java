package com.mytrackify.security;

import com.mytrackify.exception.TooManyRequestsException;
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
    /** Per-minute limits; actions ending in _IP are keyed by client address, the rest by account. */
    private static final Map<String, Integer> LIMITS = Map.of(
            "FLAG", 50,
            "LOGIN", 10,
            "LOGIN_IP", 30,           // password spraying across many emails from one address
            "REGISTER_IP", 10,
            "LOG_EXPERIENCE", 5,
            "PASSWORD_RESET", 3,      // each one sends an email
            "PASSWORD_RESET_IP", 10);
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
        return window.count.get() <= LIMITS.getOrDefault(action, DEFAULT_MAX);
    }

    /** Throws (→ 429) once the subject has used up this action's limit for the current minute. */
    public void check(String subject, String action) {
        if (!allowRequest(subject, action)) {
            throw new TooManyRequestsException("Too many attempts. Try again in a minute.");
        }
    }

    private record Window(long start, AtomicInteger count) {}
}
