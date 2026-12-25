package com.hr_nexus.selfservice;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.hr_nexus.attendance.Attendance;
import com.hr_nexus.attendance.AttendanceRepository;
import com.hr_nexus.auth.CurrentUserService;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;
import com.hr_nexus.insights.AttritionRisk;
import com.hr_nexus.insights.EngagementScorer;
import com.hr_nexus.insights.InsightsService;
import com.hr_nexus.insights.WorkforceInsightsService;
import com.hr_nexus.leave.LeaveRequest;
import com.hr_nexus.leave.LeaveRequestRepository;
import com.hr_nexus.notification.NotificationPublisher;
import com.hr_nexus.performance.Goal;
import com.hr_nexus.performance.GoalRepository;
import com.hr_nexus.performance.Performance;
import com.hr_nexus.performance.PerformanceRepository;
import com.hr_nexus.performance.ScorecardService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

// Manager dashboard: the team is every active employee in the manager's
// department.
@RestController
@RequestMapping("/api/manager")
public class ManagerController {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    public record TeamMember(
            Long id,
            String name,
            String jobTitle,
            String status,
            String today,
            LocalTime checkIn,
            Double averageRating,
            String trend,
            double goalProgress,
            Integer engagementScore,
            String engagementLevel,
            Integer riskScore,
            String riskLevel) {
    }

    public record PendingLeave(
            Long id, Long employeeId, String employeeName,
            LocalDate startDate, LocalDate endDate, String reason) {
    }

    public record Dashboard(
            String department,
            int teamSize,
            long presentToday,
            long onLeaveToday,
            long notMarkedToday,
            Double teamAverageRating,
            Double teamEngagement,
            long atRisk,
            List<TeamMember> members,
            List<PendingLeave> pendingLeaves) {
    }

    public record GoalRequest(
            Long employeeId, String title, String description, LocalDate targetDate) {
    }

    public record ReviewRequest(
            Long employeeId, String reviewPeriod, Integer rating,
            String goals, String comments) {
    }

    private final CurrentUserService currentUser;
    private final TeamService teamService;
    private final EmployeeRepository employeeRepository;
    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRepository;
    private final ScorecardService scorecardService;
    private final InsightsService insightsService;
    private final WorkforceInsightsService workforceInsightsService;
    private final GoalRepository goalRepository;
    private final PerformanceRepository performanceRepository;
    private final NotificationPublisher publisher;

    public ManagerController(
            CurrentUserService currentUser,
            TeamService teamService,
            EmployeeRepository employeeRepository,
            AttendanceRepository attendanceRepository,
            LeaveRequestRepository leaveRepository,
            ScorecardService scorecardService,
            InsightsService insightsService,
            WorkforceInsightsService workforceInsightsService,
            GoalRepository goalRepository,
            PerformanceRepository performanceRepository,
            NotificationPublisher publisher) {
        this.currentUser = currentUser;
        this.teamService = teamService;
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
        this.leaveRepository = leaveRepository;
        this.scorecardService = scorecardService;
        this.insightsService = insightsService;
        this.workforceInsightsService = workforceInsightsService;
        this.goalRepository = goalRepository;
        this.performanceRepository = performanceRepository;
        this.publisher = publisher;
    }

