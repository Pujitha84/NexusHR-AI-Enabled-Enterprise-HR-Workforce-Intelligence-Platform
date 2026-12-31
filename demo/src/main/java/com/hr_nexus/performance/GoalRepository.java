package com.hr_nexus.performance;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GoalRepository extends JpaRepository<Goal, Long> {

    List<Goal> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

    List<Goal> findAllByOrderByCreatedAtDesc();
}
