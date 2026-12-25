package com.hr_nexus.audit;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.hr_nexus.security.RequestPath;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Audit trail for sensitive operations: every change (POST, PUT, PATCH,
 * DELETE) under /api, plus reads of payroll and documents, is recorded with
 * who did it, from which IP and whether it succeeded. Request bodies are
 * never stored, so passwords and salaries do not end up in the log.
 */
public class AuditFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AuditFilter.class);

    private final AuditLogRepository repository;

    public AuditFilter(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = RequestPath.of(request);
        if (!path.startsWith("/api/") || path.startsWith("/api/audit")) {
            return true;
        }
        // The live notification stream is not an auditable action
        if (path.startsWith("/api/notifications/me")) {
            return true;
        }
        String method = request.getMethod();
        boolean change = "POST".equals(method) || "PUT".equals(method)
                || "PATCH".equals(method) || "DELETE".equals(method);
        boolean sensitiveRead = "GET".equals(method)
                && (path.startsWith("/api/payroll")
                        || path.startsWith("/api/documents")
                        || path.startsWith("/api/me/payslips"));
        return !(change || sensitiveRead);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        try {
            chain.doFilter(request, response);
        } finally {
            record(request, response.getStatus());
        }
    }

    private void record(HttpServletRequest request, int status) {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            String actor = auth == null || auth.getPrincipal() instanceof String
                    ? "anonymous" : auth.getName();

            AuditLog entry = new AuditLog();
            entry.setActor(limit(actor, 150));
            entry.setMethod(request.getMethod());
            entry.setPath(limit(RequestPath.of(request), 300));
            entry.setStatus(status);
            entry.setIpAddress(limit(request.getRemoteAddr(), 64));
            repository.save(entry);
        } catch (RuntimeException ex) {
            // The audit trail must never break the request itself
            log.warn("Could not write audit entry: {}", ex.getMessage());
        }
    }

    private static String limit(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
