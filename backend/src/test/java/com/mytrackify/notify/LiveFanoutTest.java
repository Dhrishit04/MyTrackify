package com.mytrackify.notify;

import com.mytrackify.event.DomainEvents.NotificationsCreated;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Set;

import static org.mockito.Mockito.*;

/** With a broker, a new notification reaches the browsers on every backend copy, not just the one that wrote it. */
@SpringBootTest(properties = "app.notifications.enabled=true")
@ActiveProfiles("dev")
@Testcontainers(disabledWithoutDocker = true)
class LiveFanoutTest {

    @Container
    @ServiceConnection
    static final RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:4-management");

    @Autowired private ApplicationEventPublisher events;
    @MockitoSpyBean private NotificationStream stream;

    @Test
    void notificationPingGoesThroughTheBrokerToThisCopysBrowsers() {
        NotificationsCreated created = new NotificationsCreated(Set.of(7L), Set.of("CSE"));
        events.publishEvent(created);

        // Exactly once: through the broker, not also straight from the event
        verify(stream, timeout(10_000)).deliver(created);
        verify(stream, after(1_000).times(1)).deliver(created);
    }
}
