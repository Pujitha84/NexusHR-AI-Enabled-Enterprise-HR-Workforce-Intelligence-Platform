package com.hr_nexus.skills;

import jakarta.persistence.*;

/** A skill level that every employee in a department is expected to have. */
@Entity
@Table(
    name = "skill_requirements",
    uniqueConstraints = @UniqueConstraint(
        columnNames = {"department", "skill_name"}))
public class SkillRequirement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String department;

    @Column(name = "skill_name", nullable = false, length = 60)
    private String skillName;

    @Column(nullable = false)
    private int requiredLevel;

    public SkillRequirement() {}

    public SkillRequirement(String department, String skillName, int requiredLevel) {
        this.department = department;
        this.skillName = skillName;
        this.requiredLevel = requiredLevel;
    }

    public Long getId() { return id; }
    public String getDepartment() { return department; }
    public String getSkillName() { return skillName; }
    public int getRequiredLevel() { return requiredLevel; }

    public void setId(Long id) { this.id = id; }
    public void setDepartment(String department) { this.department = department; }
    public void setSkillName(String skillName) { this.skillName = skillName; }
    public void setRequiredLevel(int requiredLevel) { this.requiredLevel = requiredLevel; }
}
