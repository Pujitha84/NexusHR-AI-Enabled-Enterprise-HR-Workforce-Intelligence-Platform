package com.hr_nexus.notification;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.hr_nexus.auth.MailService;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;

import jakarta.annotation.PreDestroy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Sends a real email for important notifications (approvals, reminders and
 * announcements). Emails go out on a background thread, so a slow mail
 * server never slows down the page.
 *
 * Nothing is sent when no mail account is configured (MAIL_USERNAME), and
 * addresses ending in ".demo" (the sample data) are always skipped.
 */
@Component
public class EmailNotifier {

    private static final Logger log = LoggerFactory.getLogger(EmailNotifier.class);

    private final MailService mailService;
    private final EmployeeRepository employeeRepository;
    private final boolean enabled;
    private final String hrEmail;
    private final List<String> types;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "email-sender");
        thread.setDaemon(true);
        return thread;
    });

    public EmailNotifier(
            MailService mailService,
            EmployeeRepository employeeRepository,
            @Value("${app.notifications.email-enabled:true}") boolean enabled,
            @Value("${app.notifications.email-types:APPROVAL,REMINDER,ANNOUNCEMENT}") String types,
            @Value("${HR_EMAIL:}") String hrEmail) {
        this.mailService = mailService;
        this.employeeRepository = employeeRepository;
        this.enabled = enabled;
        this.hrEmail = hrEmail == null ? "" : hrEmail.trim();
        this.types = Arrays.stream(types.split(","))
                .map(value -> value.trim().toUpperCase(Locale.ROOT))
                .filter(value -> !value.isEmpty())
                .toList();
    }

    /**
     * Queues an email for this notification. Returns true when it was queued,
     * false when email is off or the type is not one that gets emailed.
     */
    public boolean send(long recipientId, String type, String title, String message) {
        if (!enabled || !mailService.isConfigured() || type == null
                || !types.contains(type.toUpperCase(Locale.ROOT))) {
            return false;
        }
        executor.submit(() -> deliver(recipientId, title, message));
        return true;
    }

    private void deliver(long recipientId, String title, String message) {
        try {
            String address;
            String name = null;
            if (recipientId == NotificationPublisher.HR_INBOX) {
                address = hrEmail;
            } else {
                Employee employee = employeeRepository.findById(recipientId).orElse(null);
                address = employee == null ? null : employee.getEmail();
                name = employee == null ? null : employee.getFirstName();
            }

            if (address == null || address.isBlank()
                    || address.toLowerCase(Locale.ROOT).endsWith(".demo")) {
                return;
            }

            String text = "Hello" + (name == null || name.isBlank() ? "" : " " + name) + ",\n\n"
                    + message + "\n\n"
                    + "Sign in to NexusHR to see the details.\n\n"
                    + "NexusHR";
            mailService.send(address, "[NexusHR] " + title, text);
        } catch (RuntimeException ex) {
            // Email problems must never affect the app
            log.warn("Could not send notification email: {}", ex.getMessage());
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}