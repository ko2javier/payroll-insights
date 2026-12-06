package com.ko2.payroll.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

// Who may do what. Users come from application-test.properties: demo / demo (VIEWER) and
// hr-manager / hr-secret (HR_MANAGER).
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityApiTest {

    private static final String VALID_EMPLOYEE = """
            { "fullName": "Ana Garcia", "email": "ana.garcia@acme.com", "jobTitle": "HR Manager",
              "countryCode": "ES", "annualSalary": 45000, "hireDate": "2024-01-15" }
            """;

    @Autowired
    private MockMvcTester mvc;

    @Test
    void withoutASessionThereIsNoData() {
        // When
        MvcTestResult response = mvc.get().uri("/api/employees").exchange();

        // Then: 401, not a redirect to a login page the API doesn't have
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void theHealthCheckNeedsNoSession() {
        // When: Docker's health check has no user
        MvcTestResult response = mvc.get().uri("/actuator/health").exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.OK);
    }

    @Test
    void theRightPasswordSaysWhoLoggedInAndWithWhichRole() {
        // When
        MvcTestResult response = login("demo", "demo");

        // Then
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().isStrictlyEqualTo("""
                { "username": "demo", "role": "VIEWER" }
                """);
    }

    @Test
    void aWrongPasswordIsRejected() {
        // When
        MvcTestResult response = login("demo", "not-the-password");

        // Then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loginWithoutTheCsrfTokenIsRejected() {
        // When: a form on another site posting to our login
        MvcTestResult response = mvc.post().uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("username", "demo")
                .param("password", "demo")
                .exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void loggingInGivesANewSessionId() {
        // Given: a session id an attacker could have planted before the login
        MockHttpSession planted = new MockHttpSession();
        String plantedId = planted.getId();

        // When
        MvcTestResult response = mvc.post().uri("/api/auth/login")
                .with(csrf())
                .session(planted)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("username", "demo")
                .param("password", "demo")
                .exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response.getMvcResult().getRequest().getSession(false).getId()).isNotEqualTo(plantedId);
    }

    @Test
    void aViewerReadsEverything() {
        // When
        MvcTestResult employees = mvc.get().uri("/api/employees").with(user("demo").roles("VIEWER")).exchange();
        MvcTestResult insights = mvc.get().uri("/api/insights/summary").with(user("demo").roles("VIEWER")).exchange();

        // Then
        assertThat(employees).hasStatus(HttpStatus.OK);
        assertThat(insights).hasStatus(HttpStatus.OK);
    }

    @Test
    void aViewerCannotAddEmployees() {
        // When
        MvcTestResult response = mvc.post().uri("/api/employees")
                .with(user("demo").roles("VIEWER"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_EMPLOYEE)
                .exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void aViewerIsRefusedBeforeTheBodyIsEvenChecked() {
        // When: an invalid body would be a 400 for the HR manager
        MvcTestResult response = mvc.put().uri("/api/employees/1")
                .with(user("demo").roles("VIEWER"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange();

        // Then: the viewer learns nothing about the validation rules
        assertThat(response).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void aViewerCannotDeleteEmployees() {
        // When
        MvcTestResult response = mvc.delete().uri("/api/employees/1")
                .with(user("demo").roles("VIEWER"))
                .with(csrf())
                .exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void theHrManagerCannotChangeDataWithoutTheCsrfToken() {
        // When: the right session, but the request comes from a page that can't read our cookie
        MvcTestResult response = mvc.post().uri("/api/employees")
                .with(user("hr-manager").roles("HR_MANAGER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_EMPLOYEE)
                .exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void meSaysWhoIsLoggedIn() {
        // When
        MvcTestResult response = mvc.get().uri("/api/auth/me").with(user("demo").roles("VIEWER")).exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().isStrictlyEqualTo("""
                { "username": "demo", "role": "VIEWER" }
                """);
    }

    @Test
    void logoutEndsTheSession() {
        // When
        MvcTestResult response = mvc.post().uri("/api/auth/logout")
                .with(user("demo").roles("VIEWER"))
                .with(csrf())
                .exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.NO_CONTENT);
    }

    private MvcTestResult login(String username, String password) {
        return mvc.post().uri("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("username", username)
                .param("password", password)
                .exchange();
    }
}
