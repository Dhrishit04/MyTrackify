package com.mytrackify.service;

import com.mytrackify.dto.request.UpdateProfileRequest;
import com.mytrackify.dto.response.StudentViews.*;
import com.mytrackify.entity.ApplicationJourney;
import com.mytrackify.entity.Company;
import com.mytrackify.entity.InterviewExperience;
import com.mytrackify.entity.RoundAttempt;
import com.mytrackify.entity.SavedCompany;
import com.mytrackify.entity.Student;
import com.mytrackify.exception.ResourceNotFoundException;
import com.mytrackify.repository.ApplicationJourneyRepository;
import com.mytrackify.repository.CompanyRepository;
import com.mytrackify.repository.InterviewExperienceRepository;
import com.mytrackify.repository.SavedCompanyRepository;
import com.mytrackify.repository.StudentRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.TextStyle;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Student-facing reads: profile, my applications, dashboard, company insights and readiness.
 * ponytail: aggregates are computed in memory per request; fine for one campus, move to SQL
 * aggregates or a nightly materialized view if journeys reach the hundreds of thousands.
 */
@Service
@Transactional(readOnly = true)
public class InsightsService {

    static final List<String> SKILLS = List.of("DP", "Graphs", "Trees", "Arrays", "Strings");
    private static final int K_NEAREST = 10;
    private static final String SELECTED = "Selected";

    private static final Map<String, String> ADVICE = Map.of(
            "DP", "Work through classic DP patterns (knapsack, LIS, interval, DP on trees).",
            "Graphs", "Practise BFS/DFS, shortest paths, topological sort and union-find.",
            "Trees", "Drill traversals, LCA, BST operations and tree DP.",
            "Arrays", "Cover two pointers, sliding window, prefix sums and binary search.",
            "Strings", "Practise hashing, KMP/Z-function, tries and palindrome problems.");

    private final StudentRepository studentRepository;
    private final ApplicationJourneyRepository journeyRepository;
    private final CompanyRepository companyRepository;
    private final InterviewExperienceRepository experienceRepository;
    private final SavedCompanyRepository savedCompanyRepository;

    public InsightsService(StudentRepository studentRepository,
                           ApplicationJourneyRepository journeyRepository,
                           CompanyRepository companyRepository,
                           InterviewExperienceRepository experienceRepository,
                           SavedCompanyRepository savedCompanyRepository) {
        this.studentRepository = studentRepository;
        this.journeyRepository = journeyRepository;
        this.companyRepository = companyRepository;
        this.experienceRepository = experienceRepository;
        this.savedCompanyRepository = savedCompanyRepository;
    }

    // ── Saved companies ──

    public List<Long> getSavedCompanyIds(Long studentId) {
        return savedCompanyRepository.findByStudentId(studentId).stream().map(SavedCompany::getCompanyId).toList();
    }

    @Transactional
    public void saveCompany(Long studentId, Long companyId) {
        if (!companyRepository.existsById(companyId)) {
            throw new ResourceNotFoundException("Company not found with id: " + companyId);
        }
        if (!savedCompanyRepository.existsByStudentIdAndCompanyId(studentId, companyId)) {
            savedCompanyRepository.save(SavedCompany.builder().studentId(studentId).companyId(companyId).build());
        }
    }

    @Transactional
    public void unsaveCompany(Long studentId, Long companyId) {
        savedCompanyRepository.deleteByStudentIdAndCompanyId(studentId, companyId);
    }

    // ── Profile ──

    public ProfileView getProfile(Long studentId) {
        Student s = student(studentId);
        List<ApplicationJourney> journeys = journeyRepository.findByStudentIdOrderByApplicationDateDesc(studentId);
        long offers = journeys.stream().filter(j -> SELECTED.equals(j.getFinalOutcome())).count();
        List<String> sectors = journeys.stream().map(InsightsService::company).filter(Objects::nonNull)
                .map(Company::getSector).filter(Objects::nonNull).distinct().toList();
        return new ProfileView(s.getId(), s.getEmail(), s.getGraduationYear(), s.getBranch(), s.getCgpaRange(),
                s.getAnonymizedId(), s.getLeetcodeCount(), s.getLeetcodeEasy(), s.getLeetcodeMedium(),
                s.getLeetcodeHard(), s.getContestRating(), parseSkills(s.getSkillVector()),
                s.getCreatedAt(), s.getLastLogin(), journeys.size(), offers, rate(offers, journeys.size()),
                sectors, journeys.isEmpty() ? null : journeys.get(0).getApplicationDate());
    }

    @Transactional
    public ProfileView updateProfile(Long studentId, UpdateProfileRequest req) {
        Student s = student(studentId);
        s.setLeetcodeEasy(req.getLeetcodeEasy());
        s.setLeetcodeMedium(req.getLeetcodeMedium());
        s.setLeetcodeHard(req.getLeetcodeHard());
        s.setLeetcodeCount(req.getLeetcodeEasy() + req.getLeetcodeMedium() + req.getLeetcodeHard());
        s.setContestRating(req.getContestRating());
        s.setSkillVector(req.getSkillVector().stream().map(String::valueOf).collect(Collectors.joining(",")));
        studentRepository.save(s);
        return getProfile(studentId);
    }

