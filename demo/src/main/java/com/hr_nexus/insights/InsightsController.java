package com.hr_nexus.insights;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/insights")
public class InsightsController {

    private final InsightsService insightsService;

    public InsightsController(InsightsService insightsService) {
        this.insightsService = insightsService;
    }

    @GetMapping("/overview")
    public InsightsResponse getOverview() {
        return insightsService.getOverview();
    }

    @GetMapping("/attrition")
    public List<AttritionRisk> getAttritionRisks() {
        return insightsService.getAttritionRisks();
    }

    // How often the rules are right on the labelled sample data
    @GetMapping("/attrition/accuracy")
    public AttritionAccuracy.Result getAttritionAccuracy() {
        return AttritionAccuracy.check();
    }
}