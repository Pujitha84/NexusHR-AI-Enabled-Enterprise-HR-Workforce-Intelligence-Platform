package com.hr_nexus.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Creates in-app notifications for employees and for the HR inbox.
 *
 * Approvals, reminders and announcements are also sent as real emails when
 * a mail account is configured (see EmailNotifier). Without one, email is
 * simulated and written to the log. SMS is always simulated, so no paid
 * keys are needed.
 */
@Service
public class NotificationPublisher {

    // Notifications for the HR team are stored with this recipient id
    public static final long HR_INBOX = 0L;

    private static final Logger log =
            LoggerFactory.getLogger(NotificationPublisher.class);

    private final NotificationRepository repository;
    private final NotificationStream stream;
    private final EmailNotifier emailNotifier;

    public NotificationPublisher(
            NotificationRepository repository,
            NotificationStream stream,
            EmailNotifier emailNotifier) {
        this.repository = repository;
        this.stream = stream;
        this.emailNotifier = emailNotifier;
    }

    public void notifyHr(String type, String title, String message) {
        save(HR_INBOX, type, title, message);
    }

    public void notifyEmployee(
            Long employeeId, String type, String title, String message) {
        if (employeeId == null || employeeId <= 0) {
            return;
        }
        save(employeeId, type, title, message);
    }

    private void save(
            long recipientId, String type, String title, String message) {
        try {
            Notification notification = new Notification();
            notification.setEmployeeId(recipientId);
            notification.setType(type);
            notification.setTitle(limit(title, 150));
            notification.setMessage(limit(message, 1000));
            Notification saved = repository.save(notification);

            String target = recipientId == HR_INBOX
                    ? "hr-inbox" : "employee-" + recipientId;
            boolean emailed = emailNotifier.send(
                    recipientId, type, notification.getTitle(), notification.getMessage());
            if (!emailed) {
                log.info("[simulated email] to={} subject=\"{}\"",
                        target, notification.getTitle());
            }
            if ("APPROVAL".equals(type) || "REMINDER".equals(type)) {
                log.info("[simulated sms] to={} text=\"{}\"",
                        target, notification.getTitle());
            }

            // Real-time push to any open browser tab (never blocks saving)
            stream.push(recipientId, NotificationResponse.from(saved));
        } catch (RuntimeException ex) {
            // A failed notification must never break the action that caused it
            log.warn("Could not save notification: {}", ex.getMessage());
        }
    }

    private String limit(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}