package com.hr_nexus.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {

    public record ForgotRequest(String email) {}
    public record ResetRequest(String token, String newPassword) {}

    private static final Logger log = LoggerFactory.getLogger(PasswordResetController.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;

    public PasswordResetController(
            AppUserRepository users,
            PasswordResetTokenRepository tokens,
            PasswordEncoder passwordEncoder,
            MailService mailService) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.mailService = mailService;
    }

    // Always gives the same answer, so nobody can find out which emails exist
    @PostMapping("/forgot")
    public Map<String, String> forgot(@RequestBody ForgotRequest request) {
        String email = request.email() == null
                ? "" : request.email().trim().toLowerCase();

        if (!email.isEmpty() && users.findByEmail(email).isPresent()) {
            byte[] bytes = new byte[24];
            RANDOM.nextBytes(bytes);
            String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

            PasswordResetToken token = new PasswordResetToken();
            token.setEmail(email);
            token.setTokenHash(hash(code));
            token.setExpiresAt(LocalDateTime.now().plusMinutes(30));
            tokens.save(token);

            String text = "Hello,\n\n"
                    + "Use this code to reset your NexusHR password:\n\n"
                    + code + "\n\n"
                    + "It expires in 30 minutes and works once. "
                    + "If you did not ask for this, you can ignore this email.\n\n"
                    + "NexusHR";

            if (mailService.isConfigured()) {
                if (!mailService.send(email, "Your NexusHR password reset code", text)) {
                    log.warn("Reset email to {} failed. Check MAIL_USERNAME and MAIL_PASSWORD.", email);
                }
            } else {
                // No mail account set: development fallback, the code is shown in this log
                log.info("[simulated email] Password reset code for {}: {}", email, code);
            }
        }

        Map<String, String> body = new LinkedHashMap<>();
        body.put("message", "If that email has an account, a reset code was sent.");
        return body;
    }

    @PostMapping("/reset")
    public Map<String, String> reset(@RequestBody ResetRequest request) {
        String password = request.newPassword();
        if (password == null || password.length() < 8 || password.length() > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must be 8 to 72 characters.");
        }
        if (request.token() == null || request.token().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Enter the reset code.");
        }

        PasswordResetToken token = tokens.findByTokenHash(hash(request.token().trim()))
                .filter(t -> !t.isUsed() && t.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "The reset code is wrong or has expired."));

        AppUser user = users.findByEmail(token.getEmail())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "The reset code is wrong or has expired."));

        user.setPassword(passwordEncoder.encode(password));
        users.save(user);
        token.setUsed(true);
        tokens.save(token);

        Map<String, String> body = new LinkedHashMap<>();
        body.put("message", "Password changed. You can sign in now.");
        return body;
    }

    private static String hash(String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(
                    digest.digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}