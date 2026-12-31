package com.hr_nexus.notification;

import java.time.LocalDate;
import java.time.ZoneId;

import com.hr_nexus.leave.LeaveRequest;
import com.hr_nexus.leave.LeaveRequestRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Daily reminders at 9:00 (India time).
@Component
public class ReminderScheduler {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private final LeaveRequestRepository leaveRepository;
    private final NotificationPublisher publisher;

    public ReminderScheduler(
            LeaveRequestRepository leaveRepository, NotificationPublisher publisher) {
        this.leaveRepository = leaveRepository;
        this.publisher = publisher;
    }

    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Kolkata")
    public void sendDailyReminders() {
        LocalDate tomorrow = LocalDate.now(ZONE).plusDays(1);
        long pending = 0;

        for (LeaveRequest leave : leaveRepository.findAll()) {
            if ("PENDING".equalsIgnoreCase(leave.getStatus())) {
                pending++;
            } else if ("APPROVED".equalsIgnoreCase(leave.getStatus())
                    && tomorrow.equals(leave.getStartDate())) {
                publisher.notifyEmployee(
                        leave.getEmployeeId(), "REMINDER", "Leave starts tomorrow",
                        "Your approved leave begins on " + leave.getStartDate() + ".");
            }
        }

        if (pending > 0) {
            publisher.notifyHr(
                    "REMINDER", "Leave requests waiting",
                    pending + " leave request(s) are waiting for a decision.");
        }
    }
}
