package com.hr_nexus.security;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import com.hr_nexus.auth.AppUser;
import com.hr_nexus.auth.AppUserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// JWT access and refresh tokens for API clients (the web app uses its
// session cookie). Send "Authorization: Bearer <accessToken>" on API calls.
@RestController
@RequestMapping("/api/auth")
public class TokenController {

    public record TokenRequest(String email, String password) {
    }

    public record RefreshRequest(String refreshToken) {
    }

    private final AuthenticationManager authenticationManager;
    private final AppUserRepository users;
    private final JwtService jwtService;

    public TokenController(
            AuthenticationManager authenticationManager,
            AppUserRepository users,
            JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.users = users;
        this.jwtService = jwtService;
    }

    @PostMapping("/token")
    public ResponseEntity<Map<String, Object>> token(@RequestBody TokenRequest request) {
        if (request.email() == null || request.password() == null) {
            return error(HttpStatus.BAD_REQUEST, "Email and password are required.");
        }
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            AppUser.normalizeEmail(request.email()), request.password()));
        } catch (AuthenticationException ex) {
            return error(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        AppUser user = users.findByEmail(AppUser.normalizeEmail(request.email()))
                .orElseThrow();
        return ResponseEntity.ok(pair(user));
    }

    @PostMapping("/refresh")
    public ResponseEntity<Map<String, Object>> refresh(@RequestBody RefreshRequest request) {
        Optional<JwtService.Claims> claims = jwtService.consumeRefresh(request.refreshToken());
        if (claims.isEmpty()) {
            return error(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired.");
        }
        Optional<AppUser> user = users.findByEmail(claims.get().email());
        if (user.isEmpty() || !user.get().isEnabled()
                || user.get().getSessionVersion() != claims.get().version()) {
            return error(HttpStatus.UNAUTHORIZED, "Refresh token is no longer valid.");
        }
        return ResponseEntity.ok(pair(user.get()));
    }

    @PostMapping("/token/revoke")
    public ResponseEntity<Map<String, Object>> revoke(@RequestBody RefreshRequest request) {
        jwtService.revokeRefresh(request.refreshToken());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "Token revoked.");
        return ResponseEntity.ok(body);
    }

    private Map<String, Object> pair(AppUser user) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accessToken", jwtService.createAccessToken(user));
        body.put("refreshToken", jwtService.createRefreshToken(user));
        body.put("tokenType", "Bearer");
        body.put("expiresIn", jwtService.accessSeconds());
        body.put("role", user.getRole());
        body.put("employeeId", user.getEmployeeId());
        return body;
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
