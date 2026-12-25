package com.hr_nexus.performance;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "performance_goals")
public class Goal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long employeeId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 500)
    private String description;

    private LocalDate targetDate;

    // 0 to 100
    @Column(nullable = false)
    private int progress = 0;

    // NOT_STARTED, IN_PROGRESS or COMPLETED
    @Column(nullable = false, length = 20)
    private String status = "NOT_STARTED";

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Goal() {}

    public Long getId() { return id; }
    public Long getEmployeeId() { return employeeId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public LocalDate getTargetDate() { return targetDate; }
    public int getProgress() { return progress; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setId(Long id) { this.id = id; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setTargetDate(LocalDate targetDate) { this.targetDate = targetDate; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    /** Sets progress (0-100) and keeps the status in step with it. */
    public void setProgress(int progress) {
        this.progress = Math.max(0, Math.min(100, progress));
        if (this.progress >= 100) {
            this.status = "COMPLETED";
        } else if (this.progress > 0) {
            this.status = "IN_PROGRESS";
        } else {
            this.status = "NOT_STARTED";
        }
    }

    public void setStatus(String status) { this.status = status; }
}
