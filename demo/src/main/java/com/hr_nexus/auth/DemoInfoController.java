package com.hr_nexus.auth;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.hr_nexus.demo.DemoMode;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Public hint for the login page of a demo deployment. It only lists
// credentials when DEMO_DATA=true (never on a real deployment).
@RestController
@RequestMapping("/api/auth")
public class DemoInfoController {

    private final boolean demo;
    private final String password;

    public DemoInfoController(
            @Value("${DEMO_DATA:false}") boolean demo,
            @Value("${DEMO_PASSWORD:Demo@2026}") String password) {
        this.demo = demo;
        this.password = password;
    }

    @GetMapping("/demo")
    public Map<String, Object> info() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("enabled", demo);
        if (!demo) {
            return body;
        }
        body.put("accounts", List.of(
                account("HR", "HR administrator", DemoMode.HR),
                account("MANAGER", "Engineering manager", DemoMode.MANAGER),
                account("EMPLOYEE", "Software engineer", DemoMode.EMPLOYEE)));
        return body;
    }

    private Map<String, String> account(String role, String label, String email) {
        Map<String, String> account = new LinkedHashMap<>();
        account.put("role", role);
        account.put("label", label);
        account.put("email", email);
        account.put("password", password);
        return account;
    }
}
