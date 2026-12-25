package com.hr_nexus.auth;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/** Rules for chosen passwords, and random temporary passwords. */
public final class PasswordRules {

    public static final int MIN_LENGTH = 8;

    // BCrypt only uses the first 72 bytes
    private static final int MAX_BYTES = 72;

    // No 0/O or 1/l/I, because people type these from a note or a message
    private static final String LETTERS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordRules() {
    }

    /** Returns what is wrong with the password, or null when it is fine. */
    public static String problem(String password) {
        if (password == null || password.isBlank()
                || password.length() < MIN_LENGTH) {
            return "The new password needs at least " + MIN_LENGTH + " characters.";
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return "The new password is too long.";
        }
        return null;
    }

    public static String temporary() {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            password.append(LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
        }
        return password.toString();
    }
}
