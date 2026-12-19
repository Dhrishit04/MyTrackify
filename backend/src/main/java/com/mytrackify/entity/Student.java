package com.mytrackify.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "students")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    @JsonIgnore
    private String passwordHash;

    @Column(name = "college_id", nullable = false, length = 50)
    private String collegeId;

    @Column(name = "graduation_year", nullable = false)
    private Integer graduationYear;

    @Column(nullable = false, length = 100)
    private String branch;

    @Column(name = "cgpa_range", length = 20)
    private String cgpaRange;

    @Column(name = "anonymized_id", unique = true, nullable = false, length = 50)
    private String anonymizedId;

    // --- Skill Profile ---
    @Builder.Default
    @Column(name = "leetcode_count")
    private Integer leetcodeCount = 0;

    @Builder.Default
    @Column(name = "leetcode_easy")
    private Integer leetcodeEasy = 0;

    @Builder.Default
    @Column(name = "leetcode_medium")
    private Integer leetcodeMedium = 0;

    @Builder.Default
    @Column(name = "leetcode_hard")
    private Integer leetcodeHard = 0;

    @Column(name = "contest_rating")
    private Integer contestRating;

    // Comma-separated for H2 compatibility; in Postgres prod this'd be NUMERIC[]
    @Column(name = "skill_vector", length = 500)
    private String skillVector;

    // --- Metadata ---
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "last_login")
    private LocalDateTime lastLogin;

    @Builder.Default
    @Column(name = "is_active")
    private Boolean isActive = true;

    @Builder.Default
    @Column(length = 20)
    private String role = "STUDENT"; // STUDENT, ADMIN, TPO

    /** Notifications created after this are unread. */
    @Column(name = "notifications_seen_at")
    private LocalDateTime notificationsSeenAt;

    /** Opt-in: email me when someone logs an experience at a company I saved. */
    @Builder.Default
    @Column(name = "email_instant", nullable = false)
    private Boolean emailInstant = false;

    /** Opt-in: Monday summary of new experiences at my saved companies. */
    @Builder.Default
    @Column(name = "email_digest", nullable = false)
    private Boolean emailDigest = false;

    /** SHA-256 of the emailed reset token; the token itself is never stored. */
    @JsonIgnore
    @Column(name = "password_reset_hash", length = 64, unique = true)
    private String passwordResetHash;

    @JsonIgnore
    @Column(name = "password_reset_expires_at")
    private LocalDateTime passwordResetExpiresAt;

    /** Tokens issued before this are rejected, so a reset signs out every other session. */
    @JsonIgnore
    @Column(name = "password_changed_at")
    private LocalDateTime passwordChangedAt;

    /** Null until the student opens the link emailed at sign-up. */
    @JsonIgnore
    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    /** SHA-256 of the emailed verification token; replaced when a new link is sent. */
    @JsonIgnore
    @Column(name = "email_verify_hash", length = 64, unique = true)
    private String emailVerifyHash;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.anonymizedId == null) {
            this.anonymizedId = "STUDENT_" + UUID.randomUUID()
                    .toString().substring(0, 8).toUpperCase();
        }
    }
}