    // ── My applications & dashboard ──

    public List<JourneyView> getMyJourneys(Long studentId) {
        return journeyRepository.findByStudentIdOrderByApplicationDateDesc(studentId).stream()
                .map(InsightsService::toView).toList();
    }

    public DashboardView getDashboard(Long studentId) {
        List<ApplicationJourney> journeys = journeyRepository.findByStudentIdOrderByApplicationDateDesc(studentId);
        long offers = journeys.stream().filter(j -> SELECTED.equals(j.getFinalOutcome())).count();
        long companies = journeys.stream().map(InsightsService::company).filter(Objects::nonNull)
                .map(Company::getId).distinct().count();
        long experiences = journeys.stream().mapToLong(j -> j.getRoundAttempts().stream()
                .filter(a -> a.getExperience() != null).count()).sum();

        List<ActivityView> activity = journeys.stream().limit(6).map(j -> {
            String name = companyName(j);
            boolean offer = SELECTED.equals(j.getFinalOutcome());
            return new ActivityView(j.getId(), offer ? "offer" : "experience",
                    offer ? "Offer from " + name : "Logged " + name + " interview",
                    j.getRoundAttempts().size() + " round(s) · " + j.getFinalOutcome(), j.getCreatedAt());
        }).toList();

        // Last six months, oldest first, including empty months so the chart has a steady axis
        java.time.YearMonth now = java.time.YearMonth.now();
        Map<java.time.YearMonth, Long> perMonth = journeys.stream().collect(Collectors.groupingBy(
                j -> java.time.YearMonth.from(j.getApplicationDate()), Collectors.counting()));
        List<ChartPoint> byMonth = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            java.time.YearMonth m = now.minusMonths(i);
            byMonth.add(new ChartPoint(m.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                    perMonth.getOrDefault(m, 0L)));
        }

        Map<String, Long> outcomes = journeys.stream().collect(Collectors.groupingBy(
                ApplicationJourney::getFinalOutcome, LinkedHashMap::new, Collectors.counting()));
        List<ChartPoint> distribution = outcomes.entrySet().stream()
                .map(e -> new ChartPoint(e.getKey(), e.getValue())).toList();

