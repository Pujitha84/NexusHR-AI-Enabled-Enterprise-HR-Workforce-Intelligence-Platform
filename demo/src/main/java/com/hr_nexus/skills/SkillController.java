package com.hr_nexus.skills;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.hr_nexus.employee.EmployeeRepository;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

// HR manages department skill requirements and each employee's skills.
@RestController
@RequestMapping("/api/skills")
public class SkillController {

    public record SkillInput(String skillName, Integer level) {
    }

    private final SkillRequirementRepository requirementRepository;
    private final EmployeeSkillRepository skillRepository;
    private final EmployeeRepository employeeRepository;

    public SkillController(
            SkillRequirementRepository requirementRepository,
            EmployeeSkillRepository skillRepository,
            EmployeeRepository employeeRepository) {
        this.requirementRepository = requirementRepository;
        this.skillRepository = skillRepository;
        this.employeeRepository = employeeRepository;
    }

    @GetMapping("/requirements")
    public List<SkillRequirement> requirements() {
        return requirementRepository.findAllByOrderByDepartmentAscSkillNameAsc();
    }

    @PostMapping("/requirements")
    @ResponseStatus(HttpStatus.CREATED)
    public SkillRequirement addRequirement(@RequestBody SkillRequirement body) {
        String department = clean(body.getDepartment(), 100, "Department");
        String skill = clean(body.getSkillName(), 60, "Skill name");
        int level = checkLevel(body.getRequiredLevel());
        if (requirementRepository
                .existsByDepartmentIgnoreCaseAndSkillNameIgnoreCase(department, skill)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "That requirement already exists");
        }
        return requirementRepository.save(
                new SkillRequirement(department, skill, level));
    }

    @DeleteMapping("/requirements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRequirement(@PathVariable Long id) {
        if (!requirementRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Requirement not found");
        }
        requirementRepository.deleteById(id);
    }

    @GetMapping("/employee/{employeeId}")
    public List<EmployeeSkill> employeeSkills(@PathVariable Long employeeId) {
        return skillRepository.findByEmployeeIdOrderBySkillNameAsc(employeeId);
    }

    // Replaces the employee's whole skill list
    @PutMapping("/employee/{employeeId}")
    @Transactional
    public List<EmployeeSkill> replaceSkills(
            @PathVariable Long employeeId, @RequestBody List<SkillInput> inputs) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Employee not found");
        }
        return saveSkills(employeeId, inputs, skillRepository);
    }

    /** Shared by HR and the employee self-service endpoint. */
    public static List<EmployeeSkill> saveSkills(
            Long employeeId, List<SkillInput> inputs,
            EmployeeSkillRepository repository) {
        if (inputs == null || inputs.size() > 40) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Send between 0 and 40 skills");
        }
        List<EmployeeSkill> cleaned = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (SkillInput input : inputs) {
            String name = clean(input.skillName(), 60, "Skill name");
            String key = name.toLowerCase(Locale.ROOT);
            if (seen.contains(key)) {
                continue;
            }
            seen.add(key);
            cleaned.add(new EmployeeSkill(
                    employeeId, name, checkLevel(input.level() == null ? 0 : input.level())));
        }
        repository.deleteByEmployeeId(employeeId);
        repository.flush();
        return repository.saveAll(cleaned);
    }

    private static String clean(String value, int max, String label) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty() || text.length() > max) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    label + " is required (" + max + " characters at most)");
        }
        return text;
    }

    private static int checkLevel(int level) {
        if (level < 1 || level > 5) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Level must be between 1 and 5");
        }
        return level;
    }
}
