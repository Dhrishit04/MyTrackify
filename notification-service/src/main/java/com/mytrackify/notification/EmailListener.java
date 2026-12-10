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

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Delivers one email per message. A failed send is rejected (→ retry queue, back in 10 s);
 * once it has already been retried max-attempts times, the message is parked in the DLQ as-is
 * (headers included) so it can be inspected and shovelled back from the RabbitMQ UI.
 * An address that can't be parsed is parked straight away: retrying can't fix it.
 * The same message id is sent at most once while this process is up (the backend re-publishes when
 * a broker confirm is lost). A crash between SMTP accepting and the ack can still send it twice.
 */
@Component
public class EmailListener {

    private static final Logger log = LoggerFactory.getLogger(EmailListener.class);
    /** Set when parking: the x-death count so far, so a message replayed from the DLQ gets a fresh set of retries. */
    static final String RETRY_BASE_HEADER = "x-mytrackify-retry-base";
    private static final int REMEMBERED_IDS = 10_000;

    private final JavaMailSender mail;
    private final RabbitTemplate rabbit;
    private final ObjectMapper json;
    private final String from;
    private final int maxAttempts;
    private final Counter sent, retried, parked, duplicate;
    // ponytail: in-memory, per process. Survives neither a restart nor a second replica; move to a
    // shared store (Redis SET NX with a TTL) if duplicates across those ever matter.
    private final Set<String> sentIds = Collections.synchronizedSet(Collections.newSetFromMap(
            new LinkedHashMap<>() {
                @Override protected boolean removeEldestEntry(Map.Entry<String, Boolean> e) {
                    return size() > REMEMBERED_IDS;
                }
            }));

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
        this.duplicate = meters.counter("mytrackify.emails", "outcome", "duplicate");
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
        try {
            new InternetAddress(email.to(), true).validate();
        } catch (AddressException e) {
            log.warn("Message {} has an invalid recipient ({}); parking it in the DLQ", id, e.getMessage());
            park(message);
            return;
        }
        if (id != null && sentIds.contains(id)) {
            log.info("Message {} was already sent; skipping the duplicate", id);
            duplicate.increment();
            return;
        }

        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(from);
        msg.setTo(email.to());
        msg.setSubject(email.subject());
        msg.setText(email.body());
        try {
            mail.send(msg);
            if (id != null) sentIds.add(id);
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
        message.getMessageProperties().setHeader(RETRY_BASE_HEADER, deaths(message));
        rabbit.send(RabbitTopology.DLX, "", message);
        parked.increment();
    }

    /** Retries since the message was last (re)published: x-death keeps counting across a DLQ replay. */
    private static long retries(Message message) {
        return deaths(message) - (message.getMessageProperties().getHeaders().get(RETRY_BASE_HEADER) instanceof Number n
                ? n.longValue() : 0);
    }

    /** How many times the broker has dead-lettered this message out of the main queue, ever. */
    private static long deaths(Message message) {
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
