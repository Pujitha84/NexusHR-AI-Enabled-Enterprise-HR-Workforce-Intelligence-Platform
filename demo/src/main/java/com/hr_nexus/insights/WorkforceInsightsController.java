package com.hr_nexus.insights;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Extra HR-only insights: engagement, skill gaps and dashboard statistics.
@RestController
@RequestMapping("/api/insights")
public class WorkforceInsightsController {

    private final WorkforceInsightsService service;

    public WorkforceInsightsController(WorkforceInsightsService service) {
        this.service = service;
    }

    @GetMapping("/engagement")
    public WorkforceInsightsService.EngagementReport engagement() {
        return service.engagementReport();
    }

    @GetMapping("/skill-gaps")
    public WorkforceInsightsService.SkillGapReport skillGaps() {
        return service.skillGapReport();
    }

    @GetMapping("/workforce")
    public WorkforceInsightsService.WorkforceStats workforce() {
        return service.workforceStats();
    }
}