        return new DashboardView(journeys.size(), offers, rate(offers, journeys.size()), companies, experiences,
                activity, byMonth, distribution);
    }

    // ── Company insights ──

    public List<ExperienceView> getCompanyExperiences(Long companyId) {
        Company c = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));
        return experienceRepository.findVisibleByCompanyId(companyId, PageRequest.of(0, 50)).stream()
                .map(e -> toView(e, c.getName())).toList();
    }

    public List<RoundStatsView> getRoundStats(Long companyId) {
        Map<Integer, List<RoundAttempt>> byRound = new TreeMap<>(
                journeyRepository.findByProcess_Company_IdOrderByApplicationDateDesc(companyId).stream()
                        .flatMap(j -> j.getRoundAttempts().stream())
                        .collect(Collectors.groupingBy(RoundAttempt::getRoundNumber)));

        return byRound.entrySet().stream().map(e -> {
            List<RoundAttempt> attempts = e.getValue();
            long passed = attempts.stream().filter(a -> "Passed".equals(a.getOutcome())).count();
            long failed = attempts.stream().filter(a -> "Failed".equals(a.getOutcome())).count();
            double difficulty = attempts.stream().map(RoundAttempt::getDifficultyPerceived)
                    .filter(Objects::nonNull).mapToInt(Integer::intValue).average().orElse(0);
            List<String> topTopics = attempts.stream().map(RoundAttempt::getExperience).filter(Objects::nonNull)
                    .flatMap(x -> splitTopics(x.getTopics()).stream())
                    .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                    .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .limit(5).map(Map.Entry::getKey).toList();
            return new RoundStatsView(e.getKey(), mostCommon(attempts), attempts.size(), passed, failed,
                    rate(failed, passed + failed), round1(difficulty), topTopics);
        }).toList();
    }

    // ── Readiness (spec Feature 3: KNN over student profiles) ──

    public ReadinessView getReadiness(Long studentId, Long companyId) {
        Student me = student(studentId);
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));

        // One row per other student: their latest outcome at this company
        Map<Long, ApplicationJourney> latestByStudent = new LinkedHashMap<>();
        for (ApplicationJourney j : journeyRepository.findByProcess_Company_IdOrderByApplicationDateDesc(companyId)) {
            if (!j.getStudent().getId().equals(studentId)) latestByStudent.putIfAbsent(j.getStudent().getId(), j);
        }
        List<ApplicationJourney> peers = new ArrayList<>(latestByStudent.values());
        long peerOffers = peers.stream().filter(j -> SELECTED.equals(j.getFinalOutcome())).count();
        double overall = peers.isEmpty() && company.getAvgSuccessRate() != null
                ? company.getAvgSuccessRate().doubleValue() : rate(peerOffers, peers.size());

        double[] myFeatures = features(me);
        List<ApplicationJourney> nearest = peers.stream()
                .sorted(Comparator.comparingDouble((ApplicationJourney j) -> cosine(myFeatures, features(j.getStudent()))).reversed())
                .limit(K_NEAREST).toList();
        long nearestOffers = nearest.stream().filter(j -> SELECTED.equals(j.getFinalOutcome())).count();

        List<double[]> selectedSkills = peers.stream().filter(j -> SELECTED.equals(j.getFinalOutcome()))
                .map(j -> parseSkills(j.getStudent().getSkillVector())).filter(v -> !v.isEmpty())
                .map(v -> v.stream().mapToDouble(Double::doubleValue).toArray()).toList();

        List<Double> mine = parseSkills(me.getSkillVector());
        List<SkillAssessment> strengths = new ArrayList<>();
        List<SkillGap> gaps = new ArrayList<>();
        if (!mine.isEmpty() && !selectedSkills.isEmpty()) {
            for (int i = 0; i < SKILLS.size(); i++) {
                final int idx = i;
                double target = round1(selectedSkills.stream().mapToDouble(v -> v[idx]).average().orElse(0) * 10);
                double yours = round1(mine.get(i) * 10);
                long strongPeers = selectedSkills.stream().filter(v -> v[idx] >= 0.7).count();
                if (yours >= target - 0.5) {
                    strengths.add(new SkillAssessment(SKILLS.get(i), yours, target, yours >= target ? "STRONG" : "ADEQUATE"));
                } else {
                    gaps.add(new SkillGap(SKILLS.get(i), yours, target, round1(target - yours), ADVICE.get(SKILLS.get(i)),
                            strongPeers + " of " + selectedSkills.size() + " selected students rated themselves 7+"));
                }
            }
            gaps.sort(Comparator.comparingDouble(SkillGap::gap).reversed());
        }

        return new ReadinessView(company.getName(), companyId, nearest.size(), rate(nearestOffers, nearest.size()),
                overall, selectedSkills.size(), !mine.isEmpty(), strengths, gaps);
    }

    // ── helpers ──

    private Student student(Long id) {
        return studentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Student not found"));
    }

    private static Company company(ApplicationJourney j) {
        return j.getProcess() == null ? null : j.getProcess().getCompany();
    }

    private static String companyName(ApplicationJourney j) {
        Company c = company(j);
        return c == null ? "Unknown company" : c.getName();
    }

    static JourneyView toView(ApplicationJourney j) {
        Company c = company(j);
        return new JourneyView(j.getId(), c == null ? null : c.getId(), companyName(j), c == null ? null : c.getSector(),
                j.getApplicationType(), j.getApplicationDate(), j.getFinalOutcome(), j.getFinalRoundReached(),
                j.getCompensationOffered(), j.getRoleOffered(), j.getCreatedAt());
    }

    static ExperienceView toView(InterviewExperience e, String companyName) {
        RoundAttempt a = e.getAttempt();
        return new ExperienceView(e.getId(), e.getQuestionsAsked(), splitTopics(e.getTopics()), e.getPreparationTips(),
                e.getDifficultyRating(), e.getHelpfulCount(), e.getVerified(), e.getCreatedAt(),
                a.getJourney().getStudent().getAnonymizedId(), a.getRoundNumber(), a.getRoundType(), a.getOutcome(),
                companyName);
    }

    private static String mostCommon(List<RoundAttempt> attempts) {
        return attempts.stream().map(RoundAttempt::getRoundType).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("Round");
    }

    static List<String> splitTopics(String topics) {
        if (topics == null || topics.isBlank()) return List.of();
        return Arrays.stream(topics.split(",")).map(String::trim).filter(t -> !t.isEmpty()).toList();
    }

    /** "0.3,0.7,0.4,0.8,0.5" → list of 5, or empty when unset/malformed. */
    static List<Double> parseSkills(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            List<Double> v = Arrays.stream(raw.replaceAll("[{}\\[\\]]", "").split(","))
                    .map(String::trim).map(Double::parseDouble).toList();
            return v.size() == SKILLS.size() ? v : List.of();
        } catch (NumberFormatException e) {
            return List.of();
        }
    }

    /** Skills plus normalised practice volume, medium share and contest rating. */
    static double[] features(Student s) {
        List<Double> skills = parseSkills(s.getSkillVector());
        double[] f = new double[SKILLS.size() + 3];
        for (int i = 0; i < skills.size(); i++) f[i] = skills.get(i);
        int total = s.getLeetcodeCount() == null ? 0 : s.getLeetcodeCount();
        int medium = s.getLeetcodeMedium() == null ? 0 : s.getLeetcodeMedium();
        f[SKILLS.size()] = Math.min(total / 500.0, 1);
        f[SKILLS.size() + 1] = total == 0 ? 0 : (double) medium / total;
        f[SKILLS.size() + 2] = s.getContestRating() == null ? 0 : Math.min(s.getContestRating() / 2500.0, 1);
        return f;
    }

    static double cosine(double[] a, double[] b) {
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        return na == 0 || nb == 0 ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    static double rate(long part, long whole) {
        return whole == 0 ? 0 : Math.round(part * 1000.0 / whole) / 10.0;
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
