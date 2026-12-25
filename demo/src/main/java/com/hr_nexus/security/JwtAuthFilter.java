package com.hr_nexus.security;

import java.io.IOException;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Accepts "Authorization: Bearer <access token>" for API clients. Requests
 * without a Bearer header (the web app with its session cookie, or HTTP
 * Basic) pass through untouched.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)
                && SecurityContextHolder.getContext().getAuthentication() == null) {

            Optional<JwtService.Claims> claims =
                    jwtService.parseAccess(header.substring(7).trim());

            if (claims.isPresent()) {
                UserDetails details = User.withUsername(claims.get().email())
                        .password("")
                        .roles(claims.get().role())
                        .build();
                request.setAttribute(
                        AccountStatusFilter.VERSION, claims.get().version());
                SecurityContextHolder.getContext().setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                                details, null, details.getAuthorities()));
            }
        }
        chain.doFilter(request, response);
    }
}
