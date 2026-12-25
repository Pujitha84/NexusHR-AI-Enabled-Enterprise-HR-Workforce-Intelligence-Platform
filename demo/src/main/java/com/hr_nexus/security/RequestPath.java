package com.hr_nexus.security;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The decoded request path. getRequestURI() is not decoded, so a filter that
 * compares it could be skipped by writing /api as /%61pi.
 */
public final class RequestPath {

    private RequestPath() {
    }

    public static String of(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        String pathInfo = request.getPathInfo();
        return (servletPath == null ? "" : servletPath)
                + (pathInfo == null ? "" : pathInfo);
    }
}
