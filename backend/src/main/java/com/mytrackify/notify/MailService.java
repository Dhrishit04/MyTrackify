package com.mytrackify.notify;

import com.mytrackify.entity.EmailOutbox;
import com.mytrackify.repository.EmailOutboxRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Plain-text email, rendered here and written to the outbox table in the caller's transaction;
 * OutboxRelay publishes it to RabbitMQ and notification-service delivers it.
 * With app.notifications.enabled off (no broker set up) every send is a logged no-op.
 */
@Service
@Slf4j
public class MailService {

    private final EmailOutboxRepository outbox;
    private final boolean enabled;
    private final String baseUrl;

    public MailService(EmailOutboxRepository outbox,
                       @Value("${app.notifications.enabled}") boolean enabled,
                       @Value("${app.mail.base-url}") String baseUrl) {
        this.outbox = outbox;
        this.enabled = enabled;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Absolute link into the app, e.g. url("/companies/3"). */
    public String url(String path) {
        return baseUrl + path;
    }

    /** True once the email is in the outbox; it commits (or rolls back) with the caller's transaction. */
    public boolean send(String to, String subject, String body) {
        if (!enabled) {
            log.debug("Notifications not enabled; skipped \"{}\"", subject);
            return false;
        }
        outbox.save(EmailOutbox.builder()
                .messageId(UUID.randomUUID().toString())
                .recipient(to)
                .subject(subject.length() > 500 ? subject.substring(0, 500) : subject)
                .body(body + "\n\n--\nChange which emails you get: " + url("/settings") + "\n")
                .build());
        return true;
    }

    /** Drops emails not yet handed to RabbitMQ, e.g. when the recipient deletes their account. */
    public void cancelPending(String to) {
        outbox.deleteByRecipient(to);
    }
}
