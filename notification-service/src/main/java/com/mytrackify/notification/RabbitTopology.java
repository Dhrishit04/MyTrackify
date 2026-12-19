package com.mytrackify.notification;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * This service owns its queues, so it declares them (RabbitAdmin does it on connect).
 *
 * backend ──email.send──▶ mytrackify.notifications (topic) ──email.#──▶ notifications.email
 *   send fails ──▶ listener republishes to notifications.email.delay.{10s,1m,10m} (TTL, no consumer)
 *   TTL expires ──▶ dead-lettered straight back into notifications.email (default exchange)
 *   after max attempts the listener publishes to mytrackify.notifications.dlx ──▶ notifications.email.dlq
 *   an exception escaping the listener ──▶ mytrackify.notifications.retry (fanout)
 *     ──▶ notifications.email.retry (TTL 10 s) ──▶ back to mytrackify.notifications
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

    private static final String[] DELAY_QUEUES =
            {"notifications.email.delay.10s", "notifications.email.delay.1m", "notifications.email.delay.10m"};
    private static final int[] DELAYS_MS = {10_000, 60_000, 600_000};

    /** The delay before retry number retries + 1; the last one repeats if max-attempts is raised. */
    static String delayQueue(long retries) {
        return DELAY_QUEUES[(int) Math.min(retries, DELAY_QUEUES.length - 1)];
    }

    @Bean Declarables delayQueues() {
        return new Declarables(java.util.stream.IntStream.range(0, DELAY_QUEUES.length)
                .mapToObj(i -> QueueBuilder.durable(DELAY_QUEUES[i]).ttl(DELAYS_MS[i])
                        .deadLetterExchange("").deadLetterRoutingKey(EMAIL_QUEUE).build())
                .toList());
    }

    @Bean Queue deadLetterQueue() { return QueueBuilder.durable(DLQ).build(); }

    @Bean Binding emailBinding() {
        return BindingBuilder.bind(emailQueue()).to(notificationsExchange()).with("email.#");
    }

    @Bean Binding retryBinding() { return BindingBuilder.bind(retryQueue()).to(retryExchange()); }

    @Bean Binding deadLetterBinding() { return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()); }
}
