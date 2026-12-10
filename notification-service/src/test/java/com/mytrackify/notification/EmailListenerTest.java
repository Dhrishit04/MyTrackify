package com.mytrackify.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EmailListenerTest {

    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final EmailListener listener = new EmailListener(mail, rabbit, new ObjectMapper(), meters, "from@x", 3);

    private double count(String outcome) {
        var c = meters.find("mytrackify.emails").tag("outcome", outcome).counter();
        return c == null ? 0 : c.count();
    }

    @Test
    void countsEachOutcome() {
        listener.onMessage(message(JSON, null));
        doThrow(new MailSendException("smtp down")).when(mail).send(any(SimpleMailMessage.class));
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onMessage(message(JSON, 0L)));
        listener.onMessage(message(JSON, 3L));
        listener.onMessage(message("not json", null));

        assertEquals(1, count("sent"));
        assertEquals(1, count("retried"));
        assertEquals(2, count("parked"));
    }

    @Test
    void sameMessageIdIsSentOnlyOnce() {
        Message first = message(JSON, null);
        Message again = message(JSON, null);
        again.getMessageProperties().setMessageId(first.getMessageProperties().getMessageId());

        listener.onMessage(first);
        listener.onMessage(again);

        verify(mail, times(1)).send(any(SimpleMailMessage.class));
        assertEquals(1, count("duplicate"));
    }

    @Test
    void failedSendIsNotRememberedSoItsRetryStillSends() {
        doThrow(new MailSendException("smtp down")).doNothing().when(mail).send(any(SimpleMailMessage.class));
        Message m = message(JSON, 0L);

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onMessage(m));
        listener.onMessage(m);

        verify(mail, times(2)).send(any(SimpleMailMessage.class));
        assertEquals(1, count("sent"));
    }

    @Test
    void invalidRecipientIsParkedWithoutRetrying() {
        Message m = message("{\"to\":\"not an address\",\"subject\":\"s\",\"body\":\"b\"}", null);

        assertDoesNotThrow(() -> listener.onMessage(m));
        verify(rabbit).send(RabbitTopology.DLX, "", m);
        verifyNoInteractions(mail);
    }

    @Test
    void parkingRecordsRetriesSoFar() {
        doThrow(new MailSendException("smtp down")).when(mail).send(any(SimpleMailMessage.class));
        Message m = message(JSON, 3L);

        listener.onMessage(m);
        assertEquals(3L, ((Number) m.getMessageProperties().getHeaders().get(EmailListener.RETRY_BASE_HEADER)).longValue());
    }

    @Test
    void messageReplayedFromDlqGetsFreshRetries() {
        doThrow(new MailSendException("smtp down")).when(mail).send(any(SimpleMailMessage.class));
        Message replayed = message(JSON, 4L); // parked at 3, failed once more since the replay
        replayed.getMessageProperties().setHeader(EmailListener.RETRY_BASE_HEADER, 3L);

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onMessage(replayed));
        verifyNoInteractions(rabbit);

        Message exhausted = message(JSON, 6L);
        exhausted.getMessageProperties().setHeader(EmailListener.RETRY_BASE_HEADER, 3L);
        listener.onMessage(exhausted);
        verify(rabbit).send(RabbitTopology.DLX, "", exhausted);
    }

    private static final String JSON = "{\"to\":\"a@x\",\"subject\":\"Hi\",\"body\":\"Hello\"}";

    @Test
    void sendsMail() {
        listener.onMessage(message(JSON, null));

        SimpleMailMessage sent = new SimpleMailMessage();
        sent.setFrom("from@x");
        sent.setTo("a@x");
        sent.setSubject("Hi");
        sent.setText("Hello");
        verify(mail).send(sent);
        verifyNoInteractions(rabbit);
    }

    @Test
    void failureBeforeLastAttemptIsRejectedForRetry() {
        doThrow(new MailSendException("smtp down")).when(mail).send(any(SimpleMailMessage.class));

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onMessage(message(JSON, 2L)));
        verifyNoInteractions(rabbit);
    }

    @Test
    void failureOnLastAttemptGoesToDlq() {
        doThrow(new MailSendException("smtp down")).when(mail).send(any(SimpleMailMessage.class));
        Message m = message(JSON, 3L);

        assertDoesNotThrow(() -> listener.onMessage(m));
        verify(rabbit).send(RabbitTopology.DLX, "", m);
        assertEquals(MessageDeliveryMode.PERSISTENT, m.getMessageProperties().getDeliveryMode()); // survives a broker restart
    }

    @Test
    void unexpectedErrorIsRetriedThenParkedNotLoopedForever() {
        doThrow(new IllegalStateException("boom")).when(mail).send(any(SimpleMailMessage.class));

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onMessage(message(JSON, 0L)));
        Message last = message(JSON, 3L);
        assertDoesNotThrow(() -> listener.onMessage(last));
        verify(rabbit).send(RabbitTopology.DLX, "", last);
    }

    @Test
    void jsonNullOrMissingRecipientGoesToDlq() {
        for (String body : List.of("null", "{}", "{\"to\":\" \",\"subject\":\"s\",\"body\":\"b\"}")) {
            Message m = message(body, null);
            assertDoesNotThrow(() -> listener.onMessage(m), body);
            verify(rabbit).send(RabbitTopology.DLX, "", m);
        }
        verifyNoInteractions(mail);
    }

    @Test
    void badJsonGoesToDlq() {
        Message m = message("not json", null);

        assertDoesNotThrow(() -> listener.onMessage(m));
        verify(rabbit).send(RabbitTopology.DLX, "", m);
        assertEquals(MessageDeliveryMode.PERSISTENT, m.getMessageProperties().getDeliveryMode());
        verifyNoInteractions(mail);
    }

    /** retries = how many times the broker has dead-lettered it out of the main queue (x-death count). */
    private static Message message(String body, Long retries) {
        MessageProperties props = new MessageProperties();
        props.setMessageId(UUID.randomUUID().toString());
        props.setDeliveryMode(null); // as received: Spring moves it to receivedDeliveryMode
        if (retries != null) {
            props.setHeader("x-death", List.of(Map.of("queue", RabbitTopology.EMAIL_QUEUE, "count", retries)));
        }
        return new Message(body.getBytes(StandardCharsets.UTF_8), props);
    }
}
