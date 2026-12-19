# MyTrackify — Campus Placement Intelligence Platform

> A knowledge retention and analytics system that prevents placement preparation intelligence from vanishing when seniors graduate.

Students log each interview round they sat (questions, topics, difficulty, outcome). Everyone else gets the
company's real process, round-by-round elimination rates, searchable experiences, readiness against students
like them, and patterns in their own rejections. A separate admin console handles moderation, roles and broadcasts.

## Quick start (everything in Docker)

```bash
docker compose up --build
```

| What            | Where                    |
|-----------------|--------------------------|
| App             | http://localhost:3000    |
| API             | http://localhost:8080    |
| Mailpit (email) | http://localhost:8025    |
| RabbitMQ UI     | http://localhost:15672 (`mytrackify` / `mytrackify_local`) |
| Grafana         | http://localhost:3001 (MyTrackify dashboard; log in as `admin` / `mytrackify_local` to edit) |
| Prometheus      | http://localhost:9090    |
| Alertmanager    | http://localhost:9093    |

The stack is Postgres (with pgvector), Elasticsearch, RabbitMQ, Mailpit, the Spring Boot API, the notification service and nginx serving the SPA.
Mailpit catches every email the app sends, so nothing leaves your machine.

To get an admin account, set these before the first start (for example in a `.env` file):

```bash
APP_BOOTSTRAP_ADMIN_EMAIL=admin@example.com
APP_BOOTSTRAP_ADMIN_PASSWORD=change-me
```

`docker compose down -v` wipes the database and search index.

## Running pieces locally

```bash
# Backend on H2 in-memory (no Docker needed): http://localhost:8080
cd backend && ./mvnw spring-boot:run

# Frontend dev server with hot reload, proxies /api to :8080: http://localhost:3000
cd frontend && npm install && npm run dev
```

## Tests

```bash
cd backend && ./mvnw test          # JUnit: services, search, digest, security
                                   # with Docker running, also Postgres migrations and RabbitMQ fan-out (Testcontainers; skipped without Docker)
cd notification-service && mvn test   # JUnit: email delivery, retry and DLQ decisions
cd frontend && npm test            # Vitest: components, search, SSE parsing, helpers
cd frontend && npm run lint
```

CI (`.gitlab-ci.yml`) runs the same commands, then builds and pushes the images.

## Features

**Accounts**: sign-up sends a confirmation link; until it's opened a student can browse but not share experiences (accounts from before this was added count as confirmed, and with email off, sign-ups are confirmed straight away). Forgot-password emails a single-use link valid for 30 minutes, and changing the password signs out every other session. Sign-in, sign-up, password reset, confirmation emails and logging experiences are rate-limited per minute (HTTP 429), with counts kept in the database so every backend copy shares them.

**Students**
- **Dashboard**: applications, offers and outcomes, filterable to on-campus or off-campus.
  - **Rejection patterns**: rounds where you were rejected 2+ times, compared with the campus elimination rate and with students like you, plus the topics your failures share.
  - **Batch placement**: placed through campus drives vs placed through any channel (the "honest" rate that counts off-campus offers).
- **Company pages**: the process students actually went through, elimination per round, experiences (with helpful votes, "verified" badges and warnings on data over a year old), and **reported offers** as a median, range and distribution.
- **Search experiences**: full-text search over every logged round, with filters for topic, round, company, difficulty and outcome. The header search jumps here too.
- **Readiness**: compares your self-rated skills with students who were selected at a company.
- **Saved companies and notifications**: the bell updates live (Server-Sent Events) with admin announcements and new experiences at companies you saved.
- **Settings**: opt in to instant emails and a weekly digest, download all your data as JSON, delete your account.

