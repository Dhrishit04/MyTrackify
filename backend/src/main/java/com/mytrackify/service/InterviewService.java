package com.mytrackify.service;

import com.mytrackify.dto.request.LogExperienceRequest;
import com.mytrackify.entity.*;
import com.mytrackify.event.DomainEvents;
import com.mytrackify.exception.ResourceNotFoundException;
import com.mytrackify.repository.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InterviewService {

    private final ApplicationJourneyRepository journeyRepository;
    private final StudentRepository studentRepository;
    private final CompanyRepository companyRepository;
    private final InterviewExperienceRepository experienceRepository;
    private final InterviewProcessRepository processRepository;
    private final NotificationService notificationService;
    private final CompanyService companyService;
    private final ExperienceVoteRepository voteRepository;
    private final ApplicationEventPublisher events;

    public InterviewService(ApplicationJourneyRepository journeyRepository,
                           StudentRepository studentRepository,
                           CompanyRepository companyRepository,
                           InterviewExperienceRepository experienceRepository,
                           InterviewProcessRepository processRepository,
                           NotificationService notificationService,
                           CompanyService companyService,
                           ExperienceVoteRepository voteRepository,
                           ApplicationEventPublisher events) {
        this.journeyRepository = journeyRepository;
        this.studentRepository = studentRepository;
        this.companyRepository = companyRepository;
        this.experienceRepository = experienceRepository;
        this.processRepository = processRepository;
        this.notificationService = notificationService;
        this.companyService = companyService;
        this.voteRepository = voteRepository;
        this.events = events;
    }

    @Transactional
    public ApplicationJourney logExperience(Long studentId, LogExperienceRequest request) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found"));

        Company company = companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        LocalDate applicationDate = LocalDate.parse(request.getApplicationDate());
        if (applicationDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Application date can't be in the future");
        }
        // Spec: one log per company per placement cycle (30 days) to keep duplicates out
        boolean duplicate = journeyRepository.findByStudentIdOrderByApplicationDateDesc(studentId).stream()
                .anyMatch(j -> j.getProcess() != null && company.getId().equals(j.getProcess().getCompany().getId())
                        && Math.abs(java.time.temporal.ChronoUnit.DAYS.between(j.getApplicationDate(), applicationDate)) < 30);
        if (duplicate) {
            throw new IllegalArgumentException("You already logged " + company.getName() + " within 30 days of this date");
        }

        ApplicationJourney journey = ApplicationJourney.builder()
                .student(student)
                .process(currentProcess(company, applicationDate))
                .applicationType(request.getApplicationType())
                .applicationDate(applicationDate)
                .finalOutcome(request.getFinalOutcome())
                .finalRoundReached(request.getRounds().stream()
                        .mapToInt(LogExperienceRequest.RoundData::getRoundNumber).max().orElse(0))
                .build();
        if ("Selected".equals(request.getFinalOutcome())) {
            journey.setCompensationOffered(request.getCompensationOffered());
            String role = request.getRoleOffered();
            journey.setRoleOffered(role == null || role.isBlank() ? null : role.trim());
        }

        // Create round attempts and experiences
        for (LogExperienceRequest.RoundData roundData : request.getRounds()) {
            RoundAttempt attempt = RoundAttempt.builder()
                    .journey(journey)
                    .roundNumber(roundData.getRoundNumber())
                    .roundType(roundData.getRoundType())
                    .outcome(roundData.getOutcome())
                    .difficultyPerceived(roundData.getDifficulty())
                    .build();

            InterviewExperience experience = InterviewExperience.builder()
                    .attempt(attempt)
                    .questionsAsked(roundData.getQuestionsAsked())
                    .topics(roundData.getTopics() == null ? null : String.join(",", roundData.getTopics()))
                    .preparationTips(roundData.getPreparationTips())
                    .difficultyRating(roundData.getDifficulty())
                    .build();

            attempt.setExperience(experience);
            journey.getRoundAttempts().add(attempt);
        }

        ApplicationJourney saved = journeyRepository.save(journey);

        journeyRepository.flush(); // so the recount below includes this journey
        companyService.refreshStats(company);
        notificationService.notifySavers(company, studentId);
        events.publishEvent(new DomainEvents.ExperienceLogged(company.getId(), company.getName(), studentId));
        events.publishEvent(new DomainEvents.ExperiencesChanged(saved.getRoundAttempts().stream()
                .map(RoundAttempt::getExperience).filter(java.util.Objects::nonNull)
                .map(InterviewExperience::getId).toList()));
        return saved;
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    /** The company's current hiring process, created on first log for that academic year. */
    private InterviewProcess currentProcess(Company company, LocalDate applicationDate) {
        return processRepository.findFirstByCompany_IdAndIsCurrentTrueOrderByCreatedAtDesc(company.getId())
                .orElseGet(() -> {
                    int start = applicationDate.getMonthValue() >= 7 ? applicationDate.getYear() : applicationDate.getYear() - 1;
                    return processRepository.save(InterviewProcess.builder()
                            .company(company)
                            .academicYear(start + "-" + String.format("%02d", (start + 1) % 100))
                            .build());
                });
    }

    /** One vote per student; repeating it is a no-op. Returns the current count. */
    @Transactional
    public int markHelpful(Long studentId, Long experienceId) {
        InterviewExperience experience = experienceRepository.findById(experienceId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience not found: " + experienceId));
        if (!voteRepository.existsByStudentIdAndExperienceId(studentId, experienceId)) {
            voteRepository.save(ExperienceVote.builder().studentId(studentId).experienceId(experienceId).build());
            experience.setHelpfulCount(nz(experience.getHelpfulCount()) + 1);
            experienceRepository.save(experience);
        }
        return nz(experience.getHelpfulCount());
    }

    @Transactional
    public int unmarkHelpful(Long studentId, Long experienceId) {
        InterviewExperience experience = experienceRepository.findById(experienceId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience not found: " + experienceId));
        if (voteRepository.deleteByStudentIdAndExperienceId(studentId, experienceId) > 0) {
            experience.setHelpfulCount(Math.max(0, nz(experience.getHelpfulCount()) - 1));
            experienceRepository.save(experience);
        }
        return nz(experience.getHelpfulCount());
    }

    @Transactional
    public InterviewExperience markAsVerified(Long experienceId) {
        InterviewExperience experience = experienceRepository.findById(experienceId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience not found: " + experienceId));
        experience.setVerified(true);
        return experienceRepository.save(experience);
    }

    @Transactional
    public InterviewExperience flagExperience(Long experienceId, String reason) {
        InterviewExperience experience = experienceRepository.findById(experienceId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience not found: " + experienceId));
        experience.setFlagged(true);
        experience.setFlagReason(reason);
        events.publishEvent(new DomainEvents.ExperiencesChanged(List.of(experienceId)));
        return experienceRepository.save(experience);
    }

    @Transactional
    public InterviewExperience requestRevision(Long experienceId, String note) {
        InterviewExperience experience = experienceRepository.findById(experienceId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience not found: " + experienceId));
        experience.setRevisionRequested(true);
        experience.setRevisionNote(note);
        return experienceRepository.save(experience);
    }

    public Page<InterviewExperience> getFlaggedExperiences(Pageable pageable) {
        return experienceRepository.findByFlaggedTrue(pageable);
    }

    @Transactional
    public InterviewProcess verifyProcess(Long processId) {
        InterviewProcess process = processRepository.findById(processId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview process not found: " + processId));
        process.setLastVerifiedAt(LocalDateTime.now());
        if (process.getVerifiedCount() == null) {
            process.setVerifiedCount(1);
        } else {
            process.setVerifiedCount(process.getVerifiedCount() + 1);
        }
        return processRepository.save(process);
    }

    @Transactional
    public InterviewExperience mergeExperiences(Long primaryId, List<Long> duplicateIds) {
        if (duplicateIds.contains(primaryId)) {
            throw new IllegalArgumentException("An experience cannot be merged into itself");
        }
        InterviewExperience primary = experienceRepository.findById(primaryId)
                .orElseThrow(() -> new ResourceNotFoundException("Primary experience not found: " + primaryId));

        int totalHelpful = primary.getHelpfulCount() != null ? primary.getHelpfulCount() : 0;
        for (Long dupId : duplicateIds) {
            InterviewExperience dup = experienceRepository.findById(dupId)
                    .orElseThrow(() -> new ResourceNotFoundException("Duplicate experience not found: " + dupId));
            totalHelpful += dup.getHelpfulCount() != null ? dup.getHelpfulCount() : 0;
            dup.setMergedIntoId(primaryId);
            dup.setFlagged(true);
            dup.setFlagReason("Merged into experience #" + primaryId);
            experienceRepository.save(dup);
        }
        primary.setHelpfulCount(totalHelpful);
        events.publishEvent(new DomainEvents.ExperiencesChanged(duplicateIds));
        return experienceRepository.save(primary);
    }

    @Transactional
    public InterviewExperience suggestTags(Long experienceId, List<String> tags) {
        InterviewExperience experience = experienceRepository.findById(experienceId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience not found: " + experienceId));
        String existing = experience.getSuggestedTags();
        String newTags = String.join(",", tags);
        experience.setSuggestedTags(existing != null && !existing.isBlank()
                ? existing + "," + newTags : newTags);
        return experienceRepository.save(experience);
    }

    /** Helper: extract company name from an ApplicationJourney via process → company. */
    private String companyName(ApplicationJourney j) {
        if (j.getProcess() != null && j.getProcess().getCompany() != null) {
            return j.getProcess().getCompany().getName();
        }
        return "Unknown";
    }

    /** Aggregate placement report — counts from the journey table. */
    @Transactional(readOnly = true)
    public Map<String, Object> getPlacementReport() {
        List<ApplicationJourney> all = journeyRepository.findAll();
        long totalApplications = all.size();
        long totalOffers = all.stream().filter(j -> "Selected".equals(j.getFinalOutcome())).count();
        double successRate = totalApplications > 0 ? (double) totalOffers / totalApplications * 100 : 0;

        // Per-company breakdown
        Map<String, long[]> byCompany = new LinkedHashMap<>();
        for (ApplicationJourney j : all) {
            String name = companyName(j);
            long[] counts = byCompany.computeIfAbsent(name, k -> new long[2]);
            counts[0]++; // apps
            if ("Selected".equals(j.getFinalOutcome())) counts[1]++; // offers
        }

        List<Map<String, Object>> breakdown = byCompany.entrySet().stream().map(e -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("company", e.getKey());
            row.put("applications", e.getValue()[0]);
            row.put("offers", e.getValue()[1]);
            row.put("successRate", e.getValue()[0] > 0
                    ? Math.round((double) e.getValue()[1] / e.getValue()[0] * 10000) / 100.0 : 0);
            return row;
        }).toList();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("totalApplications", totalApplications);
        report.put("totalOffers", totalOffers);
        report.put("successRate", Math.round(successRate * 100.0) / 100.0);
        report.put("byCompany", breakdown);

        // Campus drives vs every channel (spec "honest placement rate"): distinct students, not offers
        long students = studentRepository.count();
        Set<Long> placedOnCampus = all.stream()
                .filter(j -> "Selected".equals(j.getFinalOutcome()) && !"Off-Campus".equals(j.getApplicationType()))
                .map(j -> j.getStudent().getId()).collect(Collectors.toSet());
        Set<Long> placedAny = all.stream().filter(j -> "Selected".equals(j.getFinalOutcome()))
                .map(j -> j.getStudent().getId()).collect(Collectors.toSet());
        report.put("offCampusApplications", all.stream().filter(j -> "Off-Campus".equals(j.getApplicationType())).count());
        report.put("studentsPlacedOnCampus", placedOnCampus.size());
        report.put("studentsPlacedAnyChannel", placedAny.size());
        report.put("onCampusPlacementRate", students == 0 ? 0 : Math.round(placedOnCampus.size() * 1000.0 / students) / 10.0);
        report.put("honestPlacementRate", students == 0 ? 0 : Math.round(placedAny.size() * 1000.0 / students) / 10.0);
        return report;
    }

    /** Per-company placement progress for the analytics dashboard. */
    @Transactional(readOnly = true)
    public Map<String, Object> getPlacementProgress() {
        List<ApplicationJourney> all = journeyRepository.findAll();
        long placed = all.stream().filter(j -> "Selected".equals(j.getFinalOutcome())).count();
        long totalStudents = studentRepository.count();

        // Group by company
        Map<String, Long> offersByCompany = all.stream()
                .filter(j -> "Selected".equals(j.getFinalOutcome()))
                .collect(Collectors.groupingBy(this::companyName, Collectors.counting()));

        Map<String, Object> progress = new LinkedHashMap<>();
        progress.put("totalStudents", totalStudents);
        progress.put("studentsPlaced", placed);
        progress.put("placementRate", totalStudents > 0
                ? Math.round((double) placed / totalStudents * 10000) / 100.0 : 0);
        progress.put("offersByCompany", offersByCompany);
        progress.put("totalOffers", all.stream().filter(j -> "Selected".equals(j.getFinalOutcome())).count());
        progress.put("totalApplications", (long) all.size());
        return progress;
    }
}
