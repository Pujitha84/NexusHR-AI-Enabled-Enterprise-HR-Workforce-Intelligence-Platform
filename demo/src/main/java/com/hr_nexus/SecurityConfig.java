package com.hr_nexus;

import com.hr_nexus.audit.AuditFilter;
import com.hr_nexus.audit.AuditLogRepository;
import com.hr_nexus.auth.AppUserRepository;
import com.hr_nexus.auth.CustomUserDetailsService;
import com.hr_nexus.demo.DemoGuardFilter;
import com.hr_nexus.demo.DemoMode;
import com.hr_nexus.security.AccountStatusFilter;
import com.hr_nexus.security.JwtAuthFilter;
import com.hr_nexus.security.JwtService;
import com.hr_nexus.security.RateLimitFilter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.ExceptionTranslationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
public class SecurityConfig {

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            CustomUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditLogRepository auditLogRepository,
            AppUserRepository appUserRepository,
            DemoMode demoMode,
            @Value("${app.rate-limit.login-per-minute:10}") int loginPerMinute,
            @Value("${app.rate-limit.api-per-minute:600}") int apiPerMinute)
            throws Exception {

        http
            .csrf(csrf -> csrf.disable())
            // Do not open a session just to remember a refused API call
            .requestCache(cache -> cache.disable())
            .userDetailsService(userDetailsService)
            .authorizeHttpRequests(auth -> auth
    .requestMatchers("/api/auth/login", "/api/auth/token", "/api/auth/refresh",
            "/api/auth/token/revoke", "/api/auth/demo").permitAll()
    .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
    .requestMatchers("/actuator/**").hasRole("HR")
    .requestMatchers(org.springframework.http.HttpMethod.OPTIONS, "/**").permitAll()
    .requestMatchers("/api/employees/**").hasRole("HR")
    .requestMatchers("/api/accounts/**").hasRole("HR")
    .requestMatchers("/api/leaves/**").hasAnyRole("HR", "EMPLOYEE", "MANAGER")
    .requestMatchers("/api/attendance/**").hasRole("HR")
    .requestMatchers("/api/payroll/**").hasRole("HR")
    .requestMatchers("/api/ops/**").hasRole("HR")
    .requestMatchers("/api/insights/**").hasRole("HR")
    .requestMatchers("/api/documents/**").hasRole("HR")
    .requestMatchers("/api/workflows/**").hasRole("HR")
    .requestMatchers("/api/goals/**").hasRole("HR")
    .requestMatchers("/api/skills/**").hasRole("HR")
    .requestMatchers("/api/audit/**").hasRole("HR")
    .requestMatchers("/api/performance/**").hasRole("HR")
    .requestMatchers("/api/manager/**").hasRole("MANAGER")
    .requestMatchers("/api/me/**").hasAnyRole("EMPLOYEE", "MANAGER")
    .requestMatchers("/api/notifications/me/**").authenticated()
    .requestMatchers("/api/notifications/**").hasRole("HR")
    .requestMatchers("/api/**").authenticated()
    .anyRequest().permitAll()
)
            .httpBasic(basic -> basic.authenticationEntryPoint(
                    // 401 without the WWW-Authenticate header, so browsers
                    // do not open their own login pop-up over the React app
                    (request, response, exception) ->
                            response.sendError(HttpStatus.UNAUTHORIZED.value())))
            .formLogin(form -> form.disable())
            .headers(headers -> headers
                    .referrerPolicy(referrer -> referrer.policy(
                            ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                    .contentSecurityPolicy(csp -> csp.policyDirectives(
                            "default-src 'self'; img-src 'self' data:; "
                                    + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
                                    + "font-src 'self' https://fonts.gstatic.com data:; "
                                    + "script-src 'self'; frame-ancestors 'none'; "
                                    + "base-uri 'self'; form-action 'self'")))
            // Order: rate limit -> Bearer token -> account check -> demo guard -> audit trail
            .addFilterBefore(
                    new RateLimitFilter(loginPerMinute, apiPerMinute),
                    BasicAuthenticationFilter.class)
            .addFilterBefore(new JwtAuthFilter(jwtService), BasicAuthenticationFilter.class)
            .addFilterAfter(
                    new AccountStatusFilter(appUserRepository),
                    BasicAuthenticationFilter.class)
            .addFilterAfter(new DemoGuardFilter(demoMode), AccountStatusFilter.class)
            .addFilterBefore(
                    new AuditFilter(auditLogRepository), ExceptionTranslationFilter.class);

        return http.build();
    }
}
