package com.mytrackify.service;

import com.mytrackify.dto.response.StudentViews.NotificationFeed;
import com.mytrackify.entity.Company;
import com.mytrackify.entity.Notification;
import com.mytrackify.entity.SavedCompany;
import com.mytrackify.entity.Student;
import com.mytrackify.repository.NotificationRepository;
import com.mytrackify.repository.SavedCompanyRepository;
import com.mytrackify.repository.StudentRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NotificationServiceTest {

    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final SavedCompanyRepository saved = mock(SavedCompanyRepository.class);
    private final StudentRepository students = mock(StudentRepository.class);
    private final NotificationService service = new NotificationService(notifications, saved, students,
            mock(org.springframework.context.ApplicationEventPublisher.class));

    @Test
    void broadcastAcceptsOnlyKnownGroups() {
        when(notifications.save(any())).thenAnswer(i -> i.getArgument(0));
        assertEquals("BATCH_2026", service.broadcast(" batch_2026 ", "Hi").getRecipientGroup());
        assertThrows(IllegalArgumentException.class, () -> service.broadcast("EVERYONE", "Hi"));
        assertThrows(IllegalArgumentException.class, () -> service.broadcast(null, "Hi"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void notifySaversSkipsTheAuthor() {
        when(saved.findByCompanyId(5L)).thenReturn(List.of(
                SavedCompany.builder().studentId(1L).companyId(5L).build(),
                SavedCompany.builder().studentId(2L).companyId(5L).build()));

        service.notifySavers(Company.builder().id(5L).name("Uber").build(), 1L);

        ArgumentCaptor<List<Notification>> sent = ArgumentCaptor.forClass(List.class);
        verify(notifications).saveAll(sent.capture());
        assertEquals(1, sent.getValue().size());
        assertEquals(2L, sent.getValue().get(0).getRecipientStudentId());
        assertEquals("/companies/5", sent.getValue().get(0).getLink());
    }

    @Test
    void feedCountsOnlyNotificationsAfterLastSeen() {
        LocalDateTime seen = LocalDateTime.now().minusHours(1);
        when(students.findById(1L)).thenReturn(Optional.of(
                Student.builder().id(1L).graduationYear(2026).notificationsSeenAt(seen).build()));
        when(notifications.findForStudent(eq(java.util.Set.of("ALL", "BATCH_2026")), eq(1L), any())).thenReturn(List.of(
                Notification.builder().id(2L).message("new").createdAt(seen.plusMinutes(5)).build(),
                Notification.builder().id(1L).message("old").createdAt(seen.minusMinutes(5)).build()));

        NotificationFeed feed = service.feed(1L);

        assertEquals(1, feed.unreadCount());
        assertTrue(feed.items().get(0).unread());
        assertFalse(feed.items().get(1).unread());
    }
}
