package com.hr_nexus.performance;

import java.time.LocalDate;
import java.util.List;

import com.hr_nexus.employee.EmployeeRepository;
import com.hr_nexus.notification.NotificationPublisher;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

// HR sets and edits goals for any employee. Employees update their own
// progress through /api/me/goals, managers set goals for their team.
@RestController
@RequestMapping("/api/goals")
public class GoalController {

    private final GoalRepository repository;
    private final EmployeeRepository employeeRepository;
    private final NotificationPublisher publisher;

    public GoalController(
            GoalRepository repository,
            EmployeeRepository employeeRepository,
            NotificationPublisher publisher) {
        this.repository = repository;
        this.employeeRepository = employeeRepository;
        this.publisher = publisher;
    }

    @GetMapping
    public List<Goal> list(@RequestParam(required = false) Long employeeId) {
        return employeeId == null
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByEmployeeIdOrderByCreatedAtDesc(employeeId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Goal create(@RequestBody Goal goal) {
        validate(goal);
        goal.setId(null);
        goal.setProgress(Math.max(0, Math.min(100, goal.getProgress())));
        Goal saved = repository.save(goal);
        publisher.notifyEmployee(
                saved.getEmployeeId(), "INFO", "New goal assigned",
                "Goal: " + saved.getTitle());
        return saved;
    }

    @PutMapping("/{id}")
    public Goal update(@PathVariable Long id, @RequestBody Goal goal) {
        Goal existing = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Goal not found"));
        validate(goal);
        existing.setTitle(goal.getTitle().trim());
        existing.setDescription(goal.getDescription());
        existing.setTargetDate(goal.getTargetDate());
        existing.setProgress(goal.getProgress());
        return repository.save(existing);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        if (!repository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal not found");
        }
        repository.deleteById(id);
    }

    private void validate(Goal goal) {
        if (goal.getEmployeeId() == null
                || !employeeRepository.existsById(goal.getEmployeeId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Employee does not exist");
        }
        if (goal.getTitle() == null || goal.getTitle().isBlank()
                || goal.getTitle().length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Title is required (150 characters at most)");
        }
        if (goal.getDescription() != null && goal.getDescription().length() > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Description can be 500 characters");
        }
        if (goal.getTargetDate() != null
                && goal.getTargetDate().isBefore(LocalDate.now().minusYears(1))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Target date is too far in the past");
        }
    }
}
