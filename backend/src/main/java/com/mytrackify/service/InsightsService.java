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
import com.mytrackify.repository.ExperienceVoteRepository;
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
    private static final String PASSED = "Passed";
    private static final String FAILED = "Failed";
    static final List<String> APPLICATION_TYPES = List.of("On-Campus", "Off-Campus");
    static final int MIN_REJECTIONS = 2;
    /** k-anonymity: salary figures appear only once this many students reported one. */
    static final int MIN_SAMPLE = 5;
    /** Salary data is for contributors: students who logged at least this many applications. */
    static final int MIN_CONTRIBUTIONS = 2;
    private static final int BUCKET_LPA = 5;
    private static final int MIN_BUCKET = 3;   // a histogram bar never describes fewer than 3 people
    private static final double RANGE_STEP = 2; // quartiles are rounded outward to 2 LPA

    private static final Map<String, String> TOPIC_ADVICE = Map.ofEntries(
            Map.entry("Dynamic Programming", "Work through classic DP patterns (knapsack, LIS, interval, DP on trees)."),
            Map.entry("Graphs", "Practise BFS/DFS, shortest paths, topological sort and union-find."),
            Map.entry("Trees", "Drill traversals, LCA, BST operations and tree DP."),
            Map.entry("Arrays", "Cover two pointers, sliding window, prefix sums and binary search."),
            Map.entry("Strings", "Practise hashing, KMP/Z-function, tries and palindrome problems."),
            Map.entry("System Design", "Practise designing a few classic systems end to end: storage, caching, scaling."),
            Map.entry("OOP", "Revisit SOLID, inheritance vs composition, and design a few small class models."),
            Map.entry("SQL", "Practise joins, GROUP BY with HAVING, window functions and subqueries."),
            Map.entry("Databases", "Revise indexing, normalisation, transactions and isolation levels."),
            Map.entry("Behavioral", "Prepare 5-6 STAR stories covering conflict, failure, leadership and impact."),
            Map.entry("Aptitude", "Time yourself on quant and logical reasoning sets; speed is usually the gap."),
            Map.entry("Machine Coding", "Build a few small apps in 90 minutes with clean, extensible code."));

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
    private final ExperienceVoteRepository voteRepository;
    private final StudentSimilarity similarity;

    public InsightsService(StudentRepository studentRepository,
                           ApplicationJourneyRepository journeyRepository,
                           CompanyRepository companyRepository,
                           InterviewExperienceRepository experienceRepository,
                           SavedCompanyRepository savedCompanyRepository,
                           ExperienceVoteRepository voteRepository,
                           StudentSimilarity similarity) {
        this.studentRepository = studentRepository;
        this.journeyRepository = journeyRepository;
        this.companyRepository = companyRepository;
        this.experienceRepository = experienceRepository;
        this.savedCompanyRepository = savedCompanyRepository;
        this.voteRepository = voteRepository;
        this.similarity = similarity;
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
        similarity.store(s);
        return getProfile(studentId);
    }

    // ── My applications & dashboard ──

    public List<JourneyView> getMyJourneys(Long studentId) {
        return journeyRepository.findByStudentIdOrderByApplicationDateDesc(studentId).stream()
                .map(InsightsService::toView).toList();
    }

    /** @param type null for everything, or On-Campus / Off-Campus for that channel only */
    public DashboardView getDashboard(Long studentId, String type) {
        if (type != null && !APPLICATION_TYPES.contains(type)) {
            throw new IllegalArgumentException("type must be one of " + APPLICATION_TYPES);
        }
        List<ApplicationJourney> journeys = journeyRepository.findByStudentIdOrderByApplicationDateDesc(studentId)
                .stream().filter(j -> type == null || type.equals(typeOf(j))).toList();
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

    public List<ExperienceView> getCompanyExperiences(Long studentId, Long companyId) {
        if (!companyRepository.existsById(companyId)) {
            throw new ResourceNotFoundException("Company not found with id: " + companyId);
        }
        return toViews(studentId, experienceRepository.findVisibleByCompanyId(companyId, PageRequest.of(0, 50)));
    }

    /** Views in the given order, with the student's own votes marked. */
    public List<ExperienceView> toViews(Long studentId, List<InterviewExperience> experiences) {
        if (experiences.isEmpty()) return List.of();
        Set<Long> voted = new HashSet<>(voteRepository.findVotedIds(studentId,
                experiences.stream().map(InterviewExperience::getId).toList()));
        return experiences.stream().map(e -> toView(e, voted.contains(e.getId()))).toList();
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

        Map<Long, ApplicationJourney> peerByStudent = peers.stream()
                .collect(Collectors.toMap(j -> j.getStudent().getId(), j -> j));
        List<ApplicationJourney> nearest = similarity.nearest(me, peers.stream().map(ApplicationJourney::getStudent).toList(), K_NEAREST)
                .stream().map(st -> peerByStudent.get(st.getId())).toList();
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

    // ── Rejection patterns (spec Feature 6) ──

    /**
     * Rounds where the student was rejected at least {@value #MIN_REJECTIONS} times, each compared with the
     * whole campus at that round and with the students most like them, plus the topics their failures share.
     */
    public RejectionAnalysis getRejectionPatterns(Long studentId) {
        Student me = student(studentId);
        List<RoundAttempt> campus = journeyRepository.findAll().stream()
                .flatMap(j -> j.getRoundAttempts().stream()).toList();
        Map<Integer, List<RoundAttempt>> campusByRound = campus.stream()
                .collect(Collectors.groupingBy(RoundAttempt::getRoundNumber));
        List<RoundAttempt> mine = campus.stream()
                .filter(a -> a.getJourney().getStudent().getId().equals(studentId)).toList();
        Map<Integer, List<RoundAttempt>> myFailures = mine.stream().filter(a -> FAILED.equals(a.getOutcome()))
                .collect(Collectors.groupingBy(RoundAttempt::getRoundNumber, TreeMap::new, Collectors.toList()));

        List<RejectionPattern> patterns = new ArrayList<>();
        myFailures.forEach((round, failed) -> {
            if (failed.size() < MIN_REJECTIONS) return;
            List<RoundAttempt> atRound = campusByRound.get(round);

            // The cohort: the K students most like me who also reached this round
            Map<Long, List<RoundAttempt>> othersByStudent = atRound.stream()
                    .filter(a -> !a.getJourney().getStudent().getId().equals(studentId))
                    .collect(Collectors.groupingBy(a -> a.getJourney().getStudent().getId()));
            Map<Long, Student> others = new LinkedHashMap<>();
            othersByStudent.values().forEach(as -> others.put(as.get(0).getJourney().getStudent().getId(),
                    as.get(0).getJourney().getStudent()));
            List<RoundAttempt> cohortAttempts = similarity.nearest(me, others.values(), K_NEAREST).stream()
                    .flatMap(st -> othersByStudent.get(st.getId()).stream()).toList();

            long topicTotal = failed.size();
            List<TopicShare> topics = failed.stream().map(RoundAttempt::getExperience).filter(Objects::nonNull)
                    .flatMap(e -> new LinkedHashSet<>(splitTopics(e.getTopics())).stream())
                    .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                    .entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .limit(3).map(e -> new TopicShare(e.getKey(), e.getValue(), rate(e.getValue(), topicTotal)))
                    .toList();

            double campusElimination = rate(count(atRound, FAILED), decided(atRound));
            Double cohortPass = decided(cohortAttempts) == 0 ? null : rate(count(cohortAttempts, PASSED), decided(cohortAttempts));
            List<RoundAttempt> myAtRound = mine.stream().filter(a -> a.getRoundNumber().equals(round)).toList();
            double yourPass = rate(count(myAtRound, PASSED), decided(myAtRound));
            long companies = failed.stream().map(a -> company(a.getJourney())).filter(Objects::nonNull)
                    .map(Company::getId).distinct().count();

            patterns.add(new RejectionPattern(round, mostCommon(failed), failed.size(), companies, campusElimination,
                    cohortPass, (int) cohortAttempts.stream().map(a -> a.getJourney().getStudent().getId()).distinct().count(),
                    yourPass, topics, recommend(round, failed.size(), topics, campusElimination, cohortPass, yourPass)));
        });
        patterns.sort(Comparator.comparingLong(RejectionPattern::rejections).reversed());
        return new RejectionAnalysis(mine.stream().filter(a -> FAILED.equals(a.getOutcome())).count(),
                MIN_REJECTIONS, patterns);
    }

    static String recommend(int round, long rejections, List<TopicShare> topics,
                            double campusElimination, Double cohortPass, double yourPass) {
        StringBuilder sb = new StringBuilder();
        if (topics.isEmpty()) {
            sb.append("Your Round ").append(round).append(" rejections don't share a topic. ")
              .append("Check each company's most-asked topics for this round.");
        } else {
            TopicShare top = topics.get(0);
            sb.append(top.topic()).append(" came up in ").append(top.count()).append(" of your ")
              .append(rejections).append(" Round ").append(round).append(" rejections. ")
              .append(TOPIC_ADVICE.getOrDefault(top.topic(), "Make it the first thing you revise."));
        }
        if (campusElimination >= 50) {
            sb.append(" This round is hard for everyone: ").append(pct(campusElimination)).append(" of attempts end here.");
        } else if (cohortPass != null && cohortPass > yourPass) {
            sb.append(" Students with a profile like yours pass it ").append(pct(cohortPass))
              .append(" of the time, so targeted practice should pay off.");
        }
        return sb.toString();
    }

    /** 100.0 → "100%", 66.7 → "66.7%". */
    static String pct(double v) {
        return (v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v)) + "%";
    }

    private static long count(List<RoundAttempt> attempts, String outcome) {
        return attempts.stream().filter(a -> outcome.equals(a.getOutcome())).count();
    }

    private static long decided(List<RoundAttempt> attempts) {
        return count(attempts, PASSED) + count(attempts, FAILED);
    }

    // ── Placement rates: campus-only vs honest (spec Week 7) ──

    /** The student's batch: share placed through campus drives, and share placed through any channel. */
    public PlacementView getPlacement(Long studentId) {
        Integer batch = student(studentId).getGraduationYear();
        long batchStudents = studentRepository.countByGraduationYear(batch);
        List<ApplicationJourney> offers = journeyRepository.findByStudent_GraduationYear(batch).stream()
                .filter(j -> SELECTED.equals(j.getFinalOutcome())).toList();
        Set<Long> onCampus = offers.stream().filter(j -> "On-Campus".equals(typeOf(j)))
                .map(j -> j.getStudent().getId()).collect(Collectors.toSet());
        Set<Long> anyChannel = offers.stream().map(j -> j.getStudent().getId()).collect(Collectors.toSet());
        return new PlacementView(batch, batchStudents, onCampus.size(), anyChannel.size() - (long) onCampus.size(),
                rate(onCampus.size(), batchStudents), rate(anyChannel.size(), batchStudents));
    }

    // ── Compensation (spec Feature 5: k-anonymous, contributors only) ──

    public CompensationView getCompensation(Long studentId, Long companyId) {
        if (!companyRepository.existsById(companyId)) {
            throw new ResourceNotFoundException("Company not found with id: " + companyId);
        }
        int contributions = journeyRepository.findByStudentIdOrderByApplicationDateDesc(studentId).size();
        boolean unlocked = contributions >= MIN_CONTRIBUTIONS;

        // One figure per student (their latest offer), so nobody is counted twice
        Map<Long, Double> perStudent = new LinkedHashMap<>();
        for (ApplicationJourney j : journeyRepository.findByProcess_Company_IdOrderByApplicationDateDesc(companyId)) {
            if (SELECTED.equals(j.getFinalOutcome()) && j.getCompensationOffered() != null
                    && j.getCompensationOffered().signum() > 0) {
                perStudent.putIfAbsent(j.getStudent().getId(), j.getCompensationOffered().doubleValue());
            }
        }
        int n = perStudent.size();
        if (!unlocked || n < MIN_SAMPLE) {
            return new CompensationView(unlocked, contributions, MIN_CONTRIBUTIONS, n, MIN_SAMPLE, null, null, null, List.of());
        }
        List<Double> sorted = perStudent.values().stream().sorted().toList();
        double median = n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2;
        Map<Integer, Long> buckets = sorted.stream().collect(Collectors.groupingBy(
                v -> (int) (Math.floor(v / BUCKET_LPA) * BUCKET_LPA), TreeMap::new, Collectors.counting()));
        List<ChartPoint> distribution = buckets.entrySet().stream()
                .filter(e -> e.getValue() >= MIN_BUCKET)
                .map(e -> new ChartPoint(e.getKey() + "-" + (e.getKey() + BUCKET_LPA) + " LPA", e.getValue())).toList();
        // No raw extremes (min/max is one person's offer): show the middle 50%, rounded outward.
        // ponytail: still open to differencing as single reports arrive; add noise or scheduled snapshots if that matters
        double p25 = sorted.get((int) Math.ceil(0.25 * n) - 1);
        double p75 = sorted.get((int) Math.ceil(0.75 * n) - 1);
        return new CompensationView(true, contributions, MIN_CONTRIBUTIONS, n, MIN_SAMPLE,
                (double) Math.round(median),
                Math.floor(p25 / RANGE_STEP) * RANGE_STEP, Math.ceil(p75 / RANGE_STEP) * RANGE_STEP, distribution);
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

    static ExperienceView toView(InterviewExperience e, boolean votedByMe) {
        RoundAttempt a = e.getAttempt();
        Company c = company(a.getJourney());
        return new ExperienceView(e.getId(), e.getQuestionsAsked(), splitTopics(e.getTopics()), e.getPreparationTips(),
                e.getDifficultyRating(), e.getHelpfulCount(), e.getVerified(), e.getCreatedAt(),
                a.getJourney().getStudent().getAnonymizedId(), a.getRoundNumber(), a.getRoundType(), a.getOutcome(),
                c == null ? null : c.getId(), companyName(a.getJourney()), votedByMe);
    }

    static String typeOf(ApplicationJourney j) {
        return "Off-Campus".equals(j.getApplicationType()) ? "Off-Campus" : "On-Campus";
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
