package com.mytrackify.service;

import com.mytrackify.dto.response.StudentViews.ReadinessView;
import com.mytrackify.dto.response.StudentViews.SkillGap;
import com.mytrackify.entity.ApplicationJourney;
import com.mytrackify.entity.Company;
import com.mytrackify.entity.InterviewProcess;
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
        InsightsService service = new InsightsService(students, journeys, companies, mock(InterviewExperienceRepository.class), null);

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

    private static Student student(Long id, String skills) {
        return Student.builder().id(id).skillVector(skills).leetcodeCount(100).leetcodeMedium(50).build();
    }

    private static ApplicationJourney journey(Student s, Company c, String outcome) {
        return ApplicationJourney.builder().student(s).finalOutcome(outcome).applicationDate(LocalDate.now())
                .process(InterviewProcess.builder().company(c).build()).build();
    }
}
