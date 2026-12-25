
package com.hr_nexus.auth;

import java.util.LinkedHashMap;
import java.util.Map;

import com.hr_nexus.security.AccountStatusFilter;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final AppUserRepository appUserRepository;
    private final CurrentUserService currentUserService;
    private final AccountService accountService;

    public AuthController(
            AuthenticationManager authenticationManager,
            AppUserRepository appUserRepository,
            CurrentUserService currentUserService,
            AccountService accountService) {
        this.authenticationManager = authenticationManager;
        this.appUserRepository = appUserRepository;
        this.currentUserService = currentUserService;
        this.accountService = accountService;
    }

    public record LoginRequest(String email, String password) {}

    public record PasswordRequest(String currentPassword, String newPassword) {}

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        // Phones often capitalise the first letter
        String email = AppUser.normalizeEmail(request.email());

        try {
            Authentication authentication =
                    authenticationManager.authenticate(
                            new UsernamePasswordAuthenticationToken(
                                    email, request.password()));

            // Give an existing session a new ID, so an ID that was known
            // before login cannot be used afterwards (session fixation)
            if (httpRequest.getSession(false) != null) {
                httpRequest.changeSessionId();
            }
            HttpSession session = httpRequest.getSession(true);

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            session.setAttribute("SPRING_SECURITY_CONTEXT", context);

            AppUser user = appUserRepository.findByEmail(email)
                    .orElseThrow();
            session.setAttribute(
                    AccountStatusFilter.VERSION, user.getSessionVersion());

            return ResponseEntity.ok(view(user));

        } catch (AuthenticationException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message",
                            "Invalid email or password."));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getPrincipal() instanceof String) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Not logged in."));
        }

        String email = authentication.getName();

        return appUserRepository.findByEmail(email)
                .map(user -> ResponseEntity.ok(view(user)))
                .orElseGet(() -> ResponseEntity.status(
                        HttpStatus.UNAUTHORIZED).body(
                                Map.of("message",
                                        "Account not found.")));
    }

    // Change your own password. This session stays signed in, all others end.
    @PostMapping("/password")
    public ResponseEntity<Map<String, Object>> changePassword(
            @RequestBody PasswordRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {

        AppUser user = currentUserService.require(authentication);
        accountService.changePassword(
                user, request.currentPassword(), request.newPassword());

        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            httpRequest.changeSessionId();
            session.setAttribute(
                    AccountStatusFilter.VERSION, user.getSessionVersion());
        }
        return ResponseEntity.ok(view(user));
    }

    private static Map<String, Object> view(AppUser user) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("email", user.getEmail());
        response.put("role", user.getRole());
        response.put("employeeId", user.getEmployeeId());
        response.put("mustChangePassword", user.isMustChangePassword());
        return response;
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
            HttpServletRequest request) {

        SecurityContextHolder.clearContext();

        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        return ResponseEntity.ok(
                Map.of("message", "Logged out successfully."));
    }
}
