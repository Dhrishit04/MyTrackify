package com.mytrackify.notify;

import com.mytrackify.entity.EmailOutbox;
import com.mytrackify.repository.EmailOutboxRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves emails from the outbox table to RabbitMQ. A row is deleted only after the broker confirmed it,
 * so a crash or broker outage just means it goes out on a later run (at-least-once; the message id is
 * stable, so the consumer could de-duplicate on it).
 */
@Component
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
@Slf4j
public class OutboxRelay {

    private final EmailOutboxRepository outbox;
    private final EmailPublisher publisher;

    public OutboxRelay(EmailOutboxRepository outbox, EmailPublisher publisher) {
        this.outbox = outbox;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${app.notifications.relay-interval:PT2S}")
    @Transactional
    public void relay() {
        for (EmailOutbox row : outbox.findTop100ByOrderByIdAsc()) {
            try {
                publisher.publish(row.getMessageId(), row.getRecipient(), row.getSubject(), row.getBody());
            } catch (AmqpException e) {
                row.setAttempts(row.getAttempts() + 1);
                String error = String.valueOf(e.getMessage());
                row.setLastError(error.length() > 500 ? error.substring(0, 500) : error);
                if (row.getAttempts() == 1 || row.getAttempts() % 30 == 0) {
                    log.warn("Couldn't publish email {} (attempt {}): {}; will retry", row.getMessageId(), row.getAttempts(), error);
                }
                return; // broker trouble affects the rest of the batch too; keep order and try again next run
            }
            outbox.delete(row);
        }
    }
}
