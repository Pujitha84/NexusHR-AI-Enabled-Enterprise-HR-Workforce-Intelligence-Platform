package com.hr_nexus.demo;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.hr_nexus.attendance.Attendance;
import com.hr_nexus.attendance.AttendanceRepository;
import com.hr_nexus.auth.AppUser;
import com.hr_nexus.auth.AppUserRepository;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;
import com.hr_nexus.leave.LeaveRequest;
import com.hr_nexus.leave.LeaveRequestRepository;
import com.hr_nexus.notification.NotificationPublisher;
import com.hr_nexus.payroll.PayslipService;
import com.hr_nexus.payroll.SalaryStructure;
import com.hr_nexus.payroll.SalaryStructureRepository;
import com.hr_nexus.performance.Feedback360;
import com.hr_nexus.performance.Feedback360Repository;
import com.hr_nexus.performance.Goal;
import com.hr_nexus.performance.GoalRepository;
import com.hr_nexus.performance.Performance;
import com.hr_nexus.performance.PerformanceRepository;
import com.hr_nexus.skills.EmployeeSkill;
import com.hr_nexus.skills.EmployeeSkillRepository;
import com.hr_nexus.skills.SkillRequirement;
import com.hr_nexus.skills.SkillRequirementRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills an empty database with sample people, attendance, leave, reviews,
 * goals, feedback, skills and payroll so a public demo has something to show.
 * It runs only when DEMO_DATA=true and the employees table is empty.
 *
 * Demo logins (password from DEMO_PASSWORD, default Demo@2026):
 *   hr@nexushr.demo, manager@nexushr.demo, employee@nexushr.demo
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private final boolean enabled;
    private final String demoPassword;
    private final EmployeeRepository employees;
    private final AppUserRepository users;
    private final AttendanceRepository attendance;
    private final LeaveRequestRepository leaves;
    private final PerformanceRepository reviews;
    private final GoalRepository goals;
    private final Feedback360Repository feedback;
    private final EmployeeSkillRepository skills;
    private final SkillRequirementRepository requirements;
    private final SalaryStructureRepository salaries;
    private final PayslipService payslipService;
    private final NotificationPublisher publisher;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(
            @Value("${DEMO_DATA:false}") boolean enabled,
            @Value("${DEMO_PASSWORD:Demo@2026}") String demoPassword,
            EmployeeRepository employees,
            AppUserRepository users,
            AttendanceRepository attendance,
            LeaveRequestRepository leaves,
            PerformanceRepository reviews,
            GoalRepository goals,
            Feedback360Repository feedback,
            EmployeeSkillRepository skills,
            SkillRequirementRepository requirements,
            SalaryStructureRepository salaries,
            PayslipService payslipService,
            NotificationPublisher publisher,
            PasswordEncoder passwordEncoder) {
        this.enabled = enabled;
        this.demoPassword = demoPassword;
        this.employees = employees;
        this.users = users;
        this.attendance = attendance;
        this.leaves = leaves;
        this.reviews = reviews;
        this.goals = goals;
        this.feedback = feedback;
        this.skills = skills;
        this.requirements = requirements;
        this.salaries = salaries;
        this.payslipService = payslipService;
        this.publisher = publisher;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        switchDemoLogins(enabled);
        if (!enabled) {
            return;
        }
        if (employees.count() > 0) {
            log.info("Demo data skipped: the database already has employees.");
            return;
        }
        log.info("Seeding demo data...");

        LocalDate today = LocalDate.now(ZONE);

        // name, department, title, years of service, monthly basic, allowances
        Employee aarav = employee("Aarav", "Mehta", "Engineering", "Engineering Manager", today.minusYears(6), "ACTIVE");
        Employee priya = employee("Priya", "Nair", "Engineering", "Software Engineer", today.minusYears(2), "ACTIVE");
        Employee rohan = employee("Rohan", "Iyer", "Engineering", "Backend Developer", today.minusYears(3), "ACTIVE");
        Employee sneha = employee("Sneha", "Kulkarni", "Engineering", "QA Engineer", today.minusYears(1), "ACTIVE");
        Employee karthik = employee("Karthik", "Reddy", "Engineering", "DevOps Engineer", today.minusDays(60), "ACTIVE");
        Employee ananya = employee("Ananya", "Sharma", "Human Resources", "HR Manager", today.minusYears(5), "ACTIVE");
        Employee vikram = employee("Vikram", "Rao", "Human Resources", "Recruiter", today.minusYears(2), "ON_NOTICE");
        Employee meera = employee("Meera", "Joshi", "Finance", "Finance Manager", today.minusYears(7), "ACTIVE");
        Employee arjun = employee("Arjun", "Singh", "Finance", "Accountant", today.minusYears(3), "ACTIVE");
        Employee divya = employee("Divya", "Menon", "Finance", "Payroll Analyst", today.minusMonths(10), "ACTIVE");
        Employee rahul = employee("Rahul", "Verma", "Sales", "Sales Manager", today.minusYears(4), "ACTIVE");
        Employee isha = employee("Isha", "Kapoor", "Sales", "Sales Executive", today.minusYears(1), "ACTIVE");

        List<Employee> all = List.of(aarav, priya, rohan, sneha, karthik, ananya,
                vikram, meera, arjun, divya, rahul, isha);

        seedAccounts(aarav, priya);
        seedSalaries(all);
        seedAttendance(all, priya, isha, today);
        seedLeaves(priya, rohan, sneha, isha, arjun, today);
        seedReviews(aarav, priya, rohan, sneha, karthik, ananya, vikram,
                meera, arjun, divya, rahul, isha);
        seedGoals(all, today);
        seedFeedback(aarav, priya, rohan, sneha, karthik);
        seedSkills(aarav, priya, rohan, sneha, karthik, ananya, vikram,
                meera, arjun, divya, rahul, isha);

        // Payslips for last month
        payslipService.run(YearMonth.from(today).minusMonths(1));

        publisher.notifyHr("INFO", "Demo workspace ready",
                "Sample employees, attendance, payroll and reviews were loaded.");
        for (Employee employee : all) {
            publisher.notifyEmployee(employee.getId(), "ANNOUNCEMENT",
                    "Welcome to NexusHR",
                    "This is a demo workspace. Explore leave, payslips and goals.");
        }
        log.info("Demo data ready.");
    }

    // The demo password is public, so the logins only work in demo mode
    private void switchDemoLogins(boolean on) {
        for (String email : DemoMode.LOGINS) {
            users.findByEmail(email)
                    .filter(user -> user.isEnabled() != on)
                    .ifPresent(user -> {
                        if (on) {
                            user.enable();
                        } else {
                            user.disable();
                        }
                        users.save(user);
                    });
        }
    }

    private Employee employee(
            String first, String last, String department, String title,
            LocalDate joined, String status) {
        Employee employee = new Employee();
        employee.setFirstName(first);
        employee.setLastName(last);
        employee.setEmail((first + "." + last).toLowerCase() + "@nexushr.demo");
        employee.setDepartment(department);
        employee.setJobTitle(title);
        employee.setJoiningDate(joined);
        employee.setStatus(status);
        return employees.save(employee);
    }

    private void seedAccounts(Employee manager, Employee staff) {
        account(DemoMode.HR, "HR", null);
        account(DemoMode.MANAGER, "MANAGER", manager.getId());
        account(DemoMode.EMPLOYEE, "EMPLOYEE", staff.getId());
    }

    private void account(String email, String role, Long employeeId) {
        if (users.existsByEmail(email)) {
            return;
        }
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(demoPassword));
        user.setRole(role);
        user.setEmployeeId(employeeId);
        users.save(user);
    }

    private void seedSalaries(List<Employee> all) {
        long[][] pay = {
                {120000, 40000}, {75000, 25000}, {85000, 28000}, {55000, 18000},
                {70000, 22000}, {110000, 35000}, {45000, 15000}, {115000, 38000},
                {60000, 20000}, {52000, 17000}, {105000, 36000}, {48000, 16000}};
        for (int i = 0; i < all.size(); i++) {
            SalaryStructure structure = new SalaryStructure();
            structure.setEmployeeId(all.get(i).getId());
            structure.setBasicSalary(java.math.BigDecimal.valueOf(pay[i][0]));
            structure.setAllowances(java.math.BigDecimal.valueOf(pay[i][1]));
            salaries.save(structure);
        }
    }

    private void seedAttendance(
            List<Employee> all, Employee priya, Employee isha, LocalDate today) {
        Random random = new Random(42);
        List<Attendance> rows = new ArrayList<>();
        for (Employee employee : all) {
            for (int back = 45; back >= 0; back--) {
                LocalDate date = today.minusDays(back);
                if (date.getDayOfWeek() == DayOfWeek.SATURDAY
                        || date.getDayOfWeek() == DayOfWeek.SUNDAY
                        || date.isBefore(employee.getJoiningDate())) {
                    continue;
                }
                // Priya and Isha have not checked in yet today (try the check-in button)
                if (back == 0 && (employee == priya || employee == isha)) {
                    continue;
                }
                Attendance row = new Attendance();
                row.setEmployeeId(employee.getId());
                row.setAttendanceDate(date);

                int roll = random.nextInt(100);
                // Sneha is absent more often so the risk model has something to flag
                int absentChance = "Kulkarni".equals(employee.getLastName()) ? 22 : 6;
                if (back == 0) {
                    roll = 50; // everyone else is in today
                }
                if (roll < absentChance) {
                    row.setStatus("ABSENT");
                } else if (roll >= 96) {
                    row.setStatus("ON_LEAVE");
                } else {
                    row.setStatus("PRESENT");
                    row.setCheckIn(LocalTime.of(9, 0).plusMinutes(random.nextInt(50)));
                    if (back > 0) {
                        row.setCheckOut(LocalTime.of(17, 30).plusMinutes(random.nextInt(75)));
                    }
                    row.setSource("MANUAL");
                }
                rows.add(row);
            }
        }
        attendance.saveAll(rows);
    }

    private void seedLeaves(Employee priya, Employee rohan, Employee sneha,
                            Employee isha, Employee arjun, LocalDate today) {
        leave(priya, today.minusDays(20), today.minusDays(18), "Family function", "APPROVED");
        leave(priya, today.plusDays(10), today.plusDays(11), "Medical appointment", "PENDING");
        leave(rohan, today.plusDays(7), today.plusDays(9), "Short trip home", "PENDING");
        leave(sneha, today.minusDays(35), today.minusDays(33), "Personal work", "APPROVED");
        leave(isha, today.plusDays(3), today.plusDays(4), "Wedding in the family", "PENDING");
        leave(arjun, today.minusDays(12), today.minusDays(12), "Bank work", "REJECTED");
    }

    private void leave(Employee employee, LocalDate from, LocalDate to,
                       String reason, String status) {
        LeaveRequest request = new LeaveRequest();
        request.setEmployeeId(employee.getId());
        request.setStartDate(from);
        request.setEndDate(to);
        request.setReason(reason);
        request.setStatus(status);
        leaves.save(request);
    }

    private void seedReviews(Employee... people) {
        // {first rating, second rating} in the same order as the employees
        int[][] ratings = {{4, 4}, {4, 5}, {4, 4}, {3, 2}, {3, 3}, {5, 4},
                {2, 2}, {4, 5}, {3, 4}, {3, 3}, {4, 4}, {3, 3}};
        for (int i = 0; i < people.length; i++) {
            review(people[i], "2026 H1", ratings[i][0], 120,
                    "Delivered the planned work for the half year.");
            review(people[i], "2026 Q3", ratings[i][1], 20,
                    ratings[i][1] >= ratings[i][0]
                            ? "Good progress and steady quality."
                            : "Needs support to get back on track.");
        }
    }

    private void review(Employee employee, String period, int rating,
                        int daysAgo, String comments) {
        Performance review = new Performance();
        review.setEmployeeId(employee.getId());
        review.setReviewPeriod(period);
        review.setRating(rating);
        review.setGoals("Keep improving delivery and collaboration.");
        review.setComments(comments);
        review.setCreatedAt(LocalDateTime.now(ZONE).minusDays(daysAgo));
        reviews.save(review);
    }

    private void seedGoals(List<Employee> all, LocalDate today) {
        int[] first = {80, 60, 90, 20, 40, 100, 10, 70, 55, 30, 85, 45};
        for (int i = 0; i < all.size(); i++) {
            goal(all.get(i), "Complete quarterly objectives",
                    "Finish the objectives agreed for this quarter.",
                    today.plusDays(45), first[i]);
            goal(all.get(i), "Learn one new skill",
                    "Finish a course or certification relevant to the role.",
                    today.plusDays(90), Math.max(0, first[i] - 25));
        }
    }

    private void goal(Employee employee, String title, String description,
                      LocalDate target, int progress) {
        Goal goal = new Goal();
        goal.setEmployeeId(employee.getId());
        goal.setTitle(title);
        goal.setDescription(description);
        goal.setTargetDate(target);
        goal.setProgress(progress);
        goals.save(goal);
    }

    private void seedFeedback(Employee aarav, Employee priya, Employee rohan,
                              Employee sneha, Employee karthik) {
        feedback(priya, priya, "SELF", 4, "I am happy with my delivery this quarter.");
        feedback(priya, aarav, "MANAGER", 5, "Reliable, takes ownership and mentors others.");
        feedback(priya, rohan, "PEER", 4, "Great to pair with, clear code reviews.");
        feedback(priya, sneha, "PEER", 5, "Always thinks about testing.");
        feedback(aarav, priya, "DIRECT_REPORT", 5, "Supportive manager who removes blockers.");
        feedback(aarav, rohan, "DIRECT_REPORT", 4, "Clear direction, could delegate a bit more.");
        feedback(sneha, aarav, "MANAGER", 2, "Needs to be more consistent on deadlines.");
        feedback(sneha, karthik, "PEER", 3, "Helpful, but handovers are sometimes late.");
    }

    private void feedback(Employee subject, Employee reviewer, String relationship,
                          int rating, String comments) {
        Feedback360 entry = new Feedback360();
        entry.setSubjectEmployeeId(subject.getId());
        entry.setReviewerEmployeeId(reviewer.getId());
        entry.setRelationship(relationship);
        entry.setRating(rating);
        entry.setComments(comments);
        feedback.save(entry);
    }

    private void seedSkills(Employee... p) {
        String[][] required = {
                {"Engineering", "Java", "4"}, {"Engineering", "React", "3"},
                {"Engineering", "SQL", "3"}, {"Engineering", "Docker", "3"},
                {"Engineering", "Testing", "3"},
                {"Human Resources", "Recruiting", "4"},
                {"Human Resources", "Communication", "4"},
                {"Human Resources", "HR Policy", "3"},
                {"Finance", "Excel", "4"}, {"Finance", "Accounting", "4"},
                {"Finance", "Compliance", "3"},
                {"Sales", "Negotiation", "4"}, {"Sales", "CRM", "3"},
                {"Sales", "Communication", "4"}};
        for (String[] row : required) {
            requirements.save(new SkillRequirement(row[0], row[1], Integer.parseInt(row[2])));
        }

        // Order: aarav, priya, rohan, sneha, karthik, ananya, vikram, meera, arjun, divya, rahul, isha
        Object[][][] skillSets = {
                {{"Java", 5}, {"React", 3}, {"SQL", 4}, {"Docker", 4}, {"Testing", 3}},
                {{"Java", 4}, {"React", 4}, {"SQL", 3}, {"Docker", 2}, {"Testing", 3}},
                {{"Java", 5}, {"SQL", 5}, {"Docker", 3}, {"Testing", 2}},
                {{"Testing", 5}, {"SQL", 2}, {"Java", 2}},
                {{"Docker", 5}, {"Java", 3}, {"SQL", 2}},
                {{"Recruiting", 4}, {"Communication", 5}, {"HR Policy", 4}},
                {{"Recruiting", 3}, {"Communication", 3}},
                {{"Excel", 5}, {"Accounting", 5}, {"Compliance", 4}},
                {{"Excel", 4}, {"Accounting", 3}},
                {{"Excel", 3}, {"Compliance", 2}},
                {{"Negotiation", 5}, {"CRM", 4}, {"Communication", 4}},
                {{"Negotiation", 3}, {"CRM", 2}, {"Communication", 4}}};
        for (int i = 0; i < p.length; i++) {
            for (Object[] skill : skillSets[i]) {
                skills.save(new EmployeeSkill(
                        p[i].getId(), (String) skill[0], (Integer) skill[1]));
            }
        }
    }
}
