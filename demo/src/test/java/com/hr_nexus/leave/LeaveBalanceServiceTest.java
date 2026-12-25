package com.hr_nexus.leave;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class LeaveBalanceServiceTest {

    @Test
    void countsInclusiveCalendarDays() {
        assertEquals(3, LeaveBalanceService.daysInYear(
                LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 4), 2026));
    }

    @Test
    void onlyCountsDaysInsideTheYear() {
        // 30 Dec 2026 to 2 Jan 2027: two days fall in 2026, two in 2027
        LocalDate start = LocalDate.of(2026, 12, 30);
        LocalDate end = LocalDate.of(2027, 1, 2);

        assertEquals(2, LeaveBalanceService.daysInYear(start, end, 2026));
        assertEquals(2, LeaveBalanceService.daysInYear(start, end, 2027));
    }

    @Test
    void unrelatedYearGivesZero() {
        assertEquals(0, LeaveBalanceService.daysInYear(
                LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 4), 2025));
    }
}
