package com.hr_nexus.selfservice;

import java.util.List;
import java.util.Optional;

import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;

import org.springframework.stereotype.Service;

/**
 * A manager's team is every active employee in the same department
 * (other than the manager).
 */
@Service
public class TeamService {

    private final EmployeeRepository employeeRepository;

    public TeamService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    public List<Employee> teamOf(Long managerEmployeeId) {
        Optional<Employee> manager = employeeRepository.findById(managerEmployeeId);
        if (manager.isEmpty() || manager.get().getDepartment() == null) {
            return List.of();
        }
        String department = manager.get().getDepartment();
        return employeeRepository.findAll().stream()
                .filter(e -> !e.getId().equals(managerEmployeeId))
                .filter(e -> department.equalsIgnoreCase(e.getDepartment()))
                .filter(e -> !"OFFBOARDED".equals(e.getStatus()))
                .toList();
    }

    public boolean isInTeam(Long managerEmployeeId, Long employeeId) {
        return teamOf(managerEmployeeId).stream()
                .anyMatch(e -> e.getId().equals(employeeId));
    }
}
