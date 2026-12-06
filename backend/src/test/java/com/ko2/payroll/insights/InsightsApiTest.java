package com.ko2.payroll.insights;

import com.ko2.payroll.country.CountryRepository;
import com.ko2.payroll.employee.Employee;
import com.ko2.payroll.employee.EmployeeRepository;
import com.ko2.payroll.employee.JobTitle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static com.ko2.payroll.employee.JobTitle.HR_MANAGER;
import static com.ko2.payroll.employee.JobTitle.SOFTWARE_ENGINEER;
import static org.assertj.core.api.Assertions.assertThat;

// Six employees whose figures can be worked out by hand. Rates: EUR 1.1199, INR 0.010533 USD.
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "HR_MANAGER")
@Transactional
class InsightsApiTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private EmployeeRepository employees;

    @Autowired
    private CountryRepository countries;

    @BeforeEach
    void sixEmployeesInThreeCountries() {
        save("Ana Garcia", SOFTWARE_ENGINEER, "ES", 40_000);      // 44,796 USD
        save("Bea Lopez", SOFTWARE_ENGINEER, "ES", 52_000);       // 58,234.8 USD
        save("Carlos Ruiz", HR_MANAGER, "ES", 60_000);            // 67,194 USD
        save("John Smith", SOFTWARE_ENGINEER, "US", 100_000);
        save("Mary Jones", HR_MANAGER, "US", 80_000);
        save("Ravi Kumar", SOFTWARE_ENGINEER, "IN", 3_000_000);   // 31,599 USD
    }

    @Test
    void eachCountryShowsItsFiguresInLocalCurrencyAndInUsd() {
        // Given
        String perCountry = "/api/insights/countries";

        // When
        MvcTestResult response = mvc.get().uri(perCountry).exchange();

        // Then: Spain pays 152,000 EUR to three people, 170,224.8 USD.
        // Percentiles interpolate between neighbours (percentile_cont): position p × (n − 1), counted from 0.
        // Spain's 40,000 / 52,000 / 60,000 EUR: P25 halfway from the 1st to the 2nd, P75 halfway from the 2nd to the 3rd.
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                [
                  { "name": "ES", "currency": "EUR", "headcount": 3,
                    "minSalary": 40000, "maxSalary": 60000, "averageSalary": 50667, "totalPayroll": 152000,
                    "minSalaryUsd": 44796, "maxSalaryUsd": 67194, "averageSalaryUsd": 56742, "totalPayrollUsd": 170225,
                    "p25Salary": 46000, "medianSalary": 52000, "p75Salary": 56000,
                    "p25SalaryUsd": 51515, "medianSalaryUsd": 58235, "p75SalaryUsd": 62714 },
                  { "name": "IN", "currency": "INR", "headcount": 1,
                    "minSalary": 3000000, "maxSalary": 3000000, "averageSalary": 3000000, "totalPayroll": 3000000,
                    "minSalaryUsd": 31599, "maxSalaryUsd": 31599, "averageSalaryUsd": 31599, "totalPayrollUsd": 31599,
                    "p25Salary": 3000000, "medianSalary": 3000000, "p75Salary": 3000000,
                    "p25SalaryUsd": 31599, "medianSalaryUsd": 31599, "p75SalaryUsd": 31599 },
                  { "name": "US", "currency": "USD", "headcount": 2,
                    "minSalary": 80000, "maxSalary": 100000, "averageSalary": 90000, "totalPayroll": 180000,
                    "minSalaryUsd": 80000, "maxSalaryUsd": 100000, "averageSalaryUsd": 90000, "totalPayrollUsd": 180000,
                    "p25Salary": 85000, "medianSalary": 90000, "p75Salary": 95000,
                    "p25SalaryUsd": 85000, "medianSalaryUsd": 90000, "p75SalaryUsd": 95000 }
                ]
                """);
    }

    @Test
    void jobTitlesWithinOneCountryShowTheirOwnFigures() {
        // Given
        String jobTitlesInSpain = "/api/insights/countries/ES/job-titles";

        // When
        MvcTestResult response = mvc.get().uri(jobTitlesInSpain).exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                [
                  { "name": "HR Manager", "currency": "EUR", "headcount": 1,
                    "minSalary": 60000, "maxSalary": 60000, "averageSalary": 60000, "totalPayroll": 60000,
                    "minSalaryUsd": 67194, "maxSalaryUsd": 67194, "averageSalaryUsd": 67194, "totalPayrollUsd": 67194,
                    "p25Salary": 60000, "medianSalary": 60000, "p75Salary": 60000,
                    "p25SalaryUsd": 67194, "medianSalaryUsd": 67194, "p75SalaryUsd": 67194 },
                  { "name": "Software Engineer", "currency": "EUR", "headcount": 2,
                    "minSalary": 40000, "maxSalary": 52000, "averageSalary": 46000, "totalPayroll": 92000,
                    "minSalaryUsd": 44796, "maxSalaryUsd": 58235, "averageSalaryUsd": 51515, "totalPayrollUsd": 103031,
                    "p25Salary": 43000, "medianSalary": 46000, "p75Salary": 49000,
                    "p25SalaryUsd": 48156, "medianSalaryUsd": 51515, "p75SalaryUsd": 54875 }
                ]
                """);
    }

    @Test
    void departmentsMixCountriesSoTheirFiguresAreInUsd() {
        // Given
        String perDepartment = "/api/insights/departments";

        // When
        MvcTestResult response = mvc.get().uri(perDepartment).exchange();

        // Then: Engineering is 44,796 + 58,234.8 + 100,000 + 31,599 = 234,629.8 USD.
        // Human Resources' P25 and P75 land exactly on .5 (70,395.5 and 76,798.5): the last bit of
        // floating-point noise decides which way they round, so they are left out on purpose.
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                [
                  { "name": "Engineering", "headcount": 4,
                    "minSalaryUsd": 31599, "maxSalaryUsd": 100000, "averageSalaryUsd": 58657, "totalPayrollUsd": 234630,
                    "p25SalaryUsd": 41497, "medianSalaryUsd": 51515, "p75SalaryUsd": 68676 },
                  { "name": "Human Resources", "headcount": 2,
                    "minSalaryUsd": 67194, "maxSalaryUsd": 80000, "averageSalaryUsd": 73597, "totalPayrollUsd": 147194,
                    "medianSalaryUsd": 73597 }
                ]
                """);
    }

    @Test
    void sameJobTitleIsComparedAcrossCountries() {
        // Given
        String softwareEngineers = "/api/insights/countries?jobTitle=Software Engineer";

        // When
        MvcTestResult response = mvc.get().uri(softwareEngineers).exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                [
                  { "name": "ES", "headcount": 2, "averageSalary": 46000, "averageSalaryUsd": 51515 },
                  { "name": "IN", "headcount": 1, "averageSalary": 3000000, "averageSalaryUsd": 31599 },
                  { "name": "US", "headcount": 1, "averageSalary": 100000, "averageSalaryUsd": 100000 }
                ]
                """);
    }

    @Test
    void unknownJobTitleIsRejected() {
        // Given
        String astronauts = "/api/insights/countries?jobTitle=Astronaut";

        // When
        MvcTestResult response = mvc.get().uri(astronauts).exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(response).bodyJson().extractingPath("$.errors.jobTitle").isNotNull();
    }

    @Test
    void unknownCountryIsNotFound() {
        // Given
        String france = "/api/insights/countries/FR/job-titles";

        // When
        MvcTestResult response = mvc.get().uri(france).exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void summaryGivesTheWholeCompanyInUsd() {
        // Given
        String summary = "/api/insights/summary";

        // When
        MvcTestResult response = mvc.get().uri(summary).exchange();

        // Then: 170,224.8 (Spain) + 31,599 (India) + 180,000 (US) = 381,823.8 USD for six people.
        // The median of six is halfway between the 3rd and 4th: (58,234.8 + 67,194) / 2 = 62,714.4
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().isStrictlyEqualTo("""
                { "headcount": 6, "countries": 3, "averageSalaryUsd": 63637, "medianSalaryUsd": 62714, "totalPayrollUsd": 381824 }
                """);
    }

    private void save(String fullName, JobTitle jobTitle, String countryCode, long annualSalary) {
        String email = fullName.toLowerCase().replace(' ', '.') + "@acme.com";
        employees.save(new Employee(fullName, email, jobTitle,
                countries.findById(countryCode).orElseThrow(), annualSalary, LocalDate.of(2024, 1, 15)));
    }
}
