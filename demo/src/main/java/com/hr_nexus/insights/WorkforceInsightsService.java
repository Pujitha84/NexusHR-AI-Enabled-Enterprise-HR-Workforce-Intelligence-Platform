package com.hr_nexus.insights;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.hr_nexus.attendance.Attendance;
import com.hr_nexus.attendance.AttendanceRepository;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;
import com.hr_nexus.leave.LeaveRequestRepository;
import com.hr_nexus.payroll.Payroll;
import com.hr_nexus.payroll.PayrollRepository;
import com.hr_nexus.performance.Feedback360;
import com.hr_nexus.performance.Feedback360Repository;
import com.hr_nexus.performance.Goal;
import com.hr_nexus.performance.GoalRepository;
import com.hr_nexus.performance.Performance;
import com.hr_nexus.performance.PerformanceRepository;
import com.hr_nexus.skills.EmployeeSkill;
import com.hr_nexus.skills.EmployeeSkillRepository;
import com.hr_nexus.skills.SkillGapAnalyzer;
import com.hr_nexus.skills.SkillRequirement;
import com.hr_nexus.skills.SkillRequirementRepository;

import org.springframework.stereotype.Service;

/** Engagement scoring, skill gap analysis and admin dashboard statistics. */
@Service
public class WorkforceInsightsService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    public record EngagementReport(
            Double averageScore,
            Map<String, Long> distribution,
            List<EngagementScorer.Score> items) {
    }

    public record TopGap(String skill, int employeesAffected, double averageGap) {
    }

    public record DepartmentGap(
            String department,
            int headcount,
            int employeesWithGaps,
            double averageGap,
            List<TopGap> topGaps) {
    }

    public record SkillGapReport(
            List<DepartmentGap> departments,
            List<SkillGapAnalyzer.EmployeeGap> employees) {
    }

    public record MonthCount(String month, long count) {
    }

    public record DayAttendance(String date, long present, long absent, long onLeave) {
    }

    public record PeriodCost(String period, BigDecimal totalNet, int payslips) {
    }

    public record WorkforceStats(
            int headcount,
            Map<String, Long> byDepartment,
            Map<String, Long> byStatus,
            List<MonthCount> joiners,
            List<DayAttendance> attendanceTrend,
            Map<String, Long> leaveByStatus,
            Double averageRating,
            Map<String, Long> ratingDistribution,
            List<PeriodCost> payrollCost) {
    }

    private final EmployeeRepository employeeRepository;
    private final AttendanceRepository attendanceRepository;
    private final PerformanceRepository performanceRepository;
    private final GoalRepository goalRepository;
    private final Feedback360Repository feedbackRepository;
    private final EmployeeSkillRepository skillRepository;
    private final SkillRequirementRepository requirementRepository;
    private final LeaveRequestRepository leaveRepository;
    private final PayrollRepository payrollRepository;

    public WorkforceInsightsService(
            EmployeeRepository employeeRepository,
            AttendanceRepository attendanceRepository,
            PerformanceRepository performanceRepository,
            GoalRepository goalRepository,
            Feedback360Repository feedbackRepository,
            EmployeeSkillRepository skillRepository,
            SkillRequirementRepository requirementRepository,
            LeaveRequestRepository leaveRepository,
            PayrollRepository payrollRepository) {
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
        this.performanceRepository = performanceRepository;
        this.goalRepository = goalRepository;
        this.feedbackRepository = feedbackRepository;
        this.skillRepository = skillRepository;
        this.requirementRepository = requirementRepository;
        this.leaveRepository = leaveRepository;
        this.payrollRepository = payrollRepository;
    }

    // ---------------------------------------------------------------- engagement

    public EngagementReport engagementReport() {
        List<Employee> active = employeeRepository.findAll().stream()
                .filter(e -> !"OFFBOARDED".equals(e.getStatus()))
                .toList();
        List<EngagementScorer.Score> items = engagementFor(active);

        double total = 0;
        int counted = 0;
        Map<String, Long> distribution = new LinkedHashMap<>();
        for (String level : List.of("HIGH", "MODERATE", "LOW", "UNKNOWN")) {
            distribution.put(level, 0L);
        }
        for (EngagementScorer.Score item : items) {
            distribution.merge(item.level(), 1L, Long::sum);
            if (item.score() != null) {
                total += item.score();
                counted++;
            }
        }
        Double average = counted == 0 ? null : Math.round(total / counted * 10.0) / 10.0;

        items.sort(Comparator.comparing(
                EngagementScorer.Score::score,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return new EngagementReport(average, distribution, items);
    }

    /** Engagement for any group of employees (used by the manager dashboard too). */
    public List<EngagementScorer.Score> engagementFor(Collection<Employee> employees) {
        LocalDate today = LocalDate.now(ZONE);

        Map<Long, int[]> attendance = new HashMap<>(); // present, absent
        for (Attendance record : attendanceRepository
                .findByAttendanceDateBetweenOrderByAttendanceDateDescEmployeeIdAsc(
                        today.minusDays(30), today)) {
            int[] counts = attendance.computeIfAbsent(
                    record.getEmployeeId(), id -> new int[2]);
            if ("PRESENT".equalsIgnoreCase(record.getStatus())) {
                counts[0]++;
            } else if ("ABSENT".equalsIgnoreCase(record.getStatus())) {
                counts[1]++;
            }
        }

        Map<Long, List<Integer>> ratings = new HashMap<>();
        for (Performance review : performanceRepository.findAllByOrderByCreatedAtDesc()) {
            List<Integer> list = ratings.computeIfAbsent(
                    review.getEmployeeId(), id -> new ArrayList<>());
            if (list.size() < 3) {
                list.add(review.getRating());
            }
        }

        Map<Long, double[]> goals = new HashMap<>(); // progress sum, count
        for (Goal goal : goalRepository.findAllByOrderByCreatedAtDesc()) {
            double[] t = goals.computeIfAbsent(goal.getEmployeeId(), id -> new double[2]);
            t[0] += goal.getProgress();
            t[1]++;
        }

        Map<Long, double[]> feedback = new HashMap<>(); // rating sum, count
        for (Feedback360 entry : feedbackRepository.findAll()) {
            double[] t = feedback.computeIfAbsent(
                    entry.getSubjectEmployeeId(), id -> new double[2]);
            t[0] += entry.getRating();
            t[1]++;
        }

        List<EngagementScorer.Score> result = new ArrayList<>();
        for (Employee employee : employees) {
            Long id = employee.getId();

            Double attendanceRate = null;
            int[] counts = attendance.get(id);
            if (counts != null && counts[0] + counts[1] > 0) {
                attendanceRate = counts[0] / (double) (counts[0] + counts[1]);
            }
            Double averageRating = null;
            List<Integer> list = ratings.get(id);
            if (list != null && !list.isEmpty()) {
                averageRating = list.stream().mapToInt(Integer::intValue).average().orElse(0);
            }
            Double goalProgress = null;
            double[] g = goals.get(id);
            if (g != null && g[1] > 0) {
                goalProgress = g[0] / g[1];
            }
            Double feedbackRating = null;
            double[] f = feedback.get(id);
            if (f != null && f[1] > 0) {
                feedbackRating = f[0] / f[1];
            }

            result.add(EngagementScorer.score(
                    id, employee.getFirstName() + " " + employee.getLastName(),
                    employee.getDepartment(),
                    attendanceRate, averageRating, goalProgress, feedbackRating));
        }
        return result;
    }

    // ---------------------------------------------------------------- skill gaps

    public SkillGapReport skillGapReport() {
        List<SkillRequirement> requirements =
                requirementRepository.findAllByOrderByDepartmentAscSkillNameAsc();

        Map<Long, List<EmployeeSkill>> skillsByEmployee = new HashMap<>();
        for (EmployeeSkill skill : skillRepository.findAll()) {
            skillsByEmployee.computeIfAbsent(
                    skill.getEmployeeId(), id -> new ArrayList<>()).add(skill);
        }

        List<Employee> active = employeeRepository.findAll().stream()
                .filter(e -> !"OFFBOARDED".equals(e.getStatus()))
                .toList();

        List<SkillGapAnalyzer.EmployeeGap> all = new ArrayList<>();
        for (Employee employee : active) {
            all.add(SkillGapAnalyzer.analyze(
                    employee.getId(),
                    employee.getFirstName() + " " + employee.getLastName(),
                    employee.getDepartment(), employee.getJobTitle(),
                    skillsByEmployee.getOrDefault(employee.getId(), List.of()),
                    requirements));
        }

        // Departments that have at least one requirement
        Map<String, List<SkillGapAnalyzer.EmployeeGap>> byDepartment = new TreeMap<>();
        for (SkillRequirement requirement : requirements) {
            byDepartment.putIfAbsent(requirement.getDepartment().toLowerCase(), new ArrayList<>());
        }
        for (SkillGapAnalyzer.EmployeeGap gap : all) {
            if (gap.department() == null) {
                continue;
            }
            List<SkillGapAnalyzer.EmployeeGap> list =
                    byDepartment.get(gap.department().toLowerCase());
            if (list != null) {
                list.add(gap);
            }
        }

        List<DepartmentGap> departments = new ArrayList<>();
        for (List<SkillGapAnalyzer.EmployeeGap> group : byDepartment.values()) {
            if (group.isEmpty()) {
                continue;
            }
            int withGaps = 0;
            int totalGap = 0;
            Map<String, int[]> skillTotals = new HashMap<>(); // affected, gap sum
            Map<String, String> skillNames = new HashMap<>();
            for (SkillGapAnalyzer.EmployeeGap employeeGap : group) {
                totalGap += employeeGap.totalGap();
                if (!employeeGap.gaps().isEmpty()) {
                    withGaps++;
                }
                for (SkillGapAnalyzer.Gap gap : employeeGap.gaps()) {
                    String key = gap.skill().toLowerCase();
                    skillNames.putIfAbsent(key, gap.skill());
                    int[] t = skillTotals.computeIfAbsent(key, k -> new int[2]);
                    t[0]++;
                    t[1] += gap.gap();
                }
            }
            List<TopGap> top = new ArrayList<>();
            skillTotals.forEach((key, t) -> top.add(new TopGap(
                    skillNames.get(key), t[0], Math.round(t[1] * 10.0 / t[0]) / 10.0)));
            top.sort(Comparator.comparingInt(TopGap::employeesAffected).reversed());

            departments.add(new DepartmentGap(
                    group.get(0).department(), group.size(), withGaps,
                    Math.round(totalGap * 10.0 / group.size()) / 10.0,
                    top.size() > 5 ? top.subList(0, 5) : top));
        }

        List<SkillGapAnalyzer.EmployeeGap> withGaps = new ArrayList<>();
        for (SkillGapAnalyzer.EmployeeGap gap : all) {
            if (!gap.gaps().isEmpty()) {
                withGaps.add(gap);
            }
        }
        withGaps.sort(Comparator.comparingInt(SkillGapAnalyzer.EmployeeGap::totalGap).reversed());
        return new SkillGapReport(departments, withGaps);
    }

    // ---------------------------------------------------------------- dashboard

    public WorkforceStats workforceStats() {
        LocalDate today = LocalDate.now(ZONE);
        List<Employee> employees = employeeRepository.findAll();
        List<Employee> active = employees.stream()
                .filter(e -> !"OFFBOARDED".equals(e.getStatus()))
                .toList();

        Map<String, Long> byDepartment = new TreeMap<>();
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (String status : List.of("ACTIVE", "ON_NOTICE", "OFFBOARDED")) {
            byStatus.put(status, 0L);
        }
        for (Employee employee : employees) {
            byStatus.merge(employee.getStatus(), 1L, Long::sum);
        }
        for (Employee employee : active) {
            byDepartment.merge(
                    employee.getDepartment() == null ? "Unassigned" : employee.getDepartment(),
                    1L, Long::sum);
        }

        // Joiners per month, last 6 months
        List<MonthCount> joiners = new ArrayList<>();
        YearMonth thisMonth = YearMonth.from(today);
        for (int i = 5; i >= 0; i--) {
            YearMonth month = thisMonth.minusMonths(i);
            long count = employees.stream()
                    .filter(e -> e.getJoiningDate() != null
                            && YearMonth.from(e.getJoiningDate()).equals(month))
                    .count();
            joiners.add(new MonthCount(month.toString(), count));
        }

        // Attendance for the last 14 days
        Map<LocalDate, long[]> perDay = new TreeMap<>();
        for (int i = 13; i >= 0; i--) {
            perDay.put(today.minusDays(i), new long[3]);
        }
        for (Attendance record : attendanceRepository
                .findByAttendanceDateBetweenOrderByAttendanceDateDescEmployeeIdAsc(
                        today.minusDays(13), today)) {
            long[] t = perDay.get(record.getAttendanceDate());
            if (t == null) {
                continue;
            }
            if ("PRESENT".equalsIgnoreCase(record.getStatus())) {
                t[0]++;
            } else if ("ABSENT".equalsIgnoreCase(record.getStatus())) {
                t[1]++;
            } else if ("ON_LEAVE".equalsIgnoreCase(record.getStatus())) {
                t[2]++;
            }
        }
        List<DayAttendance> trend = new ArrayList<>();
        perDay.forEach((date, t) ->
                trend.add(new DayAttendance(date.toString(), t[0], t[1], t[2])));

        Map<String, Long> leaveByStatus = new LinkedHashMap<>();
        for (String status : List.of("PENDING", "APPROVED", "REJECTED")) {
            leaveByStatus.put(status, 0L);
        }
        leaveRepository.findAll().forEach(
                leave -> leaveByStatus.merge(leave.getStatus(), 1L, Long::sum));

        Map<String, Long> ratingDistribution = new LinkedHashMap<>();
        for (int i = 1; i <= 5; i++) {
            ratingDistribution.put(String.valueOf(i), 0L);
        }
        double ratingTotal = 0;
        int ratingCount = 0;
        for (Performance review : performanceRepository.findAllByOrderByCreatedAtDesc()) {
            ratingDistribution.merge(String.valueOf(review.getRating()), 1L, Long::sum);
            ratingTotal += review.getRating();
            ratingCount++;
        }
        Double averageRating = ratingCount == 0
                ? null : Math.round(ratingTotal / ratingCount * 10.0) / 10.0;

        // Payroll cost per pay period, oldest first, last 6 periods
        Map<String, BigDecimal> periodTotals = new LinkedHashMap<>();
        Map<String, Integer> periodCounts = new HashMap<>();
        Map<String, LocalDateTime> periodFirst = new HashMap<>();
        for (Payroll payroll : payrollRepository.findAll()) {
            String period = payroll.getPayPeriod();
            periodTotals.merge(period, payroll.getNetSalary(), BigDecimal::add);
            periodCounts.merge(period, 1, Integer::sum);
            LocalDateTime created = payroll.getCreatedAt() == null
                    ? LocalDateTime.MIN : payroll.getCreatedAt();
            periodFirst.merge(period, created,
                    (a, b) -> a.isBefore(b) ? a : b);
        }
        List<PeriodCost> costs = new ArrayList<>();
        periodTotals.forEach((period, total) ->
                costs.add(new PeriodCost(period, total, periodCounts.get(period))));
        costs.sort(Comparator.comparing(c -> periodFirst.get(c.period())));
        List<PeriodCost> lastSix = costs.size() > 6
                ? costs.subList(costs.size() - 6, costs.size()) : costs;

        return new WorkforceStats(
                active.size(), byDepartment, byStatus, joiners, trend,
                leaveByStatus, averageRating, ratingDistribution, lastSix);
    }
}
