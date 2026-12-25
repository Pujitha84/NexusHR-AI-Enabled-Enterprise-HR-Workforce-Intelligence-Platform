package com.hr_nexus.selfservice;

import java.util.List;

import com.hr_nexus.auth.CurrentUserService;
import com.hr_nexus.performance.Goal;
import com.hr_nexus.performance.GoalRepository;
import com.hr_nexus.performance.Performance;
import com.hr_nexus.performance.PerformanceRepository;
import com.hr_nexus.performance.ScorecardService;
import com.hr_nexus.skills.EmployeeSkill;
import com.hr_nexus.skills.EmployeeSkillRepository;
import com.hr_nexus.skills.SkillController;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

// Self-service for employees and managers: scorecard, goals, reviews, skills.
@RestController
@RequestMapping("/api/me")
public class MeWorkController {

    public record ProgressUpdate(Integer progress) {
    }

    private final CurrentUserService currentUser;
    private final ScorecardService scorecardService;
    private final GoalRepository goalRepository;
    private final PerformanceRepository performanceRepository;
    private final EmployeeSkillRepository skillRepository;

    public MeWorkController(
            CurrentUserService currentUser,
            ScorecardService scorecardService,
            GoalRepository goalRepository,
            PerformanceRepository performanceRepository,
            EmployeeSkillRepository skillRepository) {
        this.currentUser = currentUser;
        this.scorecardService = scorecardService;
        this.goalRepository = goalRepository;
        this.performanceRepository = performanceRepository;
        this.skillRepository = skillRepository;
    }

    @GetMapping("/scorecard")
    public ScorecardService.Scorecard scorecard(Authentication authentication) {
        return scorecardService.forEmployee(currentUser.requireEmployeeId(authentication));
    }

    @GetMapping("/reviews")
    public List<Performance> reviews(Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);
        return performanceRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId);
    }

    @GetMapping("/goals")
    public List<Goal> goals(Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);
        return goalRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId);
    }

    // Employees can only change the progress of their own goals
    @PatchMapping("/goals/{id}")
    public Goal updateProgress(
            @PathVariable Long id,
            @RequestBody ProgressUpdate update,
            Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);
        Goal goal = goalRepository.findById(id)
                .filter(g -> g.getEmployeeId().equals(employeeId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Goal not found"));
        if (update.progress() == null || update.progress() < 0 || update.progress() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Progress must be between 0 and 100");
        }
        goal.setProgress(update.progress());
        return goalRepository.save(goal);
    }

    @GetMapping("/skills")
    public List<EmployeeSkill> skills(Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);
        return skillRepository.findByEmployeeIdOrderBySkillNameAsc(employeeId);
    }

    @PutMapping("/skills")
    @Transactional
    public List<EmployeeSkill> saveSkills(
            @RequestBody List<SkillController.SkillInput> inputs,
            Authentication authentication) {
        Long employeeId = currentUser.requireEmployeeId(authentication);
        return SkillController.saveSkills(employeeId, inputs, skillRepository);
    }
}
