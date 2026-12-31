package com.hr_nexus.performance;

import java.time.LocalDateTime;

import jakarta.persistence.*;

/** One 360-degree feedback entry: a reviewer's rating of a colleague. */
@Entity
@Table(
    name = "feedback_360",
    uniqueConstraints = @UniqueConstraint(
        columnNames = {"subject_employee_id", "reviewer_employee_id"}))
public class Feedback360 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subject_employee_id", nullable = false)
    private Long subjectEmployeeId;

    @Column(name = "reviewer_employee_id", nullable = false)
    private Long reviewerEmployeeId;

    // SELF, MANAGER, PEER or DIRECT_REPORT (worked out by the server)
    @Column(nullable = false, length = 20)
    private String relationship;

    @Column(nullable = false)
    private int rating;

    @Column(length = 1000)
    private String comments;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Feedback360() {}

    public Long getId() { return id; }
    public Long getSubjectEmployeeId() { return subjectEmployeeId; }
    public Long getReviewerEmployeeId() { return reviewerEmployeeId; }
    public String getRelationship() { return relationship; }
    public int getRating() { return rating; }
    public String getComments() { return comments; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setId(Long id) { this.id = id; }
    public void setSubjectEmployeeId(Long v) { this.subjectEmployeeId = v; }
    public void setReviewerEmployeeId(Long v) { this.reviewerEmployeeId = v; }
    public void setRelationship(String v) { this.relationship = v; }
    public void setRating(int v) { this.rating = v; }
    public void setComments(String v) { this.comments = v; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
