package com.hr_nexus.demo;

import java.io.IOException;

import com.hr_nexus.security.RequestPath;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Refuses every delete made with a public demo login. */
public class DemoGuardFilter extends OncePerRequestFilter {

    private final DemoMode demoMode;

    public DemoGuardFilter(DemoMode demoMode) {
        this.demoMode = demoMode;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !demoMode.isEnabled()
                || !"DELETE".equals(request.getMethod())
                || !RequestPath.of(request).startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && demoMode.isDemoLogin(authentication.getName())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"message\":\"Deleting is switched off in the public demo.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
