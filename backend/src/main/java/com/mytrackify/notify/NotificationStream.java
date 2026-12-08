package com.mytrackify.notify;

import com.mytrackify.entity.Student;
import com.mytrackify.event.DomainEvents;
import com.mytrackify.service.NotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Live push for the notification bell (Server-Sent Events). The event carries no payload: it tells the
 * browser "something new", and the browser re-reads its feed through the normal authenticated API.
 * ponytail: subscribers live in this JVM's memory, so with several backend replicas a push only reaches
 * clients connected to the replica that handled the write. Fan out through Postgres LISTEN/NOTIFY or
 * Redis pub/sub when scaling out; the browser also re-reads its feed on every reconnect.
 */
@Component
@Slf4j
public class NotificationStream {

    /** Clients reconnect after this; keeps dead connections from piling up. */
    private static final long TIMEOUT_MS = Duration.ofMinutes(30).toMillis();

    private record Subscriber(Long studentId, Set<String> groups, SseEmitter emitter) {}

    private final Set<Subscriber> subscribers = ConcurrentHashMap.newKeySet();

    public SseEmitter subscribe(Student student) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        Subscriber sub = new Subscriber(student.getId(), NotificationService.groupsOf(student), emitter);
        subscribers.add(sub);
        emitter.onCompletion(() -> subscribers.remove(sub));
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> subscribers.remove(sub));
        send(sub, SseEmitter.event().name("ready").data("ok"));
        return emitter;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onNotificationsCreated(DomainEvents.NotificationsCreated e) {
        for (Subscriber sub : subscribers) {
            if (e.studentIds().contains(sub.studentId()) || !Collections.disjoint(e.groups(), sub.groups())) {
                send(sub, SseEmitter.event().name("notification").data("new"));
            }
        }
    }

    /** Comment line every 25s so proxies (nginx default: 60s) don't close an idle stream. */
    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        subscribers.forEach(sub -> send(sub, SseEmitter.event().comment("ping")));
    }

    int subscriberCount() {
        return subscribers.size();
    }

    private void send(Subscriber sub, SseEmitter.SseEventBuilder event) {
        try {
            sub.emitter().send(event);
        } catch (IOException | IllegalStateException e) {
            // Client went away; drop it. The browser reconnects on its own.
            subscribers.remove(sub);
            log.debug("Dropped notification stream for student {}", sub.studentId());
        }
    }
}
