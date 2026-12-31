package com.hr_nexus.skills;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeSkillRepository extends JpaRepository<EmployeeSkill, Long> {

    List<EmployeeSkill> findByEmployeeIdOrderBySkillNameAsc(Long employeeId);

    void deleteByEmployeeId(Long employeeId);
}
