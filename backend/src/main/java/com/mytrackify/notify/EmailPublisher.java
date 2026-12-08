package com.mytrackify.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Publishes one email and only returns once RabbitMQ has taken responsibility for it:
 * the broker confirmed it (correlated publisher confirms) and routed it to a queue (mandatory, not returned).
 * Anything else throws, so OutboxRelay keeps the row and tries again.
 */
@Component
@Slf4j
public class EmailPublisher {

    static final String EXCHANGE = "mytrackify.notifications";
    static final String ROUTING_KEY = "email.send";
    private static final long CONFIRM_TIMEOUT_MS = 5_000;

    /** Wire contract with notification-service (its copy: EmailMessage). JSON: {"to","subject","body"}. */
    public record EmailMessage(String to, String subject, String body) {}

    private final RabbitTemplate rabbit;

    public EmailPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
        rabbit.setMandatory(true); // unroutable messages come back on CorrelationData.getReturned()
    }

    public void publish(String messageId, String to, String subject, String body) {
        CorrelationData correlation = new CorrelationData(messageId);
        rabbit.convertAndSend(EXCHANGE, ROUTING_KEY, new EmailMessage(to, subject, body), m -> {
            m.getMessageProperties().setMessageId(messageId);
            m.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            return m;
        }, correlation);

        CorrelationData.Confirm confirm;
        try {
            confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Interrupted waiting for the broker to confirm", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new AmqpException("The broker didn't confirm the message in time", e);
        }
        if (!confirm.isAck()) {
            throw new AmqpException("The broker rejected the message: " + confirm.getReason());
        }
        // Spring sets this before completing the future, so checking it after the confirm is race-free
        if (correlation.getReturned() != null) {
            throw new AmqpException("No queue is bound for " + ROUTING_KEY + "; is notification-service running?");
        }
    }

    @Configuration
    static class Config {
        /** RabbitTemplate picks this up, so messages go out as JSON. */
        @Bean
        MessageConverter jsonMessageConverter() {
            return new Jackson2JsonMessageConverter();
        }

        /** Declared here too (idempotent), so a publish never hits a missing exchange if the backend starts first. */
        @Bean
        TopicExchange notificationsExchange() {
            return new TopicExchange(EXCHANGE);
        }
    }
}
