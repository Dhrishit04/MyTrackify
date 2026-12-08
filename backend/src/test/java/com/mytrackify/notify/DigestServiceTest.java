package com.mytrackify.notify;

import com.mytrackify.entity.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DigestServiceTest {

    @Test
    void groupsByCompanyBusiestFirstWithTopTopics() {
        Company google = Company.builder().id(1L).name("Google").build();
        Company uber = Company.builder().id(2L).name("Uber").build();
        List<InterviewExperience> news = List.of(
                exp(uber, "Graphs"), exp(google, "Graphs,DP"), exp(google, "DP"), exp(google, null));

        List<DigestService.CompanyNews> summary = DigestService.summarise(news);

        assertEquals(List.of("Google", "Uber"), summary.stream().map(DigestService.CompanyNews::company).toList());
        assertEquals(3, summary.get(0).experiences());
        assertEquals(List.of("DP", "Graphs"), summary.get(0).topTopics());
        assertEquals("Your week on MyTrackify: 4 new experiences at 2 saved companies", DigestService.subject(summary));
        assertEquals("Your week on MyTrackify: 1 new experience at 1 saved company",
                DigestService.subject(List.of(summary.get(1))));

        MailService mail = mock(MailService.class);
        when(mail.url("/companies/1")).thenReturn("http://x/companies/1");
        String body = new DigestService(mail, null, null, null).body(List.of(summary.get(0)));
        assertTrue(body.contains("• Google: 3 experiences (mostly DP, Graphs)\n  http://x/companies/1"), body);
    }

    private static InterviewExperience exp(Company c, String topics) {
        ApplicationJourney j = ApplicationJourney.builder().process(InterviewProcess.builder().company(c).build()).build();
        RoundAttempt a = RoundAttempt.builder().journey(j).build();
        return InterviewExperience.builder().attempt(a).topics(topics).build();
    }
}
