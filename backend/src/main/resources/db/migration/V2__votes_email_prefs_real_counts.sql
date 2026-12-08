-- IF NOT EXISTS throughout: databases baselined at V1 may already have some of these from ddl-auto.

CREATE TABLE IF NOT EXISTS experience_votes (
    id            bigserial PRIMARY KEY,
    student_id    bigint NOT NULL,
    experience_id bigint NOT NULL,
    created_at    timestamp(6) without time zone,
    CONSTRAINT uk_experience_votes_student_experience UNIQUE (student_id, experience_id)
);

ALTER TABLE students ADD COLUMN IF NOT EXISTS email_instant boolean NOT NULL DEFAULT false;
ALTER TABLE students ADD COLUMN IF NOT EXISTS email_digest  boolean NOT NULL DEFAULT false;

-- Company counters come from what students actually logged; the seeded figures were placeholders.
UPDATE companies c SET
    total_applications = s.apps,
    total_offers       = s.offers,
    avg_success_rate   = CASE WHEN s.apps = 0 THEN NULL ELSE round(s.offers * 100.0 / s.apps, 2) END
FROM (
    SELECT c2.id,
           count(j.id) AS apps,
           count(j.id) FILTER (WHERE j.final_outcome = 'Selected') AS offers
    FROM companies c2
    LEFT JOIN interview_processes p ON p.company_id = c2.id
    LEFT JOIN application_journeys j ON j.process_id = p.id
    GROUP BY c2.id
) s
WHERE s.id = c.id;
