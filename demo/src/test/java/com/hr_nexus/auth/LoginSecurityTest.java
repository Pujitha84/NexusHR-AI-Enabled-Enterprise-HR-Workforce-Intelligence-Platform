package com.hr_nexus.auth;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hr_nexus.employee.Employee;
import com.hr_nexus.employee.EmployeeRepository;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Logins end to end, against the test database. Every test is rolled back. */
@SpringBootTest(properties = "app.rate-limit.login-per-minute=1000")
@AutoConfigureMockMvc
@Transactional
class LoginSecurityTest {

    private static final String HR = "login-test-hr@company.com";
    private static final String STAFF = "login-test-staff@company.com";
    private static final String PASSWORD = "Correct-Horse-1";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AppUserRepository users;
    @Autowired
    private EmployeeRepository employees;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private AccountService accounts;

    private Long employeeId;

    @BeforeEach
    void addPeople() {
        AppUser hr = new AppUser();
        hr.setEmail(HR);
        hr.setPassword(passwordEncoder.encode(PASSWORD));
        hr.setRole("HR");
        users.save(hr);

        Employee employee = new Employee();
        employee.setFirstName("Asha");
        employee.setLastName("Rao");
        employee.setEmail(STAFF);
        employee.setDepartment("Engineering");
        employeeId = employees.save(employee).getId();

        AppUser staff = new AppUser();
        staff.setEmail(STAFF);
        staff.setPassword(passwordEncoder.encode(PASSWORD));
        staff.setRole("EMPLOYEE");
        staff.setEmployeeId(employeeId);
        users.save(staff);
    }

    @Test
    void emailCaseDoesNotMatter() throws Exception {
        login(" Login-Test-HR@Company.com", PASSWORD, 200);
    }

    @Test
    void loginChangesTheSessionId() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String before = session.getId();

        mvc.perform(post("/api/auth/login").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", HR, "password", PASSWORD))))
                .andExpect(status().isOk());

        assertNotEquals(before, session.getId());
    }

    @Test
    void offboardingEndsTheSessionAndBlocksLogin() throws Exception {
        MockHttpSession hr = login(HR, PASSWORD, 200);
        MockHttpSession staff = login(STAFF, PASSWORD, 200);
        mvc.perform(get("/api/auth/me").session(staff)).andExpect(status().isOk());

        mvc.perform(put("/api/employees/" + employeeId + "/status").session(hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "OFFBOARDED"))))
                .andExpect(status().isOk());

        mvc.perform(get("/api/auth/me").session(staff))
                .andExpect(status().isUnauthorized());
        login(STAFF, PASSWORD, 401);
    }

    @Test
    void deletingAnEmployeeRemovesTheLogin() throws Exception {
        MockHttpSession hr = login(HR, PASSWORD, 200);

        mvc.perform(delete("/api/employees/" + employeeId).session(hr))
                .andExpect(status().isNoContent());

        login(STAFF, PASSWORD, 401);
    }

    @Test
    void temporaryPasswordMustBeReplacedFirst() throws Exception {
        Long id = users.findByEmail(STAFF).orElseThrow().getId();
        String temporary = accounts.resetPassword(id).temporaryPassword();
        login(STAFF, PASSWORD, 401);
        MockHttpSession staff = login(STAFF, temporary, 200);
        mvc.perform(get("/api/leaves").session(staff))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/auth/password").session(staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "currentPassword", temporary,
                                "newPassword", "My-Own-Password-2"))))
                .andExpect(status().isOk());

        mvc.perform(get("/api/leaves").session(staff)).andExpect(status().isOk());
        login(STAFF, "My-Own-Password-2", 200);
    }

    @Test
    void onlyHrCanManageLogins() throws Exception {
        mvc.perform(get("/api/accounts").session(login(STAFF, PASSWORD, 200)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/accounts").session(login(HR, PASSWORD, 200)))
                .andExpect(status().isOk());
    }

    @Test
    void missingPayrollRecordIs404() throws Exception {
        mvc.perform(get("/api/payroll/999999999").session(login(HR, PASSWORD, 200)))
                .andExpect(status().isNotFound());
    }

    private MockHttpSession login(String email, String password, int expected)
            throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/api/auth/login").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().is(expected));
        return session;
    }

    private static String json(Object body) throws Exception {
        return new ObjectMapper().writeValueAsString(body);
    }
}
