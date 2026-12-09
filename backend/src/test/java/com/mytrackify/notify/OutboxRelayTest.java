package com.mytrackify.notify;

import com.mytrackify.entity.EmailOutbox;
import com.mytrackify.repository.EmailOutboxRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.amqp.AmqpConnectException;

import java.net.ConnectException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class OutboxRelayTest {

    private final EmailOutboxRepository outbox = mock(EmailOutboxRepository.class);
    private final EmailPublisher publisher = mock(EmailPublisher.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final OutboxRelay relay = new OutboxRelay(outbox, publisher, meters);

    @Test
    void reportsHowManyEmailsAreWaitingInTheOutbox() {
        when(outbox.count()).thenReturn(7L);

        assertEquals(7.0, meters.get("mytrackify.outbox.pending").gauge().value());
    }

    @Test
    void publishesPendingInOrderThenDeletesThem() {
        EmailOutbox a = row("id-a"), b = row("id-b");
        when(outbox.findTop100ByOrderByIdAsc()).thenReturn(List.of(a, b));

        relay.relay();

        InOrder order = inOrder(publisher, outbox);
        order.verify(publisher).publish("id-a", "a@x", "S", "B");
        order.verify(outbox).delete(a);
        order.verify(publisher).publish("id-b", "a@x", "S", "B");
        order.verify(outbox).delete(b);
    }

    @Test
    void stopsAtFirstFailureAndKeepsTheRowForNextTime() {
        EmailOutbox a = row("id-a"), b = row("id-b");
        when(outbox.findTop100ByOrderByIdAsc()).thenReturn(List.of(a, b));
        doThrow(new AmqpConnectException(new ConnectException("refused"))).when(publisher).publish("id-a", "a@x", "S", "B");

        relay.relay();

        verify(outbox, never()).delete(any());
        verify(publisher, never()).publish(eq("id-b"), any(), any(), any());
        assertEquals(1, a.getAttempts());
        assertTrue(a.getLastError().contains("refused"), a.getLastError());
    }

    private static EmailOutbox row(String messageId) {
        return EmailOutbox.builder().messageId(messageId).recipient("a@x").subject("S").body("B").attempts(0).build();
    }

    private static <T> T any() { return org.mockito.ArgumentMatchers.any(); }
    private static <T> T eq(T v) { return org.mockito.ArgumentMatchers.eq(v); }
}
