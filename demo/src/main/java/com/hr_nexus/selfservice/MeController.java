package com.hr_nexus.selfservice;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import com.hr_nexus.attendance.Attendance;
import com.hr_nexus.attendance.AttendanceRepository;
import com.hr_nexus.auth.AppUser;
import com.hr_nexus.auth.CurrentUserService;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;
import com.hr_nexus.leave.LeaveBalanceService;
import com.hr_nexus.payroll.PayrollRepository;
import com.hr_nexus.payroll.PayslipService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

// Self-service for employees and managers: profile, biometric check-in
// simulation, own attendance and own payslips.
@RestController
@RequestMapping("/api/me")
public class MeController {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    public record ColleagueOption(
            Long id, String name, String jobTitle, String department) {
    }

    public record TodayAttendance(
            String status, LocalTime checkIn, LocalTime checkOut, String source) {
    }

    public record Profile(
            Long employeeId,
            String name,
            String email,
            String role,
            String department,
            String jobTitle,
            String status,
            LocalDate joiningDate,
            LeaveBalanceService.Balance leaveBalance,
            TodayAttendance today) {
    }

    public record ScanResult(
            boolean matched,
            double confidence,
            String deviceId,
            String action,
            Attendance record) {
    }

    private final CurrentUserService currentUser;
    private final EmployeeRepository employeeRepository;
    private final AttendanceRepository attendanceRepository;
    private final LeaveBalanceService leaveBalanceService;
    private final PayrollRepository payrollRepository;
    private final PayslipService payslipService;

    public MeController(
            CurrentUserService currentUser,
            EmployeeRepository employeeRepository,
            AttendanceRepository attendanceRepository,
            LeaveBalanceService leaveBalanceService,
            PayrollRepository payrollRepository,
            PayslipService payslipService) {
        this.currentUser = currentUser;
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
        this.leaveBalanceService = leaveBalanceService;
        this.payrollRepository = payrollRepository;
        this.payslipService = payslipService;
    }

    @GetMapping("/profile")
    public Profile profile(Authentication authentication) {
        AppUser user = currentUser.require(authentication);
        Long employeeId = currentUser.requireEmployeeId(authentication);
        Employee employee = employee(employeeId);

        LocalDate today = LocalDate.now(ZONE);
        TodayAttendance todayRecord = attendanceRepository
                .findByEmployeeIdAndAttendanceDate(employeeId, today)
                .map(a -> new TodayAttendance(
                        a.getStatus(), a.getCheckIn(), a.getCheckOut(), a.getSource()))
                .orElse(null);

        return new Profile(
                employee.getId(),
                employee.getFirstName() + " " + employee.getLastName(),
                employee.getEmail(), user.getRole(),
                employee.getDepartment(), employee.getJobTitle(),
                employee.getStatus(), employee.getJoiningDate(),
                leaveBalanceService.balanceFor(employeeId, today.getYear()),
                todayRecord);
    }

    // People to choose from when giving 360 feedback
    @GetMapping("/colleagues")
    public List<ColleagueOption> colleagues(Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);
        return employeeRepository.findAll().stream()
                .filter(e -> !e.getId().equals(employeeId))
                .filter(e -> !"OFFBOARDED".equals(e.getStatus()))
                .map(e -> new ColleagueOption(
                        e.getId(), e.getFirstName() + " " + e.getLastName(),
                        e.getJobTitle(), e.getDepartment()))
                .toList();
    }

    // Simulated biometric scan: no device is attached, the scan always
    // "matches" with a confidence score, then the time is recorded.
    @PostMapping("/attendance/check-in")
    public ScanResult checkIn(Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);
        LocalDate today = LocalDate.now(ZONE);

        Attendance record = attendanceRepository
                .findByEmployeeIdAndAttendanceDate(employeeId, today)
                .orElseGet(Attendance::new);

        if ("ON_LEAVE".equalsIgnoreCase(record.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "You are marked on leave today");
        }
        if (record.getCheckIn() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You already checked in at " + record.getCheckIn().truncatedTo(ChronoUnit.MINUTES));
        }

        record.setEmployeeId(employeeId);
        record.setAttendanceDate(today);
        record.setStatus("PRESENT");
        record.setCheckIn(LocalTime.now(ZONE).truncatedTo(ChronoUnit.SECONDS));
        record.setCheckOut(null);
        record.setSource("BIOMETRIC_SIM");
        Attendance saved = attendanceRepository.save(record);
        return new ScanResult(true, scanConfidence(), "SIM-GATE-01", "CHECK_IN", saved);
    }

    @PostMapping("/attendance/check-out")
    public ScanResult checkOut(Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);
        LocalDate today = LocalDate.now(ZONE);

        Attendance record = attendanceRepository
                .findByEmployeeIdAndAttendanceDate(employeeId, today)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "Check in before checking out"));
        if (record.getCheckIn() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Check in before checking out");
        }
        if (record.getCheckOut() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "You already checked out today");
        }

        LocalTime now = LocalTime.now(ZONE).truncatedTo(ChronoUnit.SECONDS);
        // Guard against a check-in time that is later than the clock (time zones)
        record.setCheckOut(now.isBefore(record.getCheckIn()) ? record.getCheckIn() : now);
        Attendance saved = attendanceRepository.save(record);
        return new ScanResult(true, scanConfidence(), "SIM-GATE-01", "CHECK_OUT", saved);
    }

    // Own attendance for a month (default: this month) with totals
    @GetMapping("/attendance")
    public Map<String, Object> attendance(
            @RequestParam(required = false) String month,
            Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);

        YearMonth selected;
        try {
            selected = month == null ? YearMonth.now(ZONE) : YearMonth.parse(month);
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Month must use YYYY-MM format");
        }
        if (selected.isAfter(YearMonth.now(ZONE))
                || selected.isBefore(YearMonth.now(ZONE).minusYears(5))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Choose a month within the last five years");
        }

        List<Attendance> records = attendanceRepository
                .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                        employeeId, selected.atDay(1), selected.atEndOfMonth());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("month", selected.toString());
        result.put("presentDays", records.stream()
                .filter(a -> "PRESENT".equalsIgnoreCase(a.getStatus())).count());
        result.put("absentDays", records.stream()
                .filter(a -> "ABSENT".equalsIgnoreCase(a.getStatus())).count());
        result.put("leaveDays", records.stream()
                .filter(a -> "ON_LEAVE".equalsIgnoreCase(a.getStatus())).count());
        result.put("records", records);
        return result;
    }

    @GetMapping("/payslips")
    public List<PayslipService.Payslip> payslips(Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);
        return payrollRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId)
                .stream()
                .map(payslipService::toPayslip)
                .toList();
    }

    private Employee employee(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found"));
    }

    private double scanConfidence() {
        double value = 0.95 + ThreadLocalRandom.current().nextDouble() * 0.049;
        return Math.round(value * 1000.0) / 1000.0;
    }
}
