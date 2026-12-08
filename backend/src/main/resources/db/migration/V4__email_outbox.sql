-- Transactional outbox: an email is written here in the same transaction as the change that caused it,
-- then OutboxRelay publishes it to RabbitMQ and deletes the row. Only pending emails live here.
CREATE TABLE IF NOT EXISTS email_outbox (
    id          bigserial PRIMARY KEY,
    message_id  varchar(36)  NOT NULL UNIQUE,
    recipient   varchar(320) NOT NULL,
    subject     varchar(500) NOT NULL,
    body        text         NOT NULL,
    attempts    integer      NOT NULL DEFAULT 0,
    last_error  varchar(500),
    created_at  timestamp(6) without time zone NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_email_outbox_recipient ON email_outbox (recipient);
