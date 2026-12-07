package com.mytrackify.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Either a broadcast (recipientGroup: ALL or BATCH_yyyy) or a personal note (recipientStudentId).
 * Read state is one timestamp per student (Student.notificationsSeenAt), not a row per recipient.
 */
@Entity
@Table(name = "notifications", indexes = {
        @Index(name = "idx_notifications_group", columnList = "recipient_group"),
        @Index(name = "idx_notifications_student", columnList = "recipient_student_id")})
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_group", length = 30)
    private String recipientGroup;

    @Column(name = "recipient_student_id")
    private Long recipientStudentId;

    @Column(nullable = false, length = 1000)
    private String message;

    /** In-app path to open, e.g. /companies/3 */
    @Column(length = 200)
    private String link;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
