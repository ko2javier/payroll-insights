package com.ko2.payroll.seed;

import com.ko2.payroll.employee.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.assertj.core.api.Assertions.assertThat;

// Its own database container, so the seeded employees don't leak into other tests
@SpringBootTest(properties = {
        "seed.employees=25",
        "spring.datasource.url=jdbc:tc:postgresql:18.7:///seeder?TC_DAEMON=true"
})
class EmployeeSeederTest {

    @Autowired
    private EmployeeRepository employees;

    @Autowired
    private EmployeeSeeder seeder;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void eachSeededEmployeeStartsTheirSalaryHistoryOnTheDayTheyWereHired() {
        // Given: the 25 employees seeded when the application started

        // When
        long withoutAStart = jdbc.sql("""
                        SELECT count(*) FROM employee e
                        WHERE NOT EXISTS (SELECT 1 FROM salary_change s
                                          WHERE s.employee_id = e.id
                                            AND s.annual_salary = e.annual_salary
                                            AND s.changed_at = e.hire_date::timestamp AT TIME ZONE 'UTC')
                        """)
                .query(Long.class).single();

        // Then
        assertThat(jdbc.sql("SELECT count(*) FROM salary_change").query(Long.class).single()).isEqualTo(25);
        assertThat(withoutAStart).isZero();
    }

    @Test
    void seedsTheConfiguredNumberOfEmployeesWhenTheTableIsEmpty() {
        // Given: an empty database and seed.employees=25

        // When: the application starts

        // Then
        assertThat(employees.count()).isEqualTo(25);
    }

    @Test
    void leavesTheEmployeesAloneWhenTheTableIsNotEmpty() {
        // Given: the 25 employees seeded when the application started

        // When: the seeder runs again, as it would after a restart
        seeder.run(new DefaultApplicationArguments());

        // Then
        assertThat(employees.count()).isEqualTo(25);
    }
}
