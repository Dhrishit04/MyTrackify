package com.mytrackify.service;

import com.mytrackify.dto.response.StudentViews.SettingsView;
import com.mytrackify.entity.*;
import com.mytrackify.event.DomainEvents;
import com.mytrackify.exception.ForbiddenException;
import com.mytrackify.exception.ResourceNotFoundException;
import com.mytrackify.notify.MailService;
import com.mytrackify.repository.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** The student's control over their own data: email preferences, export, and deletion. */
@Service
public class AccountService {

    private final StudentRepository studentRepository;
    private final ApplicationJourneyRepository journeyRepository;
    private final SavedCompanyRepository savedCompanyRepository;
    private final NotificationRepository notificationRepository;
    private final ExperienceVoteRepository voteRepository;
    private final AdminUserRepository adminUserRepository;
    private final InsightsService insightsService;
    private final CompanyService companyService;
    private final MailService mailService;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;

    public AccountService(StudentRepository studentRepository, ApplicationJourneyRepository journeyRepository,
                          SavedCompanyRepository savedCompanyRepository, NotificationRepository notificationRepository,
                          ExperienceVoteRepository voteRepository, AdminUserRepository adminUserRepository,
                          InsightsService insightsService, CompanyService companyService, MailService mailService,
                          PasswordEncoder passwordEncoder, ApplicationEventPublisher events) {
        this.studentRepository = studentRepository;
        this.journeyRepository = journeyRepository;
        this.savedCompanyRepository = savedCompanyRepository;
        this.notificationRepository = notificationRepository;
        this.voteRepository = voteRepository;
        this.adminUserRepository = adminUserRepository;
        this.insightsService = insightsService;
        this.companyService = companyService;
        this.mailService = mailService;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
    }

    // ── Settings ──

    @Transactional(readOnly = true)
    public SettingsView getSettings(Long studentId) {
        Student s = student(studentId);
        return new SettingsView(Boolean.TRUE.equals(s.getEmailInstant()), Boolean.TRUE.equals(s.getEmailDigest()),
                mailService.isEnabled());
    }

    @Transactional
    public SettingsView updateSettings(Long studentId, boolean emailInstant, boolean emailDigest) {
        Student s = student(studentId);
        s.setEmailInstant(emailInstant);
        s.setEmailDigest(emailDigest);
        studentRepository.save(s);
        return getSettings(studentId);
    }

    // ── Export ──

    /** Everything stored about the student, in one JSON document. */
    @Transactional(readOnly = true)
    public Map<String, Object> export(Long studentId) {
        Student s = student(studentId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("exportedAt", LocalDateTime.now());
        out.put("profile", insightsService.getProfile(studentId));
        out.put("account", Map.of("collegeId", s.getCollegeId(), "anonymizedId", s.getAnonymizedId(),
                "emailInstant", Boolean.TRUE.equals(s.getEmailInstant()),
                "emailDigest", Boolean.TRUE.equals(s.getEmailDigest())));
        out.put("applications", journeyRepository.findByStudentIdOrderByApplicationDateDesc(studentId).stream()
                .map(AccountService::exportJourney).toList());
        out.put("savedCompanyIds", insightsService.getSavedCompanyIds(studentId));
        out.put("helpfulVotes", voteRepository.findByStudentId(studentId).stream()
                .map(ExperienceVote::getExperienceId).toList());
        out.put("personalNotifications", notificationRepository.findByRecipientStudentId(studentId).stream()
                .map(n -> Map.of("message", n.getMessage(), "createdAt", n.getCreatedAt())).toList());
        return out;
    }

    private static Map<String, Object> exportJourney(ApplicationJourney j) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("journey", InsightsService.toView(j));
        m.put("rounds", j.getRoundAttempts().stream().map(a -> {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("roundNumber", a.getRoundNumber());
            r.put("roundType", a.getRoundType());
            r.put("outcome", a.getOutcome());
            r.put("difficulty", a.getDifficultyPerceived());
            InterviewExperience e = a.getExperience();
            if (e != null) {
                r.put("questionsAsked", e.getQuestionsAsked());
                r.put("topics", InsightsService.splitTopics(e.getTopics()));
                r.put("preparationTips", e.getPreparationTips());
                r.put("helpfulCount", e.getHelpfulCount());
            }
            return r;
        }).toList());
        return m;
    }

    // ── Deletion ──

    /**
     * Deletes the student and everything tied to them, including their interview experiences.
     * Accounts that hold or held an admin role are kept: the audit log points at them.
     */
    @Transactional
    public void deleteAccount(Long studentId, String password) {
        Student s = student(studentId);
        if (adminUserRepository.findByStudentId(studentId).isPresent()) {
            throw new ForbiddenException("This account has an admin role, so it's kept for the audit trail. "
                    + "Ask a system admin to deactivate it instead.");
        }
        if (password == null || !passwordEncoder.matches(password, s.getPasswordHash())) {
            throw new IllegalArgumentException("That password isn't right");
        }

        List<ApplicationJourney> journeys = journeyRepository.findByStudentIdOrderByApplicationDateDesc(studentId);
        List<Long> experienceIds = journeys.stream().flatMap(j -> j.getRoundAttempts().stream())
                .map(RoundAttempt::getExperience).filter(Objects::nonNull).map(InterviewExperience::getId).toList();
        Set<Company> companies = new HashSet<>();
        journeys.forEach(j -> { if (j.getProcess() != null) companies.add(j.getProcess().getCompany()); });

        if (!experienceIds.isEmpty()) voteRepository.deleteByExperienceIdIn(experienceIds);
        voteRepository.deleteByStudentId(studentId);
        savedCompanyRepository.deleteByStudentId(studentId);
        notificationRepository.deleteByRecipientStudentId(studentId);
        mailService.cancelPending(s.getEmail()); // don't email someone who just left
        journeyRepository.deleteAll(journeys); // cascades to rounds and experiences
        journeyRepository.flush();
        studentRepository.delete(s);
        companies.forEach(companyService::refreshStats);
        events.publishEvent(new DomainEvents.ExperiencesChanged(experienceIds));
    }

    private Student student(Long id) {
        return studentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Student not found"));
    }
}
