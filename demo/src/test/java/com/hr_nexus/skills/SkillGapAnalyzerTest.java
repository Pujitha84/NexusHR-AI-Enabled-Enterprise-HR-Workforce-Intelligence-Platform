package com.hr_nexus.skills;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class SkillGapAnalyzerTest {

    private final List<SkillRequirement> requirements = List.of(
            new SkillRequirement("Engineering", "Java", 4),
            new SkillRequirement("Engineering", "Docker", 3),
            new SkillRequirement("Finance", "Excel", 4));

    @Test
    void findsGapsAndTreatsMissingSkillAsZero() {
        List<EmployeeSkill> skills = List.of(new EmployeeSkill(1L, "java", 2));

        SkillGapAnalyzer.EmployeeGap gap = SkillGapAnalyzer.analyze(
                1L, "Priya", "Engineering", "Engineer", skills, requirements);

        assertEquals(2, gap.skillsBelowRequired());
        assertEquals(5, gap.totalGap());                 // Java 4-2 plus Docker 3-0
        assertEquals("Docker", gap.gaps().get(0).skill()); // biggest gap first
        assertEquals(2, gap.suggestedTraining().size());
    }

    @Test
    void noGapWhenSkillsMeetRequirements() {
        List<EmployeeSkill> skills = List.of(
                new EmployeeSkill(2L, "Java", 5), new EmployeeSkill(2L, "Docker", 3));

        SkillGapAnalyzer.EmployeeGap gap = SkillGapAnalyzer.analyze(
                2L, "Rohan", "Engineering", "Engineer", skills, requirements);

        assertTrue(gap.gaps().isEmpty());
        assertEquals(0, gap.totalGap());
    }

    @Test
    void ignoresRequirementsOfOtherDepartments() {
        SkillGapAnalyzer.EmployeeGap gap = SkillGapAnalyzer.analyze(
                3L, "Meera", "Finance", "Manager", List.of(), requirements);

        assertEquals(1, gap.gaps().size());
        assertEquals("Excel", gap.gaps().get(0).skill());
    }
}
