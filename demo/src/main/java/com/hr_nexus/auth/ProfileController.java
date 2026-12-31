package com.hr_nexus.auth;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// The logged-in person's own profile: personal details and password change.
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    public record ProfileUpdate(String displayName, String phone, String jobTitle) {
    }

    public record PasswordChange(String currentPassword, String newPassword) {
    }

    private static final Pattern PHONE = Pattern.compile("^[0-9+()\\- ]{0,30}$");

    private final CurrentUserService currentUser;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public ProfileController(
            CurrentUserService currentUser,
            AppUserRepository users,
            PasswordEncoder passwordEncoder) {
        this.currentUser = currentUser;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping
    public Map<String, Object> get(Authentication authentication) {
        return view(currentUser.require(authentication));
    }

    @PutMapping
    public Map<String, Object> update(
            @RequestBody ProfileUpdate request, Authentication authentication) {
        AppUser user = currentUser.require(authentication);

        user.setDisplayName(clean(request.displayName(), 100, "Name"));
        user.setJobTitle(clean(request.jobTitle(), 100, "Job title"));

        String phone = clean(request.phone(), 30, "Phone");
        if (phone != null && !PHONE.matcher(phone).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Phone can only contain digits, spaces, + ( ) and -.");
        }
        user.setPhone(phone);

        return view(users.save(user));
    }

    @PostMapping("/password")
    public Map<String, String> changePassword(
            @RequestBody PasswordChange request, Authentication authentication) {
        AppUser user = currentUser.require(authentication);

        if (request.currentPassword() == null
                || !passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Your current password is not correct.");
        }
        String next = request.newPassword();
        if (next == null || next.length() < 8 || next.length() > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "New password must be 8 to 72 characters.");
        }
        if (next.equals(request.currentPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Choose a password different from the current one.");
        }

        user.setPassword(passwordEncoder.encode(next));
        users.save(user);

        Map<String, String> body = new LinkedHashMap<>();
        body.put("message", "Password changed.");
        return body;
    }

    private Map<String, Object> view(AppUser user) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", user.getEmail());
        body.put("role", user.getRole());
        body.put("employeeId", user.getEmployeeId());
        body.put("displayName", user.getDisplayName());
        body.put("phone", user.getPhone());
        body.put("jobTitle", user.getJobTitle());
        body.put("createdAt", user.getCreatedAt());
        return body;
    }

    private static String clean(String value, int max, String label) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String text = value.trim();
        if (text.length() > max) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    label + " can be " + max + " characters at most.");
        }
        return text;
    }
}