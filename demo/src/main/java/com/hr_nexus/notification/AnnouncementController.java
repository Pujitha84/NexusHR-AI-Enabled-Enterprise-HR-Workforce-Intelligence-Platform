package com.hr_nexus.notification;

import java.util.Map;

import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// HR sends one announcement to every employee who has not left.
@RestController
@RequestMapping("/api/notifications/announcements")
public class AnnouncementController {

    public record AnnouncementRequest(String title, String message) {
    }

    private final EmployeeRepository employeeRepository;
    private final NotificationPublisher publisher;

    public AnnouncementController(
            EmployeeRepository employeeRepository,
            NotificationPublisher publisher) {
        this.employeeRepository = employeeRepository;
        this.publisher = publisher;
    }

    @PostMapping
    public Map<String, Integer> send(@RequestBody AnnouncementRequest request) {
        String title = request.title() == null ? "" : request.title().trim();
        String message = request.message() == null ? "" : request.message().trim();

        if (title.isEmpty() || message.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Title and message are required");
        }
        if (title.length() > 150 || message.length() > 1000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Title can be 150 characters and the message 1000");
        }

        int sent = 0;
        for (Employee employee : employeeRepository.findAll()) {
            if ("OFFBOARDED".equals(employee.getStatus())) {
                continue;
            }
            publisher.notifyEmployee(
                    employee.getId(), "ANNOUNCEMENT", title, message);
            sent++;
        }

        return Map.of("sent", sent);
    }
}