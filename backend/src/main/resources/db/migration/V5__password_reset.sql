-- Forgot-password: SHA-256 of the emailed single-use token, its expiry, and when the password last
-- changed (JWTs issued before that are rejected, so a reset signs out every other session).
ALTER TABLE students ADD COLUMN IF NOT EXISTS password_reset_hash varchar(64) UNIQUE;
ALTER TABLE students ADD COLUMN IF NOT EXISTS password_reset_expires_at timestamp(6) without time zone;
ALTER TABLE students ADD COLUMN IF NOT EXISTS password_changed_at timestamp(6) without time zone;
