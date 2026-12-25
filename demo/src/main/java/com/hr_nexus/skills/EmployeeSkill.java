package com.hr_nexus.skills;

import jakarta.persistence.*;

@Entity
@Table(
    name = "employee_skills",
    uniqueConstraints = @UniqueConstraint(
        columnNames = {"employee_id", "skill_name"}))
public class EmployeeSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "skill_name", nullable = false, length = 60)
    private String skillName;

    // 1 (beginner) to 5 (expert)
    @Column(nullable = false)
    private int level;

    public EmployeeSkill() {}

    public EmployeeSkill(Long employeeId, String skillName, int level) {
        this.employeeId = employeeId;
        this.skillName = skillName;
        this.level = level;
    }

    public Long getId() { return id; }
    public Long getEmployeeId() { return employeeId; }
    public String getSkillName() { return skillName; }
    public int getLevel() { return level; }

    public void setId(Long id) { this.id = id; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public void setSkillName(String skillName) { this.skillName = skillName; }
    public void setLevel(int level) { this.level = level; }
}
