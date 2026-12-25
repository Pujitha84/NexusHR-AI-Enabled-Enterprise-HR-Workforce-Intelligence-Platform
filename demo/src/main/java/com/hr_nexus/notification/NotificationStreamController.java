package com.hr_nexus.notification;

import com.hr_nexus.auth.AppUser;
import com.hr_nexus.auth.CurrentUserService;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// Live notification stream for the logged-in user (HR inbox for HR).
@RestController
@RequestMapping("/api/notifications/me")
public class NotificationStreamController {

    private final NotificationStream stream;
    private final CurrentUserService currentUser;

    public NotificationStreamController(
            NotificationStream stream, CurrentUserService currentUser) {
        this.stream = stream;
        this.currentUser = currentUser;
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(Authentication authentication) {
        AppUser user = currentUser.require(authentication);
        long recipient;
        if (currentUser.isHr(user)) {
            recipient = NotificationPublisher.HR_INBOX;
        } else if (user.getEmployeeId() != null) {
            recipient = user.getEmployeeId();
        } else {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "This account is not linked to an employee");
        }
        return stream.subscribe(recipient);
    }
}
