package com.ko2.payroll.seed;

import com.ko2.payroll.country.Country;
import com.ko2.payroll.employee.Department;
import com.ko2.payroll.employee.Employee;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class EmployeeGeneratorTest {

    // The reference data from the V2 migration
    private static final List<Country> COUNTRIES = List.of(
            new Country("US", "United States", "USD", 1),
            new Country("ES", "Spain", "EUR", 1.1199),
            new Country("DE", "Germany", "EUR", 1.1199),
            new Country("GB", "United Kingdom", "GBP", 1.3375),
            new Country("CN", "China", "CNY", 0.149921),
            new Country("IN", "India", "INR", 0.010533),
            new Country("MX", "Mexico", "MXN", 0.053580));

    private static final long SEED = 42;

    @Test
    void generatesTheRequestedNumberOfEmployees() {
        // Given
        EmployeeGenerator generator = new EmployeeGenerator(new Random(SEED), COUNTRIES);

        // When
        List<Employee> employees = generator.generate(20);

        // Then
        assertThat(employees).hasSize(20);
    }

    @Test
    void sameSeedGeneratesTheSameEmployees() {
        // Given
        EmployeeGenerator firstGenerator = new EmployeeGenerator(new Random(SEED), COUNTRIES);
        EmployeeGenerator secondGenerator = new EmployeeGenerator(new Random(SEED), COUNTRIES);

        // When
        List<Employee> firstRun = firstGenerator.generate(20);
        List<Employee> secondRun = secondGenerator.generate(20);

        // Then
        assertThat(firstRun).usingRecursiveComparison().isEqualTo(secondRun);
    }

    // The weights in docs/decisions/0001-seed-data.md give 11.9% managers
    @Test
    void aboutOneInEightEmployeesIsAManager() {
        // Given
        EmployeeGenerator generator = new EmployeeGenerator(new Random(SEED), COUNTRIES);

        // When
        List<Employee> employees = generator.generate(10_000);

        // Then
        long managers = employees.stream()
                .filter(employee -> employee.jobTitle().displayName().endsWith("Manager"))
                .count();
        assertThat(managers).isBetween(1_000L, 1_400L);
    }

    // Weight 25 of 100 in docs/decisions/0001-seed-data.md
    @Test
    void aboutAQuarterOfEmployeesWorkInTheUnitedStates() {
        // Given
        EmployeeGenerator generator = new EmployeeGenerator(new Random(SEED), COUNTRIES);

        // When
        List<Employee> employees = generator.generate(10_000);

        // Then
        long inTheUnitedStates = employees.stream()
                .filter(employee -> employee.country().code().equals("US"))
                .count();
        assertThat(inTheUnitedStates).isBetween(2_300L, 2_700L);
    }

    // Weight 38 of 100 in docs/decisions/0001-seed-data.md
    @Test
    void engineeringHoldsAboutThirtyEightPercentOfEmployees() {
        // Given
        EmployeeGenerator generator = new EmployeeGenerator(new Random(SEED), COUNTRIES);

        // When
        List<Employee> employees = generator.generate(10_000);

        // Then
        long inEngineering = employees.stream()
                .filter(employee -> employee.department() == Department.ENGINEERING)
                .count();
        assertThat(inEngineering).isBetween(3_600L, 4_000L);
    }

    @Test
    void chineseEmployeesHaveNamesInTheLatinAlphabet() {
        // Given
        EmployeeGenerator generator = new EmployeeGenerator(new Random(SEED), COUNTRIES);

        // When
        List<Employee> employees = generator.generate(1_000);

        // Then
        List<String> chineseNames = employees.stream()
                .filter(employee -> employee.country().code().equals("CN"))
                .map(Employee::fullName)
                .toList();
        assertThat(chineseNames)
                .isNotEmpty()
                .allMatch(name -> name.matches("[A-Za-z ]+"));
    }

    // The dataset is "as of" the date of the exchange rates, so no hire date is in the future
    @Test
    void hireDatesSpreadFrom2012UntilTheDateOfTheExchangeRates() {
        // Given
        EmployeeGenerator generator = new EmployeeGenerator(new Random(SEED), COUNTRIES);

        // When
        List<Employee> employees = generator.generate(1_000);

        // Then
        List<LocalDate> hireDates = employees.stream().map(Employee::hireDate).toList();
        assertThat(hireDates).allMatch(date ->
                !date.isBefore(LocalDate.of(2012, 1, 1)) && !date.isAfter(LocalDate.of(2026, 10, 23)));
        assertThat(hireDates.stream().map(LocalDate::getYear).distinct().toList())
                .containsAll(IntStream.rangeClosed(2012, 2026).boxed().toList());
    }

    @Test
    void namesKeepTheirAccents() {
        // Given
        EmployeeGenerator generator = new EmployeeGenerator(new Random(SEED), COUNTRIES);

        // When
        List<Employee> employees = generator.generate(10_000);

        // Then: José, Müller and Ramírez are written as they are; the search ignores the accents
        assertThat(employees).extracting(Employee::fullName).anyMatch(name -> !name.matches("\\p{ASCII}+"));
    }
}
