package com.hr_nexus.notification;

import java.util.List;
import java.util.Locale;

import com.hr_nexus.auth.AppUser;
import com.hr_nexus.auth.AppUserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// Notifications for the logged-in user: the HR inbox for HR, or the
// employee's own notifications for an employee account.
@RestController
@RequestMapping("/api/notifications/me")
public class MyNotificationController {

    private final NotificationRepository repository;
    private final AppUserRepository appUserRepository;

    public MyNotificationController(
            NotificationRepository repository,
            AppUserRepository appUserRepository) {
        this.repository = repository;
        this.appUserRepository = appUserRepository;
    }

    @GetMapping
    public List<NotificationResponse> list(Authentication authentication) {
        return repository
                .findTop50ByEmployeeIdOrderByCreatedAtDesc(
                        recipientId(authentication))
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(
            @PathVariable Long id,
            Authentication authentication) {
        long recipient = recipientId(authentication);

        Notification notification = repository.findById(id)
                .filter(item -> item.getEmployeeId().equals(recipient))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Notification not found"));

        notification.setRead(true);
        return NotificationResponse.from(repository.save(notification));
    }

    @PatchMapping("/read-all")
    @Transactional
    public int markAllRead(Authentication authentication) {
        List<Notification> unread = repository
                .findByEmployeeIdAndReadFalseOrderByCreatedAtDesc(
                        recipientId(authentication));

        for (Notification notification : unread) {
            notification.setRead(true);
        }
        repository.saveAll(unread);
        return unread.size();
    }

    private long recipientId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Login required");
        }

        AppUser user = appUserRepository
                .findByEmail(authentication.getName().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Account not found"));

        if ("HR".equalsIgnoreCase(user.getRole())) {
            return NotificationPublisher.HR_INBOX;
        }

        if (user.getEmployeeId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This account is not linked to an employee");
        }
        return user.getEmployeeId();
    }
}