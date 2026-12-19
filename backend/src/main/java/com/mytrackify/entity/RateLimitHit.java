package com.mytrackify.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One rate-limit window: "subject:action" → hits in the window. Only here so the dev schema gets the table; see RateLimiter. */
@Entity
@Table(name = "rate_limit_hits")
@Getter
@NoArgsConstructor
public class RateLimitHit {

    @Id
    @Column(length = 400)
    private String id;

    /** Epoch millis of the window's first hit. */
    @Column(name = "window_start", nullable = false)
    private Long windowStart;

    @Column(nullable = false)
    private Integer hits;
}
