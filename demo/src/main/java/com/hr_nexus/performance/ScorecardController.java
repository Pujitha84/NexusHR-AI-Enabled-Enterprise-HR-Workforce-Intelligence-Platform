package com.hr_nexus.performance;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// HR view of any employee's scorecard (ratings trend, goals, 360 feedback).
@RestController
@RequestMapping("/api/performance/scorecard")
public class ScorecardController {

    private final ScorecardService service;

    public ScorecardController(ScorecardService service) {
        this.service = service;
    }

    @GetMapping("/{employeeId}")
    public ScorecardService.Scorecard scorecard(@PathVariable Long employeeId) {
        return service.forEmployee(employeeId);
    }
}
