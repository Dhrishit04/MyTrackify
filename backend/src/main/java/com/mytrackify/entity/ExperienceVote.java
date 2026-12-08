package com.mytrackify.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** One "helpful" vote per student per experience. */
@Entity
@Table(name = "experience_votes",
       uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "experience_id"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ExperienceVote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "experience_id", nullable = false)
    private Long experienceId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
