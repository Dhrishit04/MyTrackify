package com.mytrackify.notify;

import com.mytrackify.entity.SavedCompany;
import com.mytrackify.entity.Student;
import com.mytrackify.event.DomainEvents;
import com.mytrackify.repository.SavedCompanyRepository;
import com.mytrackify.repository.StudentRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/** Instant email to students who saved a company and opted in, when someone logs an experience there. */
@Component
public class EmailNotifier {

    private final MailService mail;
    private final SavedCompanyRepository savedCompanyRepository;
    private final StudentRepository studentRepository;

    public EmailNotifier(MailService mail, SavedCompanyRepository savedCompanyRepository,
                         StudentRepository studentRepository) {
        this.mail = mail;
        this.savedCompanyRepository = savedCompanyRepository;
        this.studentRepository = studentRepository;
    }

    /** Before commit, so the outbox rows commit atomically with the experience that triggered them. */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onExperienceLogged(DomainEvents.ExperienceLogged e) {
        if (!mail.isEnabled()) return;
        List<Long> savers = savedCompanyRepository.findByCompanyId(e.companyId()).stream()
                .map(SavedCompany::getStudentId).filter(id -> !id.equals(e.authorId())).toList();
        if (savers.isEmpty()) return;
        for (Student s : studentRepository.findByIdInAndEmailInstantTrue(savers)) {
            mail.send(s.getEmail(), "New interview experience at " + e.companyName(),
                    "Someone just logged an interview experience at " + e.companyName() + ", a company you saved.\n\n"
                            + "Read it: " + mail.url("/companies/" + e.companyId()));
        }
    }
}
