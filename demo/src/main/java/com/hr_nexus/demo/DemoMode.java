package com.hr_nexus.demo;

import java.util.List;

import com.hr_nexus.auth.AppUser;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The public demo logins. Anyone can use them, so in demo mode they cannot
 * delete data, and nobody can change the logins themselves. Your own HR login
 * (HR_EMAIL) is not affected.
 */
@Component
public class DemoMode {

    public static final String HR = "hr@nexushr.demo";
    public static final String MANAGER = "manager@nexushr.demo";
    public static final String EMPLOYEE = "employee@nexushr.demo";
    public static final List<String> LOGINS = List.of(HR, MANAGER, EMPLOYEE);

    private final boolean enabled;

    public DemoMode(@Value("${DEMO_DATA:false}") boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isDemoLogin(String email) {
        return enabled && LOGINS.contains(AppUser.normalizeEmail(email));
    }
}
