package com.mytrackify.service;

import com.mytrackify.dto.response.StudentViews.NotificationFeed;
import com.mytrackify.dto.response.StudentViews.NotificationView;
import com.mytrackify.entity.Company;
import com.mytrackify.entity.Notification;
import com.mytrackify.entity.Student;
import com.mytrackify.exception.ResourceNotFoundException;
import com.mytrackify.repository.NotificationRepository;
import com.mytrackify.repository.SavedCompanyRepository;
import com.mytrackify.repository.StudentRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/** In-app notifications: admin broadcasts and "new experience at a company you saved". */
@Service
public class NotificationService {

    private static final Pattern GROUP = Pattern.compile("ALL|BATCH_\\d{4}");
    private static final int FEED_SIZE = 30;

    private final NotificationRepository notificationRepository;
    private final SavedCompanyRepository savedCompanyRepository;
    private final StudentRepository studentRepository;

    public NotificationService(NotificationRepository notificationRepository,
                               SavedCompanyRepository savedCompanyRepository,
                               StudentRepository studentRepository) {
        this.notificationRepository = notificationRepository;
        this.savedCompanyRepository = savedCompanyRepository;
        this.studentRepository = studentRepository;
    }

    @Transactional
    public Notification broadcast(String recipientGroup, String message) {
        String group = recipientGroup == null ? "" : recipientGroup.trim().toUpperCase();
        if (!GROUP.matcher(group).matches()) {
            throw new IllegalArgumentException("Recipient group must be ALL or BATCH_<year>");
        }
        return notificationRepository.save(Notification.builder()
                .recipientGroup(group).message(message.trim()).build());
    }

    /** Tell everyone who saved this company (except the author) that a new experience is up. */
    @Transactional
    public void notifySavers(Company company, Long authorId) {
        List<Notification> notes = savedCompanyRepository.findByCompanyId(company.getId()).stream()
                .filter(s -> !s.getStudentId().equals(authorId))
                .map(s -> Notification.builder()
                        .recipientStudentId(s.getStudentId())
                        .message("New interview experience logged for " + company.getName())
                        .link("/companies/" + company.getId())
                        .build())
                .toList();
        notificationRepository.saveAll(notes);
    }

    @Transactional(readOnly = true)
    public NotificationFeed feed(Long studentId) {
        Student s = student(studentId);
        List<String> groups = s.getGraduationYear() == null
                ? List.of("ALL") : List.of("ALL", "BATCH_" + s.getGraduationYear());
        LocalDateTime seen = s.getNotificationsSeenAt();
        List<NotificationView> items = notificationRepository
                .findForStudent(groups, studentId, PageRequest.of(0, FEED_SIZE)).stream()
                .map(n -> new NotificationView(n.getId(), n.getMessage(), n.getLink(), n.getCreatedAt(),
                        seen == null || n.getCreatedAt().isAfter(seen)))
                .toList();
        return new NotificationFeed(items, items.stream().filter(NotificationView::unread).count());
    }

    @Transactional
    public void markAllRead(Long studentId) {
        Student s = student(studentId);
        s.setNotificationsSeenAt(LocalDateTime.now());
        studentRepository.save(s);
    }

    private Student student(Long id) {
        return studentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Student not found"));
    }
}
