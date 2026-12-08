package com.mytrackify.notify;

import com.mytrackify.entity.EmailOutbox;
import com.mytrackify.repository.EmailOutboxRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MailServiceTest {

    private final EmailOutboxRepository outbox = mock(EmailOutboxRepository.class);

    @Test
    void sendWritesToTheOutboxInsteadOfPublishing() {
        assertTrue(new MailService(outbox, true, "http://x/").send("a@x", "Hi", "Hello"));

        ArgumentCaptor<EmailOutbox> row = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(outbox).save(row.capture());
        assertEquals("a@x", row.getValue().getRecipient());
        assertEquals("Hi", row.getValue().getSubject());
        assertEquals("Hello\n\n--\nChange which emails you get: http://x/settings\n", row.getValue().getBody());
        assertNotNull(row.getValue().getMessageId());
    }

    @Test
    void sendIsANoOpWhenNotificationsAreOff() {
        assertFalse(new MailService(outbox, false, "http://x").send("a@x", "Hi", "Hello"));
        verify(outbox, never()).save(any());
    }
}
