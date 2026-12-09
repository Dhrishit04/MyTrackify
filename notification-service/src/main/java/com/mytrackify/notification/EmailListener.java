package com.mytrackify.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Delivers one email per message. A failed send is rejected (→ retry queue, back in 10 s);
 * once it has already been retried max-attempts times, the message is parked in the DLQ as-is
 * (headers included) so it can be inspected and shovelled back from the RabbitMQ UI.
 * Delivery is at-least-once: a crash between SMTP accepting and the ack sends the email twice.
 */
@Component
public class EmailListener {

    private static final Logger log = LoggerFactory.getLogger(EmailListener.class);

    private final JavaMailSender mail;
    private final RabbitTemplate rabbit;
    private final ObjectMapper json;
    private final String from;
    private final int maxAttempts;
    private final Counter sent, retried, parked;

    public EmailListener(JavaMailSender mail, RabbitTemplate rabbit, ObjectMapper json, MeterRegistry meters,
                         @Value("${app.mail.from}") String from,
                         @Value("${app.retry.max-attempts}") int maxAttempts) {
        this.mail = mail;
        this.rabbit = rabbit;
        this.json = json;
        this.from = from;
        this.maxAttempts = maxAttempts;
        this.sent = meters.counter("mytrackify.emails", "outcome", "sent");
        this.retried = meters.counter("mytrackify.emails", "outcome", "retried");
        this.parked = meters.counter("mytrackify.emails", "outcome", "parked");
    }

    @RabbitListener(queues = RabbitTopology.EMAIL_QUEUE)
    public void onMessage(Message message) {
        String id = message.getMessageProperties().getMessageId();
        EmailMessage email;
        try {
            email = json.readValue(message.getBody(), EmailMessage.class);
        } catch (IOException e) {
            log.warn("Message {} isn't a valid email ({}); parking it in the DLQ", id, e.getMessage());
            park(message);
            return; // retrying can't fix a malformed message
        }
        if (email == null || email.to() == null || email.to().isBlank()) { // e.g. JSON `null` or `{}`
            log.warn("Message {} has no recipient; parking it in the DLQ", id);
            park(message);
            return;
        }

        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(from);
        msg.setTo(email.to());
        msg.setSubject(email.subject());
        msg.setText(email.body());
        try {
            mail.send(msg);
            sent.increment();
            log.info("Sent \"{}\" (message {})", email.subject(), id);
        } catch (RuntimeException e) { // any failure, not just MailException, is bounded by the retry count
            long retries = retries(message);
            if (retries >= maxAttempts) {
                log.warn("Giving up on message {} after {} retries ({}); parking it in the DLQ", id, retries, e.getMessage());
                park(message);
                return;
            }
            log.warn("Couldn't send message {} (retry {} of {}): {}", id, retries + 1, maxAttempts, e.getMessage());
            retried.increment();
            throw new AmqpRejectAndDontRequeueException("send failed, retrying later", e);
        }
    }

    /** Headers and body kept as-is for replay. Persistent: received messages come back with no delivery mode. */
    private void park(Message message) {
        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        rabbit.send(RabbitTopology.DLX, "", message);
        parked.increment();
    }

    /** How many times the broker has already dead-lettered this message out of the main queue. */
    private static long retries(Message message) {
        Object header = message.getMessageProperties().getHeaders().get("x-death");
        if (!(header instanceof List<?> deaths)) return 0;
        for (Object d : deaths) {
            if (d instanceof Map<?, ?> death && RabbitTopology.EMAIL_QUEUE.equals(String.valueOf(death.get("queue")))
                    && death.get("count") instanceof Number n) {
                return n.longValue();
            }
        }
        return 0;
    }
}
