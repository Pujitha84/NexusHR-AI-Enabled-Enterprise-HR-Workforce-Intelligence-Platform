package com.hr_nexus.performance;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface Feedback360Repository extends JpaRepository<Feedback360, Long> {

    List<Feedback360> findBySubjectEmployeeIdOrderByCreatedAtDesc(Long subjectEmployeeId);

    List<Feedback360> findByReviewerEmployeeIdOrderByCreatedAtDesc(Long reviewerEmployeeId);

    Optional<Feedback360> findBySubjectEmployeeIdAndReviewerEmployeeId(
            Long subjectEmployeeId, Long reviewerEmployeeId);
}