    @GetMapping("/dashboard")
    public Dashboard dashboard(Authentication authentication) {
        Long managerId = currentUser.requireEmployeeId(authentication);
        Employee manager = employeeRepository.findById(managerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found"));
        List<Employee> team = teamService.teamOf(managerId);

        LocalDate today = LocalDate.now(ZONE);
        Map<Long, Attendance> todayRecords = new HashMap<>();
        for (Attendance record : attendanceRepository
                .findByAttendanceDateOrderByEmployeeIdAsc(today)) {
            todayRecords.put(record.getEmployeeId(), record);
        }

        Map<Long, AttritionRisk> risks = new HashMap<>();
        for (AttritionRisk risk : insightsService.getAttritionRisks()) {
            risks.put(risk.employeeId(), risk);
        }
        Map<Long, EngagementScorer.Score> engagement = new HashMap<>();
        for (EngagementScorer.Score score : workforceInsightsService.engagementFor(team)) {
            engagement.put(score.employeeId(), score);
        }

        long present = 0;
        long onLeave = 0;
        long notMarked = 0;
        long atRisk = 0;
        double ratingTotal = 0;
        int ratingCount = 0;
        double engagementTotal = 0;
        int engagementCount = 0;
        List<TeamMember> members = new ArrayList<>();

        for (Employee member : team) {
            Attendance record = todayRecords.get(member.getId());
            String state = record == null ? "NOT_MARKED" : record.getStatus();
            if ("PRESENT".equalsIgnoreCase(state)) {
                present++;
            } else if ("ON_LEAVE".equalsIgnoreCase(state)) {
                onLeave++;
            } else if (record == null) {
                notMarked++;
            }

            ScorecardService.Scorecard card = scorecardService.forEmployee(member.getId());
            if (card.averageRating() != null) {
                ratingTotal += card.averageRating();
                ratingCount++;
            }
            AttritionRisk risk = risks.get(member.getId());
            if (risk != null && !"LOW".equals(risk.riskLevel())) {
                atRisk++;
            }
            EngagementScorer.Score score = engagement.get(member.getId());
            if (score != null && score.score() != null) {
                engagementTotal += score.score();
                engagementCount++;
            }

            members.add(new TeamMember(
                    member.getId(),
                    member.getFirstName() + " " + member.getLastName(),
                    member.getJobTitle(), member.getStatus(), state,
                    record == null ? null : record.getCheckIn(),
                    card.averageRating(), card.trend(), card.goalAverageProgress(),
                    score == null ? null : score.score(),
                    score == null ? "UNKNOWN" : score.level(),
                    risk == null ? null : risk.riskScore(),
                    risk == null ? "LOW" : risk.riskLevel()));
        }

        List<PendingLeave> pending = new ArrayList<>();
        for (Employee member : team) {
            for (LeaveRequest request
                    : leaveRepository.findByEmployeeIdOrderByStartDateDesc(member.getId())) {
                if ("PENDING".equalsIgnoreCase(request.getStatus())) {
                    pending.add(new PendingLeave(
                            request.getId(), member.getId(),
                            member.getFirstName() + " " + member.getLastName(),
                            request.getStartDate(), request.getEndDate(),
                            request.getReason()));
                }
            }
        }

        return new Dashboard(
                manager.getDepartment(), team.size(), present, onLeave, notMarked,
                ratingCount == 0 ? null : Math.round(ratingTotal / ratingCount * 10.0) / 10.0,
                engagementCount == 0
                        ? null : Math.round(engagementTotal / engagementCount * 10.0) / 10.0,
                atRisk, members, pending);
    }

    // Managers approve or reject leave for their own team
    @PatchMapping("/leaves/{id}/decision")
    public LeaveRequest decide(
            @PathVariable Long id,
            @RequestParam String status,
            Authentication authentication) {
        Long managerId = currentUser.requireEmployeeId(authentication);

        String decision = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!List.of("APPROVED", "REJECTED").contains(decision)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Status must be APPROVED or REJECTED");
        }
        LeaveRequest request = leaveRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Leave request not found"));
        if (!teamService.isInTeam(managerId, request.getEmployeeId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "This employee is not in your team");
        }
        if (!"PENDING".equals(request.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only pending leave requests can be decided");
        }

        request.setStatus(decision);
        LeaveRequest saved = leaveRepository.save(request);

        String outcome = decision.toLowerCase(Locale.ROOT);
        publisher.notifyEmployee(
                saved.getEmployeeId(), "APPROVAL", "Leave request " + outcome,
                "Your manager " + outcome + " your leave from "
                        + saved.getStartDate() + " to " + saved.getEndDate() + ".");
        return saved;
    }

    @PostMapping("/goals")
    @ResponseStatus(HttpStatus.CREATED)
    public Goal addGoal(@RequestBody GoalRequest request, Authentication authentication) {
        Long managerId = currentUser.requireEmployeeId(authentication);
        requireTeamMember(managerId, request.employeeId());

        String title = request.title() == null ? "" : request.title().trim();
        if (title.isEmpty() || title.length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Title is required (150 characters at most)");
        }
        if (request.description() != null && request.description().length() > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Description can be 500 characters");
        }

        Goal goal = new Goal();
        goal.setEmployeeId(request.employeeId());
        goal.setTitle(title);
        goal.setDescription(request.description());
        goal.setTargetDate(request.targetDate());
        Goal saved = goalRepository.save(goal);
        publisher.notifyEmployee(
                saved.getEmployeeId(), "INFO", "New goal assigned",
                "Your manager assigned a goal: " + saved.getTitle());
        return saved;
    }

    @PostMapping("/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public Performance addReview(
            @RequestBody ReviewRequest request, Authentication authentication) {
        Long managerId = currentUser.requireEmployeeId(authentication);
        requireTeamMember(managerId, request.employeeId());

        if (request.reviewPeriod() == null || request.reviewPeriod().isBlank()
                || request.reviewPeriod().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Review period is required");
        }
        if (request.rating() == null || request.rating() < 1 || request.rating() > 5) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5");
        }
        if ((request.goals() != null && request.goals().length() > 1000)
                || (request.comments() != null && request.comments().length() > 1000)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Goals and comments can be 1000 characters");
        }

        Performance review = new Performance();
        review.setEmployeeId(request.employeeId());
        review.setReviewPeriod(request.reviewPeriod().trim());
        review.setRating(request.rating());
        review.setGoals(request.goals());
        review.setComments(request.comments());
        Performance saved = performanceRepository.save(review);
        publisher.notifyEmployee(
                saved.getEmployeeId(), "INFO", "Performance review added",
                "A review for " + saved.getReviewPeriod() + " was added to your profile.");
        return saved;
    }

    private void requireTeamMember(Long managerId, Long employeeId) {
        if (employeeId == null || !teamService.isInTeam(managerId, employeeId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "This employee is not in your team");
        }
    }
}
