package com.hr_nexus.security;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Simple per-IP rate limiting (fixed one-minute window, kept in memory).
 * Login endpoints get a much lower limit to slow down password guessing.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L;

    private static final class Window {
        long start;
        int count;
    }

    private final int loginLimit;
    private final int apiLimit;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(int loginPerMinute, int apiPerMinute) {
        this.loginLimit = loginPerMinute;
        this.apiLimit = apiPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        String path = request.getRequestURI();
        boolean login = "POST".equals(request.getMethod())
                && (path.equals("/api/auth/login")
                        || path.equals("/api/auth/token")
                        || path.equals("/api/auth/refresh")
                        || path.equals("/api/auth/forgot")
                        || path.equals("/api/auth/reset"));

        String bucket = (login ? "login:" : "api:") + request.getRemoteAddr();
        int limit = login ? loginLimit : apiLimit;

        if (!allow(bucket, limit)) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"message\":\"Too many requests. Please wait a minute and try again.\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    boolean allow(String bucket, int limit) {
        long now = System.currentTimeMillis();
        if (windows.size() > 20_000) {
            windows.entrySet().removeIf(e -> now - e.getValue().start > WINDOW_MS);
        }
        Window window = windows.computeIfAbsent(bucket, key -> new Window());
        synchronized (window) {
            if (now - window.start > WINDOW_MS) {
                window.start = now;
                window.count = 0;
            }
            window.count++;
            return window.count <= limit;
        }
    }
}