package com.hr_nexus.skills;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillRequirementRepository extends JpaRepository<SkillRequirement, Long> {

    List<SkillRequirement> findAllByOrderByDepartmentAscSkillNameAsc();

    boolean existsByDepartmentIgnoreCaseAndSkillNameIgnoreCase(
            String department, String skillName);
}
