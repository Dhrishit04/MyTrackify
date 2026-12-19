-- Rate-limit counters shared by every backend copy: one row per subject and action.
CREATE TABLE IF NOT EXISTS rate_limit_hits (
    id           varchar(400) PRIMARY KEY,
    window_start bigint       NOT NULL,
    hits         integer      NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_rate_limit_hits_window ON rate_limit_hits (window_start);
