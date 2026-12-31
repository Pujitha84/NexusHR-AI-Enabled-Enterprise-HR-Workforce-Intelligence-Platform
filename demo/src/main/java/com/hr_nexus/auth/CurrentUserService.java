package com.hr_nexus.auth;

import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Looks up the logged-in account (session or Bearer token) in one place. */
@Component
public class CurrentUserService {

    private final AppUserRepository users;

    public CurrentUserService(AppUserRepository users) {
        this.users = users;
    }

    public AppUser require(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getPrincipal() instanceof String) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Login required");
        }
        return users.findByEmail(authentication.getName().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Account not found"));
    }

    public boolean isHr(AppUser user) {
        return "HR".equalsIgnoreCase(user.getRole());
    }

    public boolean isManager(AppUser user) {
        return "MANAGER".equalsIgnoreCase(user.getRole());
    }

    /** The employee record linked to this account, or 403 if there is none. */
    public Long requireEmployeeId(Authentication authentication) {
        AppUser user = require(authentication);
        if (user.getEmployeeId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This account is not linked to an employee");
        }
        return user.getEmployeeId();
    }
}
