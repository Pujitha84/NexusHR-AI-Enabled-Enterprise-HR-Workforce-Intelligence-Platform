package com.hr_nexus.leave;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Annual leave balance: entitlement minus approved days (pending shown separately). */
@Service
public class LeaveBalanceService {

    public record Balance(
            Long employeeId,
            int year,
            int entitlement,
            long approvedDays,
            long pendingDays,
            long remaining) {
    }

    private final LeaveRequestRepository repository;
    private final int entitlement;

    public LeaveBalanceService(
            LeaveRequestRepository repository,
            @Value("${app.leave.annual-days:24}") int entitlement) {
        this.repository = repository;
        this.entitlement = entitlement;
    }

    public Balance balanceFor(Long employeeId, int year) {
        long approved = 0;
        long pending = 0;
        List<LeaveRequest> requests =
                repository.findByEmployeeIdOrderByStartDateDesc(employeeId);
        for (LeaveRequest request : requests) {
            long days = daysInYear(request.getStartDate(), request.getEndDate(), year);
            if ("APPROVED".equalsIgnoreCase(request.getStatus())) {
                approved += days;
            } else if ("PENDING".equalsIgnoreCase(request.getStatus())) {
                pending += days;
            }
        }
        long remaining = Math.max(0, entitlement - approved - pending);
        return new Balance(employeeId, year, entitlement, approved, pending, remaining);
    }

    /** Calendar days (inclusive) of start..end that fall inside the given year. */
    public static long daysInYear(LocalDate start, LocalDate end, int year) {
        if (start == null || end == null) {
            return 0;
        }
        LocalDate from = start.isBefore(LocalDate.of(year, 1, 1))
                ? LocalDate.of(year, 1, 1) : start;
        LocalDate to = end.isAfter(LocalDate.of(year, 12, 31))
                ? LocalDate.of(year, 12, 31) : end;
        if (to.isBefore(from)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(from, to) + 1;
    }
}
