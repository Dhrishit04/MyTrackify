package com.mytrackify.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** An email waiting to be published to RabbitMQ (see OutboxRelay). The row is deleted once the broker confirms it. */
@Entity
@Table(name = "email_outbox")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class EmailOutbox {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Sent as the AMQP message id, so every retry of this email carries the same id. */
    @Column(name = "message_id", nullable = false, unique = true, length = 36)
    private String messageId;

    @Column(nullable = false, length = 320)
    private String recipient;

    @Column(nullable = false, length = 500)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(nullable = false)
    @Builder.Default
    private Integer attempts = 0;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
