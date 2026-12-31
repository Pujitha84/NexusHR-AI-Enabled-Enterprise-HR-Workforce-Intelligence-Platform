package com.hr_nexus.performance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.hr_nexus.auth.AppUser;
import com.hr_nexus.auth.AppUserRepository;
import com.hr_nexus.auth.CurrentUserService;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;
import com.hr_nexus.notification.NotificationPublisher;
import com.hr_nexus.selfservice.TeamService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

// 360-degree feedback. Reviewers stay anonymous: summaries never show who
// wrote an entry.
@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    public record FeedbackRequest(
            Long subjectEmployeeId, Integer rating, String comments) {
    }

    public record GivenFeedback(
            Long id, Long subjectEmployeeId, String subjectName,
            String relationship, int rating, String comments) {
    }

    public record AnonymousComment(String relationship, int rating, String comments) {
    }

    public record Summary(
            Long employeeId,
            int count,
            Double overallAverage,
            Map<String, Double> averageByRelationship,
            List<AnonymousComment> comments) {
    }

    private final Feedback360Repository repository;
    private final EmployeeRepository employeeRepository;
    private final AppUserRepository appUserRepository;
    private final CurrentUserService currentUser;
    private final TeamService teamService;
    private final NotificationPublisher publisher;

    public FeedbackController(
            Feedback360Repository repository,
            EmployeeRepository employeeRepository,
            AppUserRepository appUserRepository,
            CurrentUserService currentUser,
            TeamService teamService,
            NotificationPublisher publisher) {
        this.repository = repository;
        this.employeeRepository = employeeRepository;
        this.appUserRepository = appUserRepository;
        this.currentUser = currentUser;
        this.teamService = teamService;
        this.publisher = publisher;
    }

    // Give (or update) feedback about a colleague, or a self review
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GivenFeedback give(
            @RequestBody FeedbackRequest request, Authentication authentication) {

        Long reviewerId = currentUser.requireEmployeeId(authentication);

        if (request.subjectEmployeeId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Choose who the feedback is for");
        }
        Employee subject = employeeRepository.findById(request.subjectEmployeeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found"));
        if ("OFFBOARDED".equals(subject.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "This employee has left the company");
        }
        if (request.rating() == null || request.rating() < 1 || request.rating() > 5) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5");
        }
        String comments = request.comments() == null ? "" : request.comments().trim();
        if (comments.length() > 1000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Comments can be 1000 characters");
        }

        String relationship = relationshipOf(reviewerId, subject);

        Feedback360 entry = repository
                .findBySubjectEmployeeIdAndReviewerEmployeeId(subject.getId(), reviewerId)
                .orElseGet(Feedback360::new);
        entry.setSubjectEmployeeId(subject.getId());
        entry.setReviewerEmployeeId(reviewerId);
        entry.setRelationship(relationship);
        entry.setRating(request.rating());
        entry.setComments(comments);
        entry.setCreatedAt(java.time.LocalDateTime.now());
        Feedback360 saved = repository.save(entry);

        if (!"SELF".equals(relationship)) {
            publisher.notifyEmployee(
                    subject.getId(), "INFO", "New 360 feedback",
                    "A colleague shared feedback about you.");
        }
        return toGiven(saved, subject);
    }

    // Feedback the logged-in person has given
    @GetMapping("/given")
    public List<GivenFeedback> given(Authentication authentication) {
        Long reviewerId = currentUser.requireEmployeeId(authentication);
        List<GivenFeedback> result = new ArrayList<>();
        for (Feedback360 entry
                : repository.findByReviewerEmployeeIdOrderByCreatedAtDesc(reviewerId)) {
            Employee subject = employeeRepository
                    .findById(entry.getSubjectEmployeeId()).orElse(null);
            result.add(toGiven(entry, subject));
        }
        return result;
    }

    // Anonymous summary for one employee: HR, their manager, or themselves
    @GetMapping("/summary/{employeeId}")
    public Summary summary(
            @PathVariable Long employeeId, Authentication authentication) {

        AppUser user = currentUser.require(authentication);
        boolean allowed = currentUser.isHr(user)
                || employeeId.equals(user.getEmployeeId())
                || (currentUser.isManager(user) && user.getEmployeeId() != null
                        && teamService.isInTeam(user.getEmployeeId(), employeeId));
        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You cannot view this feedback");
        }
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Employee not found");
        }
        return summarize(employeeId);
    }

    public Summary summarize(Long employeeId) {
        List<Feedback360> entries =
                repository.findBySubjectEmployeeIdOrderByCreatedAtDesc(employeeId);

        Map<String, double[]> totals = new LinkedHashMap<>();
        double all = 0;
        List<AnonymousComment> comments = new ArrayList<>();
        for (Feedback360 entry : entries) {
            double[] t = totals.computeIfAbsent(
                    entry.getRelationship(), key -> new double[2]);
            t[0] += entry.getRating();
            t[1] += 1;
            all += entry.getRating();
            if (entry.getComments() != null && !entry.getComments().isBlank()) {
                comments.add(new AnonymousComment(
                        entry.getRelationship(), entry.getRating(), entry.getComments()));
            }
        }
        Map<String, Double> byRelationship = new LinkedHashMap<>();
        totals.forEach((key, t) ->
                byRelationship.put(key, Math.round(t[0] / t[1] * 10.0) / 10.0));

        Double overall = entries.isEmpty()
                ? null : Math.round(all / entries.size() * 10.0) / 10.0;
        return new Summary(employeeId, entries.size(), overall, byRelationship, comments);
    }

    // The server works out the relationship so it cannot be faked
    private String relationshipOf(Long reviewerId, Employee subject) {
        if (reviewerId.equals(subject.getId())) {
            return "SELF";
        }
        AppUser reviewerAccount = appUserRepository.findByEmployeeId(reviewerId).orElse(null);
        if (reviewerAccount != null && currentUser.isManager(reviewerAccount)
                && teamService.isInTeam(reviewerId, subject.getId())) {
            return "MANAGER";
        }
        AppUser subjectAccount = appUserRepository
                .findByEmployeeId(subject.getId()).orElse(null);
        Employee reviewer = employeeRepository.findById(reviewerId).orElse(null);
        if (subjectAccount != null && currentUser.isManager(subjectAccount)
                && reviewer != null && reviewer.getDepartment() != null
                && reviewer.getDepartment().equalsIgnoreCase(subject.getDepartment())) {
            return "DIRECT_REPORT";
        }
        return "PEER";
    }

    private GivenFeedback toGiven(Feedback360 entry, Employee subject) {
        String name = subject == null
                ? "Employee #" + entry.getSubjectEmployeeId()
                : subject.getFirstName() + " " + subject.getLastName();
        return new GivenFeedback(
                entry.getId(), entry.getSubjectEmployeeId(), name,
                entry.getRelationship(), entry.getRating(), entry.getComments());
    }
}
