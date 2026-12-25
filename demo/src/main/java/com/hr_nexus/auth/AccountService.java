package com.hr_nexus.auth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.hr_nexus.demo.DemoMode;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Creates and manages logins, and keeps them in step with the employees. */
@Service
public class AccountService {

    // HR logins come from HR_EMAIL and HR_PASSWORD, never from this service,
    // so one HR user cannot take over another one's login
    private static final List<String> ROLES = List.of("EMPLOYEE", "MANAGER");

    private static final Pattern EMAIL =
            Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    public record Login(
            Long id, String email, String role,
            boolean enabled, boolean mustChangePassword) {
    }

    /** One employee and their login (null when there is none yet). */
    public record EmployeeLogin(
            Long employeeId, String name, String email,
            String department, String status, Login login) {
    }

    /** The temporary password is returned once and never stored in clear. */
    public record NewPassword(Login login, String temporaryPassword) {
    }

    private final AppUserRepository users;
    private final EmployeeRepository employees;
    private final PasswordEncoder passwordEncoder;
    private final DemoMode demoMode;

    public AccountService(
            AppUserRepository users,
            EmployeeRepository employees,
            PasswordEncoder passwordEncoder,
            DemoMode demoMode) {
        this.users = users;
        this.employees = employees;
        this.passwordEncoder = passwordEncoder;
        this.demoMode = demoMode;
    }

    public List<EmployeeLogin> list() {
        Map<Long, AppUser> byEmployee = new HashMap<>();
        for (AppUser user : users.findAll()) {
            if (user.getEmployeeId() != null) {
                byEmployee.put(user.getEmployeeId(), user);
            }
        }

        List<EmployeeLogin> rows = new ArrayList<>();
        for (Employee employee : employees.findAll()) {
            AppUser user = byEmployee.get(employee.getId());
            if (user == null && "OFFBOARDED".equals(employee.getStatus())) {
                continue;
            }
            rows.add(new EmployeeLogin(
                    employee.getId(),
                    employee.getFirstName() + " " + employee.getLastName(),
                    employee.getEmail(), employee.getDepartment(),
                    employee.getStatus(), user == null ? null : view(user)));
        }
        rows.sort(Comparator.comparing(
                EmployeeLogin::name, String.CASE_INSENSITIVE_ORDER));
        return rows;
    }

    @Transactional
    public NewPassword create(Long employeeId, String email, String role) {
        Employee employee = employeeId == null ? null
                : employees.findById(employeeId).orElse(null);
        if (employee == null) {
            throw error(HttpStatus.NOT_FOUND, "Employee not found");
        }
        if ("OFFBOARDED".equals(employee.getStatus())) {
            throw error(HttpStatus.CONFLICT, "This employee has been offboarded");
        }

        String address = AppUser.normalizeEmail(
                email == null || email.isBlank() ? employee.getEmail() : email);
        if (address.length() > 150 || !EMAIL.matcher(address).matches()) {
            throw error(HttpStatus.BAD_REQUEST, "Enter a valid email address");
        }
        if (users.findByEmployeeId(employeeId).isPresent()) {
            throw error(HttpStatus.CONFLICT, "This employee already has a login");
        }
        if (users.existsByEmail(address)) {
            throw error(HttpStatus.CONFLICT, "This email is already used by another login");
        }

        AppUser user = new AppUser();
        user.setEmail(address);
        user.setRole(checkRole(role));
        user.setEmployeeId(employeeId);
        return withTemporaryPassword(user);
    }

    /** Changes the role and switches the login on or off. */
    @Transactional
    public Login update(Long id, String role, Boolean enabled) {
        AppUser user = requireManaged(id);

        if (role != null && !checkRole(role).equals(user.getRole())) {
            user.setRole(checkRole(role));
            user.endSessions();
        }
        if (enabled != null && enabled != user.isEnabled()) {
            if (enabled) {
                requireStillEmployed(user);
                user.enable();
            } else {
                user.disable();
            }
        }
        return view(users.save(user));
    }

    @Transactional
    public NewPassword resetPassword(Long id) {
        AppUser user = requireManaged(id);
        user.endSessions();
        return withTemporaryPassword(user);
    }

    /** The person changes their own password. Other sessions are signed out. */
    @Transactional
    public void changePassword(AppUser user, String current, String next) {
        requireNotDemo(user);
        if (current == null
                || !passwordEncoder.matches(current, user.getPassword())) {
            throw error(HttpStatus.BAD_REQUEST, "Your current password is not correct.");
        }
        String problem = PasswordRules.problem(next);
        if (problem != null) {
            throw error(HttpStatus.BAD_REQUEST, problem);
        }
        if (next.equals(current)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Choose a password that is different from the current one.");
        }
        user.setPassword(passwordEncoder.encode(next));
        user.setMustChangePassword(false);
        user.endSessions();
        users.save(user);
    }

    /** Offboarding: switch the login off and end its sessions and tokens. */
    @Transactional
    public void disableForEmployee(Long employeeId) {
        users.findByEmployeeId(employeeId).ifPresent(user -> {
            requireNotDemo(user);
            user.disable();
            users.save(user);
        });
    }

    /** Deleting an employee removes the login too. */
    @Transactional
    public void removeForEmployee(Long employeeId) {
        users.findByEmployeeId(employeeId).ifPresent(users::delete);
    }

    private NewPassword withTemporaryPassword(AppUser user) {
        String password = PasswordRules.temporary();
        user.setPassword(passwordEncoder.encode(password));
        user.setMustChangePassword(true);
        return new NewPassword(view(users.save(user)), password);
    }

    private AppUser requireManaged(Long id) {
        AppUser user = users.findById(id).orElseThrow(() ->
                error(HttpStatus.NOT_FOUND, "Login not found"));
        if (!ROLES.contains(user.getRole())) {
            throw error(HttpStatus.FORBIDDEN,
                    "HR logins are managed with HR_EMAIL and HR_PASSWORD");
        }
        requireNotDemo(user);
        return user;
    }

    private void requireNotDemo(AppUser user) {
        if (demoMode.isDemoLogin(user.getEmail())) {
            throw error(HttpStatus.FORBIDDEN,
                    "This is a shared demo login, so it cannot be changed.");
        }
    }

    private void requireStillEmployed(AppUser user) {
        Employee employee = user.getEmployeeId() == null ? null
                : employees.findById(user.getEmployeeId()).orElse(null);
        if (employee == null || "OFFBOARDED".equals(employee.getStatus())) {
            throw error(HttpStatus.CONFLICT,
                    "Set the employee back to Active before switching the login on");
        }
    }

    private String checkRole(String role) {
        String value = role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
        if (!ROLES.contains(value)) {
            throw error(HttpStatus.BAD_REQUEST, "Role must be EMPLOYEE or MANAGER");
        }
        return value;
    }

    private static Login view(AppUser user) {
        return new Login(user.getId(), user.getEmail(), user.getRole(),
                user.isEnabled(), user.isMustChangePassword());
    }

    private static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
