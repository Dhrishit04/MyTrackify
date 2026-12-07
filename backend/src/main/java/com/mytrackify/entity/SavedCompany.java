package com.mytrackify.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A company a student bookmarked; they get notified when new experiences are logged there. */
@Entity
@Table(name = "saved_companies",
       uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "company_id"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class SavedCompany {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
