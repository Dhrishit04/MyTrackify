package com.mytrackify.notify;

import com.mytrackify.entity.InterviewExperience;
import com.mytrackify.entity.SavedCompany;
import com.mytrackify.entity.Student;
import com.mytrackify.repository.InterviewExperienceRepository;
import com.mytrackify.repository.SavedCompanyRepository;
import com.mytrackify.repository.StudentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Weekly email: what's new at the companies each opted-in student saved. */
@Service
@Slf4j
public class DigestService {

    private final MailService mail;
    private final StudentRepository studentRepository;
    private final SavedCompanyRepository savedCompanyRepository;
    private final InterviewExperienceRepository experienceRepository;

    public DigestService(MailService mail, StudentRepository studentRepository,
                         SavedCompanyRepository savedCompanyRepository,
                         InterviewExperienceRepository experienceRepository) {
        this.mail = mail;
        this.studentRepository = studentRepository;
        this.savedCompanyRepository = savedCompanyRepository;
        this.experienceRepository = experienceRepository;
    }

    /** One line per company. Package-private so the test can check the wording. */
    record CompanyNews(Long companyId, String company, long experiences, List<String> topTopics) {}

    @Scheduled(cron = "${app.digest.cron}")
    @Transactional // writes the outbox rows
    public int sendWeeklyDigest() {
        if (!mail.isEnabled()) return 0;
        LocalDateTime since = LocalDateTime.now().minusDays(7);
        int sent = 0;
        for (Student s : studentRepository.findByEmailDigestTrue()) {
            List<Long> companyIds = savedCompanyRepository.findByStudentId(s.getId()).stream()
                    .map(SavedCompany::getCompanyId).toList();
            if (companyIds.isEmpty()) continue;
            List<CompanyNews> news = summarise(experienceRepository.findNewForDigest(companyIds, since, s.getId()));
            if (news.isEmpty()) continue; // nothing new: no email
            if (mail.send(s.getEmail(), subject(news), body(news))) sent++;
        }
        log.info("Weekly digest queued for {} students", sent);
        return sent;
    }

    static List<CompanyNews> summarise(List<InterviewExperience> experiences) {
        Map<Long, List<InterviewExperience>> byCompany = experiences.stream().collect(Collectors.groupingBy(
                e -> e.getAttempt().getJourney().getProcess().getCompany().getId(), LinkedHashMap::new, Collectors.toList()));
        return byCompany.values().stream().map(list -> {
            var company = list.get(0).getAttempt().getJourney().getProcess().getCompany();
            List<String> topics = list.stream()
                    .flatMap(e -> e.getTopics() == null ? java.util.stream.Stream.<String>empty()
                            : Arrays.stream(e.getTopics().split(",")).map(String::trim).filter(t -> !t.isEmpty()))
                    .collect(Collectors.groupingBy(t -> t, Collectors.counting()))
                    .entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .limit(3).map(Map.Entry::getKey).toList();
            return new CompanyNews(company.getId(), company.getName(), list.size(), topics);
        }).sorted(Comparator.comparingLong(CompanyNews::experiences).reversed()).toList();
    }

    static String subject(List<CompanyNews> news) {
        long total = news.stream().mapToLong(CompanyNews::experiences).sum();
        return "Your week on MyTrackify: " + total + " new experience" + (total == 1 ? "" : "s")
                + " at " + news.size() + " saved compan" + (news.size() == 1 ? "y" : "ies");
    }

    String body(List<CompanyNews> news) {
        StringBuilder sb = new StringBuilder("New this week at companies you saved:\n\n");
        for (CompanyNews n : news) {
            sb.append("• ").append(n.company()).append(": ").append(n.experiences())
              .append(n.experiences() == 1 ? " experience" : " experiences");
            if (!n.topTopics().isEmpty()) sb.append(" (mostly ").append(String.join(", ", n.topTopics())).append(")");
            sb.append("\n  ").append(mail.url("/companies/" + n.companyId())).append("\n");
        }
        return sb.toString();
    }
}
