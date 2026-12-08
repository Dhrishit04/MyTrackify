package com.mytrackify.notification;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * This service owns its queues, so it declares them (RabbitAdmin does it on connect).
 *
 * backend ──email.send──▶ mytrackify.notifications (topic) ──email.#──▶ notifications.email
 *   reject ──▶ mytrackify.notifications.retry (fanout) ──▶ notifications.email.retry (TTL 10 s, no consumer)
 *   TTL expires ──▶ dead-lettered back to mytrackify.notifications with the original routing key
 *   after max attempts the listener publishes to mytrackify.notifications.dlx ──▶ notifications.email.dlq
 *
 * ponytail: fixed 10 s delay; add more TTL queues (10 s, 1 m, 10 m) for exponential backoff if needed.
 */
@Configuration
public class RabbitTopology {

    public static final String EXCHANGE = "mytrackify.notifications";
    public static final String RETRY_EXCHANGE = "mytrackify.notifications.retry";
    public static final String DLX = "mytrackify.notifications.dlx";
    public static final String EMAIL_QUEUE = "notifications.email";
    public static final String RETRY_QUEUE = "notifications.email.retry";
    public static final String DLQ = "notifications.email.dlq";
    public static final int RETRY_DELAY_MS = 10_000;

    @Bean TopicExchange notificationsExchange() { return new TopicExchange(EXCHANGE); }
    @Bean FanoutExchange retryExchange() { return new FanoutExchange(RETRY_EXCHANGE); }
    @Bean FanoutExchange deadLetterExchange() { return new FanoutExchange(DLX); }

    @Bean Queue emailQueue() {
        return QueueBuilder.durable(EMAIL_QUEUE).deadLetterExchange(RETRY_EXCHANGE).build();
    }

    @Bean Queue retryQueue() {
        // No dead-letter routing key: the message goes back with the one it was published with (email.send).
        return QueueBuilder.durable(RETRY_QUEUE).ttl(RETRY_DELAY_MS).deadLetterExchange(EXCHANGE).build();
    }

    @Bean Queue deadLetterQueue() { return QueueBuilder.durable(DLQ).build(); }

    @Bean Binding emailBinding() {
        return BindingBuilder.bind(emailQueue()).to(notificationsExchange()).with("email.#");
    }

    @Bean Binding retryBinding() { return BindingBuilder.bind(retryQueue()).to(retryExchange()); }

    @Bean Binding deadLetterBinding() { return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()); }
}
