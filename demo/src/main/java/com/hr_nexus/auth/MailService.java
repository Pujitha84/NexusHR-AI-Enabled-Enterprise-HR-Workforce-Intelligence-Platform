package com.hr_nexus.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Sends plain-text emails through the SMTP account set in MAIL_USERNAME / MAIL_PASSWORD. */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender sender;
    private final String username;
    private final String from;

    public MailService(
            JavaMailSender sender,
            @Value("${spring.mail.username:}") String username,
            @Value("${MAIL_FROM:}") String from) {
        this.sender = sender;
        this.username = username;
        this.from = from == null || from.isBlank() ? username : from;
    }

    public boolean isConfigured() {
        return username != null && !username.isBlank();
    }

    /** Returns true when the email was handed to the mail server. */
    public boolean send(String to, String subject, String text) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            sender.send(message);
            return true;
        } catch (RuntimeException ex) {
            log.warn("Could not send email to {}: {}", to, ex.getMessage());
            return false;
        }
    }
}