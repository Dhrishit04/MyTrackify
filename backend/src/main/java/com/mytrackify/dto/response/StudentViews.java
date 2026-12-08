package com.mytrackify.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Read models for the student-facing app. Field names match frontend/src/types. */
public final class StudentViews {

    private StudentViews() {}

    public record JourneyView(
            Long id, Long companyId, String companyName, String companySector,
            String applicationType, LocalDate applicationDate, String finalOutcome,
            Integer finalRoundReached, BigDecimal compensationOffered, String roleOffered,
            LocalDateTime createdAt) {}

    public record ExperienceView(
            Long id, String questionsAsked, List<String> topics, String preparationTips,
            Integer difficultyRating, Integer helpfulCount, Boolean verified, LocalDateTime createdAt,
            String studentAnonymizedId, Integer roundNumber, String roundType, String outcome,
            Long companyId, String companyName, boolean votedByMe) {}

    public record RoundStatsView(
            int roundNumber, String roundType, long totalAttempts, long passedCount, long failedCount,
            double eliminationRate, double avgDifficulty, List<String> topTopics) {}

    public record ProfileView(
            Long id, String email, Integer graduationYear, String branch, String cgpaRange,
            String anonymizedId, Integer leetcodeCount, Integer leetcodeEasy, Integer leetcodeMedium,
            Integer leetcodeHard, Integer contestRating, List<Double> skillVector,
            LocalDateTime createdAt, LocalDateTime lastLogin,
            long totalApplications, long offersReceived, double successRate,
            List<String> sectorsApplied, LocalDate lastApplicationDate) {}

    public record ChartPoint(String name, long value) {}

    public record ActivityView(Long id, String type, String title, String subtitle, LocalDateTime timestamp) {}

    public record DashboardView(
            long totalApplications, long totalOffers, double successRate,
            long companiesExplored, long experiencesLogged,
            List<ActivityView> recentActivity, List<ChartPoint> applicationsByMonth,
            List<ChartPoint> outcomeDistribution) {}

    public record SkillAssessment(String topic, double yourScore, double targetScore, String status) {}

    public record SkillGap(String topic, double yourScore, double targetScore, double gap,
                           String recommendation, String prevalence) {}

    public record ReadinessView(
            String company, Long companyId, int similarStudentsCount, double similarStudentsSuccessRate,
            double overallSuccessRate, int selectedStudentsCount, boolean profileComplete,
            List<SkillAssessment> yourStrengths, List<SkillGap> focusAreas) {}

    public record NotificationView(Long id, String message, String link, LocalDateTime createdAt, boolean unread) {}

    public record NotificationFeed(List<NotificationView> items, long unreadCount) {}

    // ── Search ──

    public record SearchQuery(String q, List<String> topics, String roundType, Long companyId, String outcome,
                              Integer difficulty, int page, int size) {}

    public record FacetValue(String value, String label, long count) {}

    /** engine is "elasticsearch" or "database", so the UI can say which one answered. */
    public record SearchResult(List<ExperienceView> items, long total, int page, int pageSize,
                               Map<String, List<FacetValue>> facets, String engine) {}

    // ── Rejection patterns (spec Feature 6) ──

    public record TopicShare(String topic, long count, double share) {}

    public record RejectionPattern(
            int roundNumber, String roundType, long rejections, long companies,
            double campusEliminationRate, Double cohortPassRate, int cohortSize, double yourPassRate,
            List<TopicShare> commonTopics, String recommendation) {}

    public record RejectionAnalysis(long totalRejections, int minRejections, List<RejectionPattern> patterns) {}

    // ── Placement rates (on-campus vs honest) ──

    public record PlacementView(
            Integer batch, long batchStudents, long placedOnCampus, long placedOffCampusOnly,
            double onCampusRate, double honestRate) {}

    // ── Compensation (spec Feature 5) ──

    public record CompensationView(
            boolean unlocked, int yourContributions, int contributionsRequired,
            int sampleSize, int minSampleSize, Double median, Double low, Double high,
            List<ChartPoint> distribution) {}

    // ── Settings ──

    public record SettingsView(boolean emailInstant, boolean emailDigest, boolean emailAvailable) {}
}
