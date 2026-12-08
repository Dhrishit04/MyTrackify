package com.mytrackify.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Plain-text email. Spring Boot only creates a JavaMailSender when spring.mail.host is set,
 * so without SMTP configured every send is a logged no-op and the rest of the app is unaffected.
 */
@Service
@Slf4j
public class MailService {

    private final ObjectProvider<JavaMailSender> sender;
    private final String from;
    private final String baseUrl;

    public MailService(ObjectProvider<JavaMailSender> sender,
                       @Value("${app.mail.from}") String from,
                       @Value("${app.mail.base-url}") String baseUrl) {
        this.sender = sender;
        this.from = from;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public boolean isEnabled() {
        return sender.getIfAvailable() != null;
    }

    /** Absolute link into the app, e.g. url("/companies/3"). */
    public String url(String path) {
        return baseUrl + path;
    }

    /** Best effort: a mail outage is logged, never thrown at the caller. */
    public boolean send(String to, String subject, String body) {
        JavaMailSender mail = sender.getIfAvailable();
        if (mail == null) {
            log.debug("Mail not configured; skipped \"{}\"", subject);
            return false;
        }
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(from);
        msg.setTo(to);
        msg.setSubject(subject);
        msg.setText(body + "\n\n--\nChange which emails you get: " + url("/settings") + "\n");
        try {
            mail.send(msg);
            return true;
        } catch (MailException e) {
            log.warn("Couldn't send \"{}\": {}", subject, e.getMessage());
            return false;
        }
    }
}
