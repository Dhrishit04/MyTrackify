package com.mytrackify.security;

import com.mytrackify.exception.TooManyRequestsException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Fixed-window rate limiter keyed by "subject:action" (e.g. admin email + FLAG, or login email + LOGIN).
 * A window lasts a minute from its first hit. Counts live in the database, so every backend copy shares them.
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
            "PASSWORD_RESET_IP", 10,
            "VERIFY_EMAIL", 3,        // resend: each one sends an email
            "VERIFY_EMAIL_IP", 20);
    private static final long WINDOW_MS = 60_000;

    private final JdbcTemplate jdbc;

    public RateLimiter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean allowRequest(String subject, String action) {
        long now = System.currentTimeMillis();
        String key = subject + ":" + action;
        if (key.length() > 400) key = key.substring(key.length() - 400); // keep the action
        if (increment(key, now) == 0) {
            try {
                jdbc.update("INSERT INTO rate_limit_hits (id, window_start, hits) VALUES (?, ?, 1)", key, now);
            } catch (DuplicateKeyException e) {
                increment(key, now); // another copy inserted it first
            }
        }
        Integer hits = jdbc.queryForObject("SELECT hits FROM rate_limit_hits WHERE id = ?", Integer.class, key);
        return hits <= LIMITS.getOrDefault(action, DEFAULT_MAX);
    }

    /** One more hit, or a fresh window if the current one is over a minute old. Atomic per row. */
    private int increment(String key, long now) {
        long expired = now - WINDOW_MS;
        return jdbc.update("""
                UPDATE rate_limit_hits
                   SET hits = CASE WHEN window_start < ? THEN 1 ELSE hits + 1 END,
                       window_start = CASE WHEN window_start < ? THEN ? ELSE window_start END
                 WHERE id = ?""", expired, expired, now, key);
    }

    @Scheduled(fixedRate = WINDOW_MS)
    public void deleteOldWindows() {
        jdbc.update("DELETE FROM rate_limit_hits WHERE window_start < ?", System.currentTimeMillis() - WINDOW_MS);
    }

    /** Throws (→ 429) once the subject has used up this action's limit for the current minute. */
    public void check(String subject, String action) {
        if (!allowRequest(subject, action)) {
            throw new TooManyRequestsException("Too many attempts. Try again in a minute.");
        }
    }
}
