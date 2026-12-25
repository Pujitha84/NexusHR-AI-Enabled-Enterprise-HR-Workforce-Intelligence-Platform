package com.hr_nexus.payroll;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import com.hr_nexus.employee.EmployeeRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

// Automated payroll: salary structures, monthly run and payslips (HR only).
@RestController
@RequestMapping("/api/payroll")
public class PayrollRunController {

    public record StructureRequest(BigDecimal basicSalary, BigDecimal allowances) {
    }

    private final PayslipService payslipService;
    private final SalaryStructureRepository structureRepository;
    private final EmployeeRepository employeeRepository;

    public PayrollRunController(
            PayslipService payslipService,
            SalaryStructureRepository structureRepository,
            EmployeeRepository employeeRepository) {
        this.payslipService = payslipService;
        this.structureRepository = structureRepository;
        this.employeeRepository = employeeRepository;
    }

    @GetMapping("/structures")
    public List<SalaryStructure> structures() {
        return structureRepository.findAll();
    }

    @PutMapping("/structures/{employeeId}")
    public SalaryStructure saveStructure(
            @PathVariable Long employeeId, @RequestBody StructureRequest request) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found");
        }
        BigDecimal basic = request.basicSalary();
        BigDecimal allowances = request.allowances() == null
                ? BigDecimal.ZERO : request.allowances();
        if (basic == null || basic.signum() <= 0
                || basic.compareTo(new BigDecimal("100000000")) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Basic salary must be greater than zero");
        }
        if (allowances.signum() < 0
                || allowances.compareTo(new BigDecimal("100000000")) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Allowances must be zero or greater");
        }
        SalaryStructure structure = structureRepository.findByEmployeeId(employeeId)
                .orElseGet(SalaryStructure::new);
        structure.setEmployeeId(employeeId);
        structure.setBasicSalary(basic);
        structure.setAllowances(allowances);
        structure.setUpdatedAt(java.time.LocalDateTime.now());
        return structureRepository.save(structure);
    }

    // Example: POST /api/payroll/run?month=2026-10
    @PostMapping("/run")
    public PayslipService.RunSummary run(@RequestParam String month) {
        YearMonth parsed;
        try {
            parsed = YearMonth.parse(month);
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Month must use YYYY-MM format");
        }
        return payslipService.run(parsed);
    }

    @GetMapping("/{id}/payslip")
    public PayslipService.Payslip payslip(@PathVariable Long id) {
        return payslipService.payslip(id);
    }
}
