package com.hr_nexus.skills;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Skill gap analysis: compares each employee's skill levels with the levels
 * required for their department. A skill the employee has not recorded
 * counts as level 0.
 */
public final class SkillGapAnalyzer {

    private SkillGapAnalyzer() {
    }

    public record Gap(String skill, int required, int actual, int gap) {
    }

    public record EmployeeGap(
            Long employeeId,
            String employeeName,
            String department,
            String jobTitle,
            int totalGap,
            int skillsBelowRequired,
            List<Gap> gaps,
            List<String> suggestedTraining) {
    }

    public static EmployeeGap analyze(
            Long employeeId, String name, String department, String jobTitle,
            List<EmployeeSkill> skills, List<SkillRequirement> requirements) {

        List<Gap> gaps = new ArrayList<>();
        int total = 0;

        for (SkillRequirement requirement : requirements) {
            if (department == null
                    || !department.equalsIgnoreCase(requirement.getDepartment())) {
                continue;
            }
            int actual = 0;
            for (EmployeeSkill skill : skills) {
                if (skill.getSkillName() != null
                        && skill.getSkillName().trim().toLowerCase(Locale.ROOT).equals(
                                requirement.getSkillName().trim().toLowerCase(Locale.ROOT))) {
                    actual = skill.getLevel();
                    break;
                }
            }
            int gap = requirement.getRequiredLevel() - actual;
            if (gap > 0) {
                gaps.add(new Gap(
                        requirement.getSkillName(),
                        requirement.getRequiredLevel(), actual, gap));
                total += gap;
            }
        }

        gaps.sort(Comparator.comparingInt(Gap::gap).reversed());

        List<String> training = new ArrayList<>();
        for (Gap gap : gaps) {
            training.add(gap.actual() == 0
                    ? "Start learning " + gap.skill() + " (target level "
                            + gap.required() + ")"
                    : "Upskill " + gap.skill() + " from level " + gap.actual()
                            + " to " + gap.required());
        }

        return new EmployeeGap(
                employeeId, name, department, jobTitle,
                total, gaps.size(), gaps, training);
    }
}