**Admins**: overview and placement report (including the honest placement rate; *Save as PDF* prints every company through the browser's print dialog), moderation (verify, flag, merge, tag), roles, audit log, broadcasts to everyone or a batch.

## Privacy rules built in

- Public views show only anonymised IDs.
- Offer figures need at least 5 reports at a company (k-anonymity), are shown only as ranges, and only to students who logged 2+ applications.
- Students can export or delete their data. Deleting removes their experiences and recalculates company statistics.
- Company statistics are computed from real logs only.

## Architecture notes

| Layer    | Technology |
|----------|------------|
| Frontend | React 19, TypeScript, Vite, Tailwind CSS v4, Recharts; pages are lazy-loaded |
| Backend  | Spring Boot 3.5, Java 25, Spring Data JPA, Spring Security (JWT) |
| Database | PostgreSQL 16 + pgvector; schema owned by Flyway (`backend/src/main/resources/db/migration`). H2 for the dev profile and tests |
| Search   | Elasticsearch 8 (`APP_SEARCH_ENGINE=elasticsearch`); falls back to a database search if it's missing or down |
| Monitoring | Prometheus scrapes the backend and notification service (`/actuator/prometheus`) and RabbitMQ's per-queue metrics; Grafana ships a provisioned dashboard (local compose only) |
| Messaging | RabbitMQ 4. The backend queues emails; `notification-service` (Spring Boot, Spring AMQP) delivers them over SMTP (`SPRING_MAIL_HOST`) |

- **Migrations**: databases created before Flyway was adopted are baselined at V1 automatically. On Postgres, Hibernate only validates the schema.
- **Similarity**: "students like you" uses cosine similarity over skills and practice stats. On Postgres it runs in SQL with pgvector; elsewhere the same calculation runs in memory.
- **Search index**: the database stays the source of truth. The index is rebuilt at startup and every 10 minutes, and individual experiences are re-synced right after they change.
- **Live notifications**: notifications are pushed to the browser over Server-Sent Events. Each backend copy keeps its own connected browsers; with RabbitMQ on, a "something new" ping goes through the `mytrackify.live` fanout exchange to every copy (each has a temporary queue), so browsers hear it whichever copy they're connected to.

### Async notifications (RabbitMQ)

The backend never talks to SMTP. It works out who should get an email, renders it, and writes it to the `email_outbox` table in the same transaction as the change that caused it (a transactional outbox). `OutboxRelay` publishes pending rows every 2 s and deletes a row only once RabbitMQ has confirmed the message and routed it to a queue (publisher confirms + mandatory). `notification-service` owns the queues and delivers.

```
backend ──email.send──▶ mytrackify.notifications (topic) ──email.#──▶ notifications.email ──▶ notification-service ──▶ SMTP
                                                                        │ send fails
                                                                        ▼
                         notifications.email.delay.10s / .1m / .10m (TTL, no consumer; 1st, 2nd, 3rd retry)
                                                                        │ TTL expires: dead-lettered straight back to notifications.email
                                                                        ▼
                                              after 3 retries ──▶ mytrackify.notifications.dlx ──▶ notifications.email.dlq
```

- If the listener itself throws, the message is rejected into the older fixed `notifications.email.retry` queue (10 s) instead.
- An address that can't be parsed is parked at once, and a message replayed from the DLQ starts with a fresh 3 retries.
- notification-service skips a message id it has already sent (kept in memory for the last 10,000, so not across a restart).

- A message that can't be parsed goes straight to the DLQ; retrying can't fix it.
- Delivery is at-least-once: a crash between a step succeeding and it being recorded (the relay after the broker confirms, the service after SMTP accepts) sends that email twice. Every retry carries the same message id, so a consumer could de-duplicate on it.
- If RabbitMQ is down, or `notification-service` has never started so no queue exists yet, emails wait in `email_outbox` and go out once it's back.
- Deleting an account drops that person's emails that are still in the outbox.

**Watch it work.**
1. Turn on instant emails for one student and save a company. As a second student, log an experience there. The email appears in Mailpit.
2. Run `docker compose stop mail` and log another experience. In the RabbitMQ UI the message waits in `notifications.email.delay.10s`, then `.1m`, then `.10m`, and after the third failure lands in `notifications.email.dlq` (about 11 minutes in all).
3. Run `docker compose start mail`. Open `notifications.email.dlq` → *Move messages* to `notifications.email`. The email is delivered.

The Grafana dashboard shows the same story as graphs: emails waiting in the outbox, the depth of each queue (including the DLQ), and emails per minute by outcome (`sent`, `retried`, `parked`), next to API traffic, latency percentiles and JVM heap.

Two Prometheus alerts ([docker/prometheus-alerts.yml](docker/prometheus-alerts.yml)) cover the failure modes: `EmailsInDeadLetterQueue` (anything in the DLQ for 1 minute) and `EmailOutboxNotDraining` (outbox non-empty for 5 minutes, i.e. the backend can't reach RabbitMQ). Alertmanager emails them (and again when they clear) to `ops@mytrackify.local`, which lands in Mailpit locally; to use a real inbox, set the SMTP server and recipient in [docker/alertmanager.yml](docker/alertmanager.yml).

**Deploying.** `docker-compose.prod.yml` and `k8s/` run the full stack, including Elasticsearch, RabbitMQ and the notification service. Set the SMTP details: in compose, `SMTP_HOST`, `SMTP_PORT` (587), `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM`, plus `RABBITMQ_PASSWORD` and `APP_BASE_URL`; in Kubernetes, `SMTP_*`/`MAIL_FROM` in `configmap.yml` and the credentials as two hand-made secrets (`k8s/secrets.yml` shows the keys and the commands; CI checks they exist but never applies that file). STARTTLS and SMTP auth are on by default.

Full product spec: [CAMPUS_PLACEMENT_INTELLIGENCE_PLATFORM.md](CAMPUS_PLACEMENT_INTELLIGENCE_PLATFORM.md) · Admin RBAC: [ADMIN_ROLE_HIERARCHY_AND_RBAC.md](ADMIN_ROLE_HIERARCHY_AND_RBAC.md)

## License

MIT
