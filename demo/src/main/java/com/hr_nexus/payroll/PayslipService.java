package com.hr_nexus.payroll;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.hr_nexus.attendance.Attendance;
import com.hr_nexus.attendance.AttendanceRepository;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;
import com.hr_nexus.notification.NotificationPublisher;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Runs payroll for a month and builds payslip views. */
@Service
public class PayslipService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    public record Line(String label, BigDecimal amount) {
    }

    public record Payslip(
            Long id,
            Long employeeId,
            String employeeName,
            String department,
            String jobTitle,
            String payPeriod,
            LocalDate paymentDate,
            List<Line> earnings,
            List<Line> deductions,
            BigDecimal grossPay,
            BigDecimal totalDeductions,
            BigDecimal netPay) {
    }

    public record RunSummary(
            String payPeriod, int created, int skipped, BigDecimal totalNet,
            List<String> notes) {
    }

    private final PayrollRepository payrollRepository;
    private final SalaryStructureRepository structureRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceRepository attendanceRepository;
    private final NotificationPublisher publisher;

    public PayslipService(
            PayrollRepository payrollRepository,
            SalaryStructureRepository structureRepository,
            EmployeeRepository employeeRepository,
            AttendanceRepository attendanceRepository,
            NotificationPublisher publisher) {
        this.payrollRepository = payrollRepository;
        this.structureRepository = structureRepository;
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
        this.publisher = publisher;
    }

    /** Same text the Payroll page uses for a pay period, e.g. "October 2026". */
    public static String periodLabel(YearMonth month) {
        return month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                + " " + month.getYear();
    }

    @Transactional
    public RunSummary run(YearMonth month) {
        YearMonth current = YearMonth.now(ZONE);
        if (month.isAfter(current) || month.isBefore(current.minusYears(2))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Choose a month in the last two years, up to the current month");
        }

        String label = periodLabel(month);
        int workingDays = PayrollCalculator.workingDaysIn(month);

        List<String> alreadyPaid = payrollRepository
                .findByPayPeriodOrderByCreatedAtDesc(label).stream()
                .map(p -> String.valueOf(p.getEmployeeId()))
                .toList();

        int created = 0;
        int skipped = 0;
        BigDecimal totalNet = BigDecimal.ZERO;
        List<String> notes = new ArrayList<>();

        for (Employee employee : employeeRepository.findAll()) {
            if ("OFFBOARDED".equals(employee.getStatus())) {
                continue;
            }
            if (alreadyPaid.contains(String.valueOf(employee.getId()))) {
                skipped++;
                continue;
            }
            SalaryStructure structure = structureRepository
                    .findByEmployeeId(employee.getId()).orElse(null);
            if (structure == null) {
                skipped++;
                notes.add(employee.getFirstName() + " " + employee.getLastName()
                        + ": no salary structure set");
                continue;
            }

            int absent = (int) attendanceRepository
                    .findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                            employee.getId(), month.atDay(1), month.atEndOfMonth())
                    .stream()
                    .filter(a -> "ABSENT".equalsIgnoreCase(a.getStatus()))
                    .count();

            PayrollCalculator.Result result = PayrollCalculator.calculate(
                    structure.getBasicSalary(), structure.getAllowances(),
                    absent, workingDays);

            Payroll payroll = new Payroll();
            payroll.setEmployeeId(employee.getId());
            payroll.setPayPeriod(label);
            payroll.setBasicSalary(result.basic());
            payroll.setAllowances(result.allowances());
            payroll.setDeductions(result.totalDeductions());
            payroll.setNetSalary(result.net());
            payroll.setPaymentDate(month.atEndOfMonth());
            payroll.setPfDeduction(result.pf());
            payroll.setProfessionalTax(result.professionalTax());
            payroll.setIncomeTax(result.incomeTax());
            payroll.setLopDeduction(result.lossOfPay());
            payrollRepository.save(payroll);

            publisher.notifyEmployee(
                    employee.getId(), "INFO", "Payslip ready",
                    "Your payslip for " + label + " is available.");
            created++;
            totalNet = totalNet.add(result.net());
        }

        return new RunSummary(label, created, skipped, totalNet, notes);
    }

    public Payslip payslip(Long payrollId) {
        Payroll payroll = payrollRepository.findById(payrollId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Payslip not found"));
        return toPayslip(payroll);
    }

    public Payslip toPayslip(Payroll payroll) {
        Employee employee = employeeRepository.findById(payroll.getEmployeeId()).orElse(null);

        List<Line> earnings = new ArrayList<>();
        earnings.add(new Line("Basic salary", payroll.getBasicSalary()));
        BigDecimal allowances = orZero(payroll.getAllowances());
        if (allowances.signum() > 0) {
            earnings.add(new Line("Allowances", allowances));
        }

        List<Line> deductions = new ArrayList<>();
        boolean detailed = payroll.getPfDeduction() != null
                || payroll.getIncomeTax() != null
                || payroll.getLopDeduction() != null;
        if (detailed) {
            addIfPositive(deductions, "Loss of pay", payroll.getLopDeduction());
            addIfPositive(deductions, "Provident fund", payroll.getPfDeduction());
            addIfPositive(deductions, "Professional tax", payroll.getProfessionalTax());
            addIfPositive(deductions, "Income tax (TDS)", payroll.getIncomeTax());
        } else {
            addIfPositive(deductions, "Deductions", payroll.getDeductions());
        }

        BigDecimal gross = payroll.getBasicSalary().add(allowances);

        return new Payslip(
                payroll.getId(), payroll.getEmployeeId(),
                employee == null
                        ? "Employee #" + payroll.getEmployeeId()
                        : employee.getFirstName() + " " + employee.getLastName(),
                employee == null ? null : employee.getDepartment(),
                employee == null ? null : employee.getJobTitle(),
                payroll.getPayPeriod(), payroll.getPaymentDate(),
                earnings, deductions, gross,
                orZero(payroll.getDeductions()), payroll.getNetSalary());
    }

    private static void addIfPositive(List<Line> lines, String label, BigDecimal amount) {
        if (amount != null && amount.signum() > 0) {
            lines.add(new Line(label, amount));
        }
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    // Used by the demo data seeder
    public static int countAbsent(List<Attendance> records) {
        return (int) records.stream()
                .filter(a -> "ABSENT".equalsIgnoreCase(a.getStatus())).count();
    }
}
