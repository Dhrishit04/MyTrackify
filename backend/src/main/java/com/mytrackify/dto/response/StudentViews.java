package com.mytrackify.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
            String companyName) {}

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
}
