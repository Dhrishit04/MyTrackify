package com.mytrackify.service;

import com.mytrackify.dto.response.StudentViews.ReadinessView;
import com.mytrackify.dto.response.StudentViews.SkillGap;
import com.mytrackify.entity.ApplicationJourney;
import com.mytrackify.entity.Company;
import com.mytrackify.entity.InterviewExperience;
import com.mytrackify.entity.InterviewProcess;
import com.mytrackify.entity.RoundAttempt;
import com.mytrackify.entity.Student;
import com.mytrackify.repository.ApplicationJourneyRepository;
import com.mytrackify.repository.CompanyRepository;
import com.mytrackify.repository.InterviewExperienceRepository;
import com.mytrackify.repository.StudentRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InsightsServiceTest {

    @Test
    void parsesSkillVectorsAndRejectsMalformedOnes() {
        assertEquals(List.of(0.1, 0.2, 0.3, 0.4, 0.5), InsightsService.parseSkills("0.1,0.2,0.3,0.4,0.5"));
        assertEquals(List.of(0.1, 0.2, 0.3, 0.4, 0.5), InsightsService.parseSkills("{0.1,0.2,0.3,0.4,0.5}"));
        assertTrue(InsightsService.parseSkills("0.1,0.2").isEmpty());
        assertTrue(InsightsService.parseSkills("abc").isEmpty());
        assertTrue(InsightsService.parseSkills(null).isEmpty());
    }

    @Test
    void cosineAndRateHandleZeroes() {
        assertEquals(1.0, InsightsService.cosine(new double[]{1, 2}, new double[]{2, 4}), 1e-9);
        assertEquals(0.0, InsightsService.cosine(new double[]{0, 0}, new double[]{1, 1}));
        assertEquals(0.0, InsightsService.rate(3, 0));
        assertEquals(33.3, InsightsService.rate(1, 3));
    }

    @Test
    void readinessComparesAgainstSelectedPeersAndExcludesSelf() {
        StudentRepository students = mock(StudentRepository.class);
        ApplicationJourneyRepository journeys = mock(ApplicationJourneyRepository.class);
        CompanyRepository companies = mock(CompanyRepository.class);
        InsightsService service = service(students, journeys, companies);

        Company google = Company.builder().id(1L).name("Google").build();
        Student me = student(1L, "0.2,0.9,0.5,0.9,0.5");
        Student hired = student(2L, "0.9,0.9,0.5,0.9,0.5");
        Student rejected = student(3L, "0.1,0.1,0.1,0.1,0.1");
        when(students.findById(1L)).thenReturn(Optional.of(me));
        when(companies.findById(1L)).thenReturn(Optional.of(google));
        when(journeys.findByProcess_Company_IdOrderByApplicationDateDesc(1L)).thenReturn(List.of(
                journey(me, google, "Rejected"), journey(hired, google, "Selected"), journey(rejected, google, "Rejected")));

        ReadinessView r = service.getReadiness(1L, 1L);

        assertEquals(2, r.similarStudentsCount(), "own journey must not count as a peer");
        assertEquals(50.0, r.overallSuccessRate());
        assertEquals(1, r.selectedStudentsCount());
        assertTrue(r.profileComplete());
        assertEquals(List.of("DP"), r.focusAreas().stream().map(SkillGap::topic).toList());
        assertEquals(7.0, r.focusAreas().get(0).gap());
        assertEquals(4, r.yourStrengths().size());
    }

    @Test
    void rejectionPatternsNeedTwoFailuresAtARoundAndNameTheSharedTopic() {
        StudentRepository students = mock(StudentRepository.class);
        ApplicationJourneyRepository journeys = mock(ApplicationJourneyRepository.class);
        InsightsService service = service(students, journeys, mock(CompanyRepository.class));
        Student me = student(1L, "0.5,0.2,0.5,0.5,0.5");
        Student peer = student(2L, "0.5,0.3,0.5,0.5,0.5");
        Company a = Company.builder().id(1L).name("A").build();
        Company b = Company.builder().id(2L).name("B").build();
        when(students.findById(1L)).thenReturn(Optional.of(me));
        when(journeys.findAll()).thenReturn(List.of(
                withRounds(journey(me, a, "Rejected"), round(1, "Passed", null), round(2, "Failed", "Graphs,Trees")),
                withRounds(journey(me, b, "Rejected"), round(1, "Passed", null), round(2, "Failed", "Graphs")),
                withRounds(journey(me, b, "Rejected"), round(1, "Failed", "Arrays")), // one failure: no pattern
                withRounds(journey(peer, a, "Selected"), round(1, "Passed", null), round(2, "Passed", "Graphs"))));

        var analysis = service.getRejectionPatterns(1L);

        assertEquals(3, analysis.totalRejections());
        assertEquals(1, analysis.patterns().size());
        var p = analysis.patterns().get(0);
        assertEquals(2, p.roundNumber());
        assertEquals(2, p.rejections());
        assertEquals(2, p.companies());
        assertEquals(66.7, p.campusEliminationRate()); // 2 of 3 decided Round 2 attempts failed
        assertEquals(100.0, p.cohortPassRate());
        assertEquals(1, p.cohortSize());
        assertEquals(0.0, p.yourPassRate());
        assertEquals("Graphs", p.commonTopics().get(0).topic());
        assertEquals(100.0, p.commonTopics().get(0).share());
        assertTrue(p.recommendation().startsWith("Graphs came up in 2 of your 2 Round 2 rejections."), p.recommendation());
        assertTrue(p.recommendation().endsWith("This round is hard for everyone: 66.7% of attempts end here."), p.recommendation());
        assertEquals("100%", InsightsService.pct(100.0));
    }

    @Test
    void compensationIsForContributorsAndNeedsFiveReports() {
        StudentRepository students = mock(StudentRepository.class);
        ApplicationJourneyRepository journeys = mock(ApplicationJourneyRepository.class);
        CompanyRepository companies = mock(CompanyRepository.class);
        InsightsService service = service(students, journeys, companies);
        Company c = Company.builder().id(1L).name("C").build();
        when(companies.existsById(1L)).thenReturn(true);

        // One contribution: locked, no figures
        when(journeys.findByStudentIdOrderByApplicationDateDesc(1L)).thenReturn(List.of(journey(student(1L, null), c, "Rejected")));
        when(journeys.findByProcess_Company_IdOrderByApplicationDateDesc(1L)).thenReturn(offers(c, 12, 14, 16, 18, 22.4));
        var locked = service.getCompensation(1L, 1L);
        assertFalse(locked.unlocked());
        assertNull(locked.median());

        // Two contributions, six reports: middle-50% range, never the raw min/max
        when(journeys.findByStudentIdOrderByApplicationDateDesc(1L)).thenReturn(List.of(
                journey(student(1L, null), c, "Rejected"), journey(student(1L, null), c, "Rejected")));
        when(journeys.findByProcess_Company_IdOrderByApplicationDateDesc(1L)).thenReturn(offers(c, 12, 13, 14, 16, 18, 22.4));
        var open = service.getCompensation(1L, 1L);
        assertTrue(open.unlocked());
        assertEquals(6, open.sampleSize());
        assertEquals(15.0, open.median());
        assertEquals(12.0, open.low());
        assertEquals(18.0, open.high());
        // Buckets with fewer than 3 people (15-20: 2, 20-25: the lone 22.4) are suppressed
        assertEquals(List.of("10-15 LPA"), open.distribution().stream().map(x -> x.name()).toList());
        assertEquals(List.of(3L), open.distribution().stream().map(x -> x.value()).toList());

        // Four reports: k-anonymity hides the figures even for contributors
        when(journeys.findByProcess_Company_IdOrderByApplicationDateDesc(1L)).thenReturn(offers(c, 12, 14, 16, 18));
        assertNull(service.getCompensation(1L, 1L).median());
    }

    @Test
    void honestPlacementCountsOffCampusOffersOncePerStudent() {
        StudentRepository students = mock(StudentRepository.class);
        ApplicationJourneyRepository journeys = mock(ApplicationJourneyRepository.class);
        InsightsService service = service(students, journeys, mock(CompanyRepository.class));
        Company c = Company.builder().id(1L).name("C").build();
        Student me = student(1L, null);
        me.setGraduationYear(2026);
        Student a = student(2L, null), b = student(3L, null);
        when(students.findById(1L)).thenReturn(Optional.of(me));
        when(students.countByGraduationYear(2026)).thenReturn(4L);
        ApplicationJourney off = journey(b, c, "Selected");
        off.setApplicationType("Off-Campus");
        ApplicationJourney offToo = journey(a, c, "Selected");
        offToo.setApplicationType("Off-Campus");
        when(journeys.findByStudent_GraduationYear(2026)).thenReturn(List.of(
                journey(a, c, "Selected"), offToo, off, journey(me, c, "Rejected")));

        var p = service.getPlacement(1L);

        assertEquals(1, p.placedOnCampus());
        assertEquals(1, p.placedOffCampusOnly());
        assertEquals(25.0, p.onCampusRate());
        assertEquals(50.0, p.honestRate());
    }

    @Test
    void dashboardFiltersByApplicationType() {
        ApplicationJourneyRepository journeys = mock(ApplicationJourneyRepository.class);
        InsightsService service = service(mock(StudentRepository.class), journeys, mock(CompanyRepository.class));
        Company c = Company.builder().id(1L).name("C").build();
        ApplicationJourney off = journey(student(1L, null), c, "Selected");
        off.setApplicationType("Off-Campus");
        when(journeys.findByStudentIdOrderByApplicationDateDesc(1L)).thenReturn(List.of(off, journey(student(1L, null), c, "Rejected")));

        assertEquals(2, service.getDashboard(1L, null).totalApplications());
        assertEquals(1, service.getDashboard(1L, "Off-Campus").totalOffers());
        assertEquals(0, service.getDashboard(1L, "On-Campus").totalOffers());
        assertThrows(IllegalArgumentException.class, () -> service.getDashboard(1L, "Remote"));
    }

    private static InsightsService service(StudentRepository s, ApplicationJourneyRepository j, CompanyRepository c) {
        return new InsightsService(s, j, c, mock(InterviewExperienceRepository.class), null, null,
                new StudentSimilarity(null, null, false));
    }

    private static List<ApplicationJourney> offers(Company c, double... lpa) {
        List<ApplicationJourney> out = new java.util.ArrayList<>();
        for (int i = 0; i < lpa.length; i++) {
            ApplicationJourney j = journey(student(100L + i, null), c, "Selected");
            j.setCompensationOffered(java.math.BigDecimal.valueOf(lpa[i]));
            out.add(j);
        }
        return out;
    }

    private static RoundAttempt round(int n, String outcome, String topics) {
        RoundAttempt a = RoundAttempt.builder().roundNumber(n).outcome(outcome).roundType("Technical Interview").build();
        if (topics != null) a.setExperience(InterviewExperience.builder().attempt(a).topics(topics).questionsAsked("q").build());
        return a;
    }

    private static ApplicationJourney withRounds(ApplicationJourney j, RoundAttempt... rounds) {
        for (RoundAttempt r : rounds) {
            r.setJourney(j);
            j.getRoundAttempts().add(r);
        }
        return j;
    }

    private static Student student(Long id, String skills) {
        return Student.builder().id(id).skillVector(skills).leetcodeCount(100).leetcodeMedium(50).build();
    }

    private static ApplicationJourney journey(Student s, Company c, String outcome) {
        return ApplicationJourney.builder().student(s).finalOutcome(outcome).applicationDate(LocalDate.now())
                .process(InterviewProcess.builder().company(c).build()).build();
    }
}
