package com.mytrackify.security;

import com.mytrackify.exception.TooManyRequestsException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
class RateLimiterTest {

    @Autowired private JdbcTemplate jdbc;

    @Test
    void backendCopiesShareOneCountThroughTheDatabase() {
        RateLimiter podA = new RateLimiter(jdbc), podB = new RateLimiter(jdbc);
        for (int i = 0; i < 5; i++) {
            (i % 2 == 0 ? podA : podB).check("shared@test.com", "LOGIN");
        }
        for (int i = 0; i < 5; i++) {
            (i % 2 == 0 ? podB : podA).check("shared@test.com", "LOGIN");
        }
        assertThrows(TooManyRequestsException.class, () -> podA.check("shared@test.com", "LOGIN"));
        assertThrows(TooManyRequestsException.class, () -> podB.check("shared@test.com", "LOGIN"));
        podA.check("other@test.com", "LOGIN"); // other subjects keep their own count
    }

    @Test
    void oldWindowsAreCleanedUp() {
        jdbc.update("INSERT INTO rate_limit_hits (id, window_start, hits) VALUES ('old:LOGIN', 1, 99)");
        new RateLimiter(jdbc).deleteOldWindows();
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM rate_limit_hits WHERE id = 'old:LOGIN'", Integer.class));
    }
}
