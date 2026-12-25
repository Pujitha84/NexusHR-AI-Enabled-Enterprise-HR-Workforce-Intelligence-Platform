package com.hr_nexus.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.hr_nexus.demo.DemoMode;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class AccountServiceTest {

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final EmployeeRepository employees = mock(EmployeeRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final AccountService service = new AccountService(
            users, employees, encoder, new DemoMode(true));
    private final Employee employee = new Employee();

    @BeforeEach
    void setUp() {
        employee.setId(1L);
        employee.setEmail("Asha@Company.com");
        when(employees.findById(1L)).thenReturn(Optional.of(employee));
        when(users.findByEmployeeId(any())).thenReturn(Optional.empty());
        when(users.save(any(AppUser.class))).thenAnswer(call -> call.getArgument(0));
    }

    private AppUser existing(String email, String role) {
        AppUser user = new AppUser();
        user.setId(5L);
        user.setEmail(email);
        user.setRole(role);
        user.setEmployeeId(1L);
        user.setPassword(encoder.encode("Old-Password-1"));
        when(users.findById(5L)).thenReturn(Optional.of(user));
        when(users.findByEmployeeId(1L)).thenReturn(Optional.of(user));
        return user;
    }

    private static int statusOf(Runnable action) {
        return assertThrows(ResponseStatusException.class, action::run)
                .getStatusCode().value();
    }

    @Test
    void newLoginUsesTheEmployeeEmailAndATemporaryPassword() {
        AccountService.NewPassword created = service.create(1L, null, "manager");

        assertEquals("asha@company.com", created.login().email());
        assertEquals("MANAGER", created.login().role());
        assertTrue(created.login().mustChangePassword());
        assertEquals(12, created.temporaryPassword().length());
    }

    @Test
    void badRequestsAreRefused() {
        assertEquals(404, statusOf(() -> service.create(9L, null, "EMPLOYEE")));
        assertEquals(400, statusOf(() -> service.create(1L, "not-an-email", "EMPLOYEE")));
        assertEquals(400, statusOf(() -> service.create(1L, null, "HR")));
        existing("asha@company.com", "EMPLOYEE");
        assertEquals(409, statusOf(() -> service.create(1L, null, "EMPLOYEE")));
    }

    @Test
    void hrLoginsCannotBeTakenOver() {
        existing("boss@company.com", "HR");
        assertEquals(403, statusOf(() -> service.resetPassword(5L)));
        assertEquals(403, statusOf(() -> service.update(5L, "EMPLOYEE", false)));
    }

    @Test
    void offboardedLoginStaysOffUntilTheEmployeeIsBack() {
        AppUser user = existing("asha@company.com", "EMPLOYEE");
        service.disableForEmployee(1L);
        assertFalse(user.isEnabled());
        assertEquals(1, user.getSessionVersion());

        employee.setStatus("OFFBOARDED");
        assertEquals(409, statusOf(() -> service.update(5L, null, true)));
        employee.setStatus("ACTIVE");
        assertTrue(service.update(5L, null, true).enabled());
    }

    @Test
    void changingThePasswordEndsOtherSessions() {
        AppUser user = existing("asha@company.com", "EMPLOYEE");
        user.setMustChangePassword(true);

        assertEquals(400, statusOf(() -> service.changePassword(user, "wrong", "New-Password-2")));
        assertEquals(400, statusOf(() -> service.changePassword(user, "Old-Password-1", "short")));
        assertEquals(400, statusOf(() ->
                service.changePassword(user, "Old-Password-1", "Old-Password-1")));
        assertEquals(0, user.getSessionVersion());

        service.changePassword(user, "Old-Password-1", "New-Password-2");
        assertTrue(encoder.matches("New-Password-2", user.getPassword()));
        assertFalse(user.isMustChangePassword());
        assertEquals(1, user.getSessionVersion());
    }

    @Test
    void sharedDemoLoginsCannotBeChanged() {
        AppUser demo = existing(DemoMode.EMPLOYEE, "EMPLOYEE");
        assertEquals(403, statusOf(() -> service.resetPassword(5L)));
        assertEquals(403, statusOf(() -> service.disableForEmployee(1L)));
        assertEquals(403, statusOf(() ->
                service.changePassword(demo, "Old-Password-1", "New-Password-2")));
        assertTrue(demo.isEnabled());
    }
}
