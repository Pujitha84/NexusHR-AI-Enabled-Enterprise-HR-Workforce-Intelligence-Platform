package com.hr_nexus.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.hr_nexus.auth.AppUser;
import com.hr_nexus.auth.AppUserRepository;
import com.hr_nexus.demo.DemoGuardFilter;
import com.hr_nexus.demo.DemoMode;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

class AccountFiltersTest {

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final AccountStatusFilter status = new AccountStatusFilter(users);
    private final AppUser account = new AppUser();
    private boolean reached;

    @BeforeEach
    void logIn() {
        account.setEmail("asha@company.com");
        account.setRole("EMPLOYEE");
        when(users.findByEmail("asha@company.com")).thenReturn(Optional.of(account));
        logInAs("asha@company.com");
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    private static void logInAs(String email) {
        UserDetails details = User.withUsername(email).password("x").roles("EMPLOYEE").build();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        details, null, details.getAuthorities()));
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        return request;
    }

    private int run(Filter filter, MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        reached = false;
        filter.doFilter(request, response, (req, res) -> reached = true);
        return response.getStatus();
    }

    @Test
    void activeAccountPasses() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/leaves");
        request.getSession(true).setAttribute(AccountStatusFilter.VERSION, 0);
        run(status, request);
        assertTrue(reached);
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void disabledAccountIsSignedOut() throws Exception {
        account.disable();
        MockHttpServletRequest request = request("GET", "/api/leaves");
        request.getSession(true);
        run(status, request);
        assertTrue(reached); // continues without a login, so the API answers 401
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNull(request.getSession(false));
    }

    @Test
    void oldSessionAndOldTokenAreSignedOut() throws Exception {
        account.endSessions();
        MockHttpServletRequest session = request("GET", "/api/leaves");
        session.getSession(true).setAttribute(AccountStatusFilter.VERSION, 0);
        run(status, session);
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        logInAs("asha@company.com");
        MockHttpServletRequest token = request("GET", "/api/leaves");
        token.setAttribute(AccountStatusFilter.VERSION, 0);
        run(status, token);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void temporaryPasswordOnlyReachesTheAuthApi() throws Exception {
        account.setMustChangePassword(true);
        assertEquals(403, run(status, request("GET", "/api/leaves")));
        assertEquals(false, reached);
        run(status, request("POST", "/api/auth/password"));
        assertTrue(reached);
    }

    @Test
    void demoLoginsCannotDeleteButOthersCan() throws Exception {
        DemoGuardFilter guard = new DemoGuardFilter(new DemoMode(true));
        logInAs(DemoMode.HR);
        assertEquals(403, run(guard, request("DELETE", "/api/employees/1")));
        assertEquals(false, reached);
        run(guard, request("GET", "/api/employees"));
        assertTrue(reached);

        logInAs("owner@company.com");
        run(guard, request("DELETE", "/api/employees/1"));
        assertTrue(reached);
    }

    @Test
    void refreshAndAccessTokensCarryTheSessionVersion() {
        JwtService jwt = new JwtService("a-test-secret-that-is-32-characters-long", 15, 7);
        account.endSessions();
        assertEquals(1, jwt.parseAccess(jwt.createAccessToken(account)).orElseThrow().version());
        assertEquals(1, jwt.consumeRefresh(jwt.createRefreshToken(account)).orElseThrow().version());
    }
}
