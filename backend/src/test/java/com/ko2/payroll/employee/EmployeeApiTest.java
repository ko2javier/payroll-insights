package com.ko2.payroll.employee;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.junit.jupiter.params.provider.Arguments.arguments;

// Every test rolls back, so each one starts from the same database
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "HR_MANAGER")
@Transactional
class EmployeeApiTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JsonMapper json;

    @Test
    void addedEmployeeComesBackWithItsDepartmentAndSalaryInUsd() {
        // Given
        String anaGarcia = """
                {
                  "fullName": "Ana Garcia",
                  "email": "ana.garcia@acme.com",
                  "jobTitle": "HR Manager",
                  "countryCode": "ES",
                  "annualSalary": 45000,
                  "hireDate": "2024-01-15"
                }
                """;

        // When
        MvcTestResult response = post(anaGarcia);

        // Then: 45,000 EUR x 1.1199 = 50,395.5 USD, rounded
        assertThat(response).hasStatus(HttpStatus.CREATED);
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                {
                  "fullName": "Ana Garcia",
                  "email": "ana.garcia@acme.com",
                  "jobTitle": "HR Manager",
                  "department": "Human Resources",
                  "countryCode": "ES",
                  "currency": "EUR",
                  "annualSalary": 45000,
                  "annualSalaryUsd": 50396,
                  "hireDate": "2024-01-15"
                }
                """);
        assertThat(response.getResponse().getHeader("Location")).matches("/api/employees/\\d+");
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                arguments("fullName", "", "a blank name"),
                arguments("fullName", "x".repeat(201), "a name longer than 200 characters"),
                arguments("email", "not-an-email", "an invalid email"),
                arguments("jobTitle", null, "a missing job title"),
                arguments("jobTitle", "Astronaut", "a job title outside the catalog"),
                arguments("countryCode", null, "a missing country"),
                arguments("countryCode", "FR", "a country ACME doesn't operate in"),
                arguments("annualSalary", 0, "a salary of zero"),
                arguments("annualSalary", -1000, "a negative salary"),
                arguments("hireDate", LocalDate.now().plusDays(1).toString(), "a hire date in the future"),
                arguments("hireDate", null, "a missing hire date"));
    }

    @ParameterizedTest(name = "{2} is rejected")
    @MethodSource("invalidFields")
    void invalidEmployeeIsRejectedNamingTheFieldThatFails(String field, Object invalidValue, String description) {
        // Given: a valid employee with one invalid field
        Map<String, Object> employee = anaGarcia();
        employee.put(field, invalidValue);

        // When
        MvcTestResult response = post(json.writeValueAsString(employee));

        // Then
        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(response).bodyJson().extractingPath("$.errors." + field).isNotNull();
    }

    @Test
    void errorMessagesAreInEnglishEvenForABrowserInSpanish() {
        // Given
        Map<String, Object> employee = anaGarcia();
        employee.put("annualSalary", 0);

        // When
        MvcTestResult response = mvc.post().uri("/api/employees")
                .with(csrf())
                .header("Accept-Language", "es-ES")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(employee))
                .exchange();

        // Then
        assertThat(response).bodyJson().extractingPath("$.errors.annualSalary")
                .isEqualTo("must be greater than 0");
    }

    @Test
    void emailAlreadyInUseIsRejectedWhateverItsCase() {
        // Given
        post(json.writeValueAsString(anaGarcia()));
        Map<String, Object> sameEmailInCapitals = anaGarcia();
        sameEmailInCapitals.put("email", "ANA.GARCIA@ACME.COM");

        // When
        MvcTestResult response = post(json.writeValueAsString(sameEmailInCapitals));

        // Then
        assertThat(response).hasStatus(HttpStatus.CONFLICT);
        assertThat(response).bodyJson().extractingPath("$.errors.email").isNotNull();
    }

    @Test
    void employeeIsFoundById() {
        // Given
        String location = post(json.writeValueAsString(anaGarcia())).getResponse().getHeader("Location");

        // When
        MvcTestResult response = mvc.get().uri(location).exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().extractingPath("$.fullName").isEqualTo("Ana Garcia");
    }

    // The seed writes names without accents, but the API keeps whatever the HR Manager types
    @Test
    void nameWithAccentsIsReadBackUnchanged() {
        // Given
        Map<String, Object> joseMuller = anaGarcia();
        joseMuller.put("fullName", "José Müller");
        String location = post(json.writeValueAsString(joseMuller)).getResponse().getHeader("Location");

        // When
        MvcTestResult response = mvc.get().uri(location).exchange();

        // Then
        assertThat(response).bodyJson().extractingPath("$.fullName").isEqualTo("José Müller");
    }

    @Test
    void unknownEmployeeIsNotFound() {
        // Given
        int idThatDoesNotExist = 999_999;

        // When
        MvcTestResult response = mvc.get().uri("/api/employees/{id}", idThatDoesNotExist).exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void promotedEmployeeMovesToTheDepartmentOfTheNewJobTitle() {
        // Given
        String location = post(json.writeValueAsString(anaGarcia())).getResponse().getHeader("Location");
        Map<String, Object> promotion = anaGarcia();
        promotion.put("jobTitle", "Finance Manager");
        promotion.put("annualSalary", 52000);

        // When
        MvcTestResult response = put(location, json.writeValueAsString(promotion));

        // Then
        assertThat(response).hasStatus(HttpStatus.OK);
        assertThat(response).bodyJson().isLenientlyEqualTo("""
                {
                  "jobTitle": "Finance Manager",
                  "department": "Finance",
                  "annualSalary": 52000
                }
                """);
    }

    @Test
    void updatingAnUnknownEmployeeIsNotFound() {
        // Given
        String idThatDoesNotExist = "/api/employees/999999";

        // When
        MvcTestResult response = put(idThatDoesNotExist, json.writeValueAsString(anaGarcia()));

        // Then
        assertThat(response).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void updateWithAnInvalidSalaryIsRejected() {
        // Given
        String location = post(json.writeValueAsString(anaGarcia())).getResponse().getHeader("Location");
        Map<String, Object> salaryCut = anaGarcia();
        salaryCut.put("annualSalary", -1);

        // When
        MvcTestResult response = put(location, json.writeValueAsString(salaryCut));

        // Then
        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(response).bodyJson().extractingPath("$.errors.annualSalary").isNotNull();
    }

    @Test
    void updateTakingAnotherEmployeesEmailIsRejected() {
        // Given
        post(json.writeValueAsString(anaGarcia()));
        Map<String, Object> luis = anaGarcia();
        luis.put("fullName", "Luis Perez");
        luis.put("email", "luis.perez@acme.com");
        String luisLocation = post(json.writeValueAsString(luis)).getResponse().getHeader("Location");
        luis.put("email", "Ana.Garcia@acme.com");

        // When
        MvcTestResult response = put(luisLocation, json.writeValueAsString(luis));

        // Then
        assertThat(response).hasStatus(HttpStatus.CONFLICT);
        assertThat(response).bodyJson().extractingPath("$.errors.email").isNotNull();
    }

    @Test
    void deletedEmployeeIsGone() {
        // Given
        String location = post(json.writeValueAsString(anaGarcia())).getResponse().getHeader("Location");

        // When
        MvcTestResult response = mvc.delete().uri(location).with(csrf()).exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(location).exchange()).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void deletingAnUnknownEmployeeIsNotFound() {
        // Given
        String idThatDoesNotExist = "/api/employees/999999";

        // When
        MvcTestResult response = mvc.delete().uri(idThatDoesNotExist).with(csrf()).exchange();

        // Then
        assertThat(response).hasStatus(HttpStatus.NOT_FOUND);
    }

    private static Map<String, Object> anaGarcia() {
        Map<String, Object> employee = new LinkedHashMap<>();
        employee.put("fullName", "Ana Garcia");
        employee.put("email", "ana.garcia@acme.com");
        employee.put("jobTitle", "HR Manager");
        employee.put("countryCode", "ES");
        employee.put("annualSalary", 45000);
        employee.put("hireDate", "2024-01-15");
        return employee;
    }

    private MvcTestResult post(String json) {
        return mvc.post().uri("/api/employees")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    private MvcTestResult put(String uri, String json) {
        return mvc.put().uri(uri)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }
}
