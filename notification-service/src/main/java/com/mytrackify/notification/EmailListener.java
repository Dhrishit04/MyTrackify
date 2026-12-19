package com.mytrackify.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.Map;
import java.util.Set;

/**
 * Delivers one email per message. A failed send goes round a delay queue and comes back after
 * 10 s, then 1 m, then 10 m; once it has been retried max-attempts times, the message is parked in
 * the DLQ as-is (headers included) so it can be inspected and shovelled back from the RabbitMQ UI.
 * An address that can't be parsed is parked straight away: retrying can't fix it.
 * The same message id is sent at most once while this process is up (the backend re-publishes when
 * a broker confirm is lost). A crash between SMTP accepting and the ack can still send it twice.
 */
@Component
public class EmailListener {

    private static final Logger log = LoggerFactory.getLogger(EmailListener.class);
    /** Retries so far. Removed when parking, so a message replayed from the DLQ gets a fresh set. */
    static final String RETRIES_HEADER = "x-mytrackify-retries";
    /** Set when parking, for whoever inspects the DLQ: how many retries it had. */
    static final String PARKED_AFTER_HEADER = "x-mytrackify-parked-after-retries";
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
            String delayQueue = RabbitTopology.delayQueue(retries);
            log.warn("Couldn't send message {} (retry {} of {} via {}): {}", id, retries + 1, maxAttempts, delayQueue, e.getMessage());
            // A copy goes round the delay queue and this one is acked. If that publish throws, the
            // exception rejects the message into the old fixed 10 s retry queue instead.
            message.getMessageProperties().setHeader(RETRIES_HEADER, retries + 1);
            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            rabbit.send("", delayQueue, message);
            retried.increment();
        }
    }

    /** Headers and body kept as-is for replay. Persistent: received messages come back with no delivery mode. */
    private void park(Message message) {
        var props = message.getMessageProperties();
        props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        props.setHeader(PARKED_AFTER_HEADER, retries(message));
        props.getHeaders().remove(RETRIES_HEADER);
        rabbit.send(RabbitTopology.DLX, "", message);
        parked.increment();
    }

    private static long retries(Message message) {
        return message.getMessageProperties().getHeaders().get(RETRIES_HEADER) instanceof Number n ? n.longValue() : 0;
    }
}
