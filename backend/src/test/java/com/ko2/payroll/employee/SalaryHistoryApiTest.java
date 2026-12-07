package com.ko2.payroll.employee;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

// Every salary an employee has had, newest first, with who set it. Only salary and currency
// count: renaming someone or changing their job title doesn't add a line.
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "hr-manager", roles = "HR_MANAGER")
@Transactional
class SalaryHistoryApiTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private EntityManager entityManager;

    @Test
    void aNewEmployeeStartsWithTheirStartingSalary() {
        // Given
        String employee = create("ES", 45_000);

        // When
        MvcTestResult response = mvc.get().uri(employee + "/salary-history").exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                [ { "annualSalary": 45000, "currency": "EUR", "changedBy": "hr-manager" } ]
                """);
        assertThat(response).bodyJson().extractingPath("$[0].changedAt").isNotNull();
    }

    @Test
    void aRaiseGoesOnTopOfTheHistory() {
        // Given
        String employee = create("ES", 45_000);

        // When
        update(employee, "Ana Garcia", "ES", 50_000);
        MvcTestResult response = mvc.get().uri(employee + "/salary-history").exchange();

        // Then
        assertThat(response).bodyJson().extractingPath("$[*].annualSalary").asArray().containsExactly(50000, 45000);
    }

    @Test
    void changingAnythingButThePayAddsNothing() {
        // Given
        String employee = create("ES", 45_000);

        // When: a new name, and a move within the euro, same salary
        update(employee, "Ana Garcia Lopez", "DE", 45_000);
        MvcTestResult response = mvc.get().uri(employee + "/salary-history").exchange();

        // Then
        assertThat(response).bodyJson().extractingPath("$[*].annualSalary").asArray().containsExactly(45000);
    }

    @Test
    void theSameAmountInAnotherCurrencyIsAnotherSalary() {
        // Given: 45,000 EUR
        String employee = create("ES", 45_000);

        // When: 45,000 GBP
        update(employee, "Ana Garcia", "GB", 45_000);
        MvcTestResult response = mvc.get().uri(employee + "/salary-history").exchange();

        // Then
        assertThat(response).bodyJson().extractingPath("$[*].currency").asArray().containsExactly("GBP", "EUR");
    }

    @Test
    void anUnknownEmployeeHasNoHistory() {
        // When
        MvcTestResult response = mvc.get().uri("/api/employees/999999/salary-history").exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void removingAnEmployeeRemovesTheirHistory() {
        // Given
        String employee = create("ES", 45_000);
        int id = Integer.parseInt(employee.substring(employee.lastIndexOf('/') + 1));

        // When
        mvc.delete().uri(employee).with(csrf()).exchange();
        // The test's transaction is still open: send Hibernate's pending DELETE before asking with SQL
        entityManager.flush();

        // Then
        assertThat(jdbc.sql("SELECT count(*) FROM salary_change WHERE employee_id = :id")
                .param("id", id).query(Long.class).single()).isZero();
    }

    private String create(String countryCode, long salary) {
        MvcTestResult response = mvc.post().uri("/api/employees")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(employee("Ana Garcia", countryCode, salary))
                .exchange();
        assertThat(response).hasStatus(HttpStatus.CREATED);
        return response.getResponse().getHeader("Location");
    }

    private void update(String employee, String fullName, String countryCode, long salary) {
        MvcTestResult response = mvc.put().uri(employee)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(employee(fullName, countryCode, salary))
                .exchange();
        assertThat(response).hasStatus(HttpStatus.OK);
    }

    private static String employee(String fullName, String countryCode, long salary) {
        return """
                { "fullName": "%s", "email": "ana.garcia@acme.com", "jobTitle": "Software Engineer",
                  "countryCode": "%s", "annualSalary": %d, "hireDate": "2024-01-15" }
                """.formatted(fullName, countryCode, salary);
    }
}
