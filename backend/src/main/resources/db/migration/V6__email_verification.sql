-- Email confirmation at sign-up. Unconfirmed students can browse but not share experiences.
ALTER TABLE students ADD COLUMN IF NOT EXISTS email_verified_at timestamp(6) without time zone;
ALTER TABLE students ADD COLUMN IF NOT EXISTS email_verify_hash varchar(64) UNIQUE;
-- Accounts from before confirmation existed keep working as they are.
UPDATE students SET email_verified_at = COALESCE(created_at, now()) WHERE email_verified_at IS NULL;
