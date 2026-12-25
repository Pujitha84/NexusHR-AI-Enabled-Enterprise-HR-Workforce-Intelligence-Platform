package com.hr_nexus.auth;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// Employee and manager logins, managed by HR (see SecurityConfig).
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    public record CreateRequest(Long employeeId, String email, String role) {
    }

    public record UpdateRequest(String role, Boolean enabled) {
    }

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public List<AccountService.EmployeeLogin> list() {
        return accountService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountService.NewPassword create(@RequestBody CreateRequest request) {
        return accountService.create(
                request.employeeId(), request.email(), request.role());
    }

    @PutMapping("/{id}")
    public AccountService.Login update(
            @PathVariable Long id, @RequestBody UpdateRequest request) {
        return accountService.update(id, request.role(), request.enabled());
    }

    @PostMapping("/{id}/reset-password")
    public AccountService.NewPassword resetPassword(@PathVariable Long id) {
        return accountService.resetPassword(id);
    }
}
