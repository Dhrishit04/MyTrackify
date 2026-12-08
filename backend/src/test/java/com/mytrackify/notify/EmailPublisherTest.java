package com.mytrackify.notify;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.mockito.ArgumentCaptor;

import java.net.ConnectException;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EmailPublisherTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final EmailPublisher publisher = new EmailPublisher(rabbit);

    /** Stands in for the broker: decides what happens to the published message's CorrelationData. */
    private void broker(Consumer<CorrelationData> outcome) {
        doAnswer(inv -> {
            outcome.accept(inv.getArgument(4));
            return null;
        }).when(rabbit).convertAndSend(anyString(), anyString(), any(Object.class), any(MessagePostProcessor.class),
                any(CorrelationData.class));
    }

    @Test
    void confirmedAndRoutedIsSuccess() {
        broker(cd -> cd.getFuture().complete(new CorrelationData.Confirm(true, null)));

        assertDoesNotThrow(() -> publisher.publish("id-1", "a@x", "Hi", "Hello"));

        ArgumentCaptor<CorrelationData> cd = ArgumentCaptor.forClass(CorrelationData.class);
        verify(rabbit).setMandatory(true);
        verify(rabbit).convertAndSend(eq("mytrackify.notifications"), eq("email.send"),
                eq(new EmailPublisher.EmailMessage("a@x", "Hi", "Hello")), any(MessagePostProcessor.class), cd.capture());
        assertEquals("id-1", cd.getValue().getId());
    }

    @Test
    void unroutableIsAFailureEvenThoughTheBrokerAcks() {
        // Spring sets getReturned() before it completes the confirm future, so there is no race
        broker(cd -> {
            cd.setReturned(new ReturnedMessage(new Message(new byte[0], new MessageProperties()), 312, "NO_ROUTE",
                    "mytrackify.notifications", "email.send"));
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
        });

        assertThrows(AmqpException.class, () -> publisher.publish("id-1", "a@x", "Hi", "Hello"));
    }

    @Test
    void nackIsAFailure() {
        broker(cd -> cd.getFuture().complete(new CorrelationData.Confirm(false, "internal error")));

        assertThrows(AmqpException.class, () -> publisher.publish("id-1", "a@x", "Hi", "Hello"));
    }

    @Test
    void brokerDownIsAFailure() {
        doThrow(new AmqpConnectException(new ConnectException("refused"))).when(rabbit)
                .convertAndSend(anyString(), anyString(), any(Object.class), any(MessagePostProcessor.class),
                        any(CorrelationData.class));

        assertThrows(AmqpException.class, () -> publisher.publish("id-1", "a@x", "Hi", "Hello"));
    }
}
