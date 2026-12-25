package com.hr_nexus.auth;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps logins in step with the employees they belong to. */
@Service
public class AccountService {

    private final AppUserRepository users;

    public AccountService(AppUserRepository users) {
        this.users = users;
    }

    /** Offboarding: switch the login off and end its sessions and tokens. */
    @Transactional
    public void disableForEmployee(Long employeeId) {
        users.findByEmployeeId(employeeId).ifPresent(user -> {
            user.disable();
            users.save(user);
        });
    }

    /** Deleting an employee removes the login too. */
    @Transactional
    public void removeForEmployee(Long employeeId) {
        users.findByEmployeeId(employeeId).ifPresent(users::delete);
    }
}
