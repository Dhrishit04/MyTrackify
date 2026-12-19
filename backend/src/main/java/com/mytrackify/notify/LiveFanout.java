package com.mytrackify.notify;

import com.mytrackify.event.DomainEvents.NotificationsCreated;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Passes "new notification" pings to every backend copy through a fanout exchange. Each copy has its
 * own throwaway queue (deleted when it disconnects) and pushes to the browsers connected to it.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
@Slf4j
public class LiveFanout {

    static final String EXCHANGE = "mytrackify.live";

    private final RabbitTemplate rabbit;
    private final NotificationStream stream;

    public LiveFanout(RabbitTemplate rabbit, NotificationStream stream) {
        this.rabbit = rabbit;
        this.stream = stream;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onNotificationsCreated(NotificationsCreated e) {
        try {
            rabbit.convertAndSend(EXCHANGE, "", e);
        } catch (AmqpException ex) {
            log.warn("Couldn't fan out a notification ping ({}); only this copy's browsers get it", ex.getMessage());
            stream.deliver(e);
        }
    }

    @RabbitListener(queues = "#{liveQueue.name}")
    public void onPing(NotificationsCreated e) {
        stream.deliver(e);
    }

    @Configuration
    @ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
    static class Topology {
        /** Not durable: a ping is only useful to browsers connected right now. */
        @Bean FanoutExchange liveExchange() { return new FanoutExchange(EXCHANGE, false, false); }

        @Bean Queue liveQueue() { return new AnonymousQueue(); }

        @Bean Binding liveBinding() { return BindingBuilder.bind(liveQueue()).to(liveExchange()); }
    }
}
