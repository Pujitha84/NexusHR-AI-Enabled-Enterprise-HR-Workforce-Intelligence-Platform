package com.hr_nexus.security;

import java.io.IOException;
import java.util.Optional;

import com.hr_nexus.auth.AppUser;
import com.hr_nexus.auth.AppUserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Checks the account in the database on every API call, so an offboarded
 * person is signed out at once instead of when the session or token expires.
 *
 * A session or token also stops working when its version is older than the
 * account's session_version. The request then continues as "not logged in",
 * which lets the login page work and gives 401 everywhere else.
 *
 * Someone with a temporary password can only reach /api/auth until they
 * choose their own.
 */
public class AccountStatusFilter extends OncePerRequestFilter {

    /** Session attribute (web app) and request attribute (Bearer token). */
    public static final String VERSION = "nexushr.sessionVersion";

    private final AppUserRepository users;

    public AccountStatusFilter(AppUserRepository users) {
        this.users = users;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = RequestPath.of(request);
        return !path.startsWith("/api/") && !path.startsWith("/actuator/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication != null && authentication.isAuthenticated()
                && !(authentication.getPrincipal() instanceof String)) {

            Optional<AppUser> user = users.findByEmail(
                    AppUser.normalizeEmail(authentication.getName()));

            if (user.isEmpty() || !user.get().isEnabled()
                    || isOutdated(request, user.get())) {
                signOut(request);
            } else if (user.get().isMustChangePassword()
                    && !RequestPath.of(request).startsWith("/api/auth/")) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write(
                        "{\"message\":\"Choose your own password first.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isOutdated(HttpServletRequest request, AppUser user) {
        Object version = request.getAttribute(VERSION);
        if (version == null) {
            HttpSession session = request.getSession(false);
            version = session == null ? null : session.getAttribute(VERSION);
        }
        // Null means HTTP Basic, which checks the password on every call
        return version != null && !version.equals(user.getSessionVersion());
    }

    private void signOut(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
