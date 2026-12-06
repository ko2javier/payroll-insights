package com.ko2.payroll.insights;

import com.ko2.payroll.api.InvalidFieldException;
import com.ko2.payroll.api.NotFoundException;
import com.ko2.payroll.country.CountryRepository;
import com.ko2.payroll.employee.JobTitle;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Every figure is computed by PostgreSQL, and each salary is converted to USD before it is aggregated.
// Percentiles use percentile_cont, which interpolates between the two neighbouring salaries.
// A null parameter needs a CAST: PostgreSQL can't tell its type from "IS NULL" alone.
// GROUP BY repeats the expression instead of the alias: "name" would resolve to the country.name column.
@Service
@Transactional(readOnly = true)
public class InsightsService {

    private static final String LOCAL_AND_USD = """
            SELECT %1$s AS name, c.currency,
                   COUNT(*) AS headcount,
                   MIN(e.annual_salary) AS min_salary,
                   MAX(e.annual_salary) AS max_salary,
                   ROUND(AVG(e.annual_salary)) AS average_salary,
                   ROUND(percentile_cont(0.25) WITHIN GROUP (ORDER BY e.annual_salary)) AS p25_salary,
                   ROUND(percentile_cont(0.5)  WITHIN GROUP (ORDER BY e.annual_salary)) AS median_salary,
                   ROUND(percentile_cont(0.75) WITHIN GROUP (ORDER BY e.annual_salary)) AS p75_salary,
                   SUM(e.annual_salary) AS total_payroll,
                   ROUND(MIN(e.annual_salary * c.usd_per_unit)) AS min_salary_usd,
                   ROUND(MAX(e.annual_salary * c.usd_per_unit)) AS max_salary_usd,
                   ROUND(AVG(e.annual_salary * c.usd_per_unit)) AS average_salary_usd,
                   ROUND(percentile_cont(0.25) WITHIN GROUP (ORDER BY e.annual_salary * c.usd_per_unit)) AS p25_salary_usd,
                   ROUND(percentile_cont(0.5)  WITHIN GROUP (ORDER BY e.annual_salary * c.usd_per_unit)) AS median_salary_usd,
                   ROUND(percentile_cont(0.75) WITHIN GROUP (ORDER BY e.annual_salary * c.usd_per_unit)) AS p75_salary_usd,
                   ROUND(SUM(e.annual_salary * c.usd_per_unit)) AS total_payroll_usd
            FROM employee e JOIN country c ON c.code = e.country_code
            WHERE %2$s
            GROUP BY %1$s, c.currency
            ORDER BY %1$s
            """;

    private final JdbcClient jdbc;
    private final CountryRepository countries;

    InsightsService(JdbcClient jdbc, CountryRepository countries) {
        this.jdbc = jdbc;
        this.countries = countries;
    }

    public List<LocalStats> byCountry(String jobTitle) {
        String displayName = jobTitle == null || jobTitle.isBlank() ? null : jobTitle(jobTitle).displayName();
        return jdbc.sql(LOCAL_AND_USD.formatted("e.country_code", "CAST(:jobTitle AS VARCHAR) IS NULL OR e.job_title = :jobTitle"))
                .param("jobTitle", displayName)
                .query(LocalStats.class)
                .list();
    }

    public List<LocalStats> byJobTitleIn(String countryCode) {
        if (!countries.existsById(countryCode)) {
            throw new NotFoundException("no country with code " + countryCode);
        }
        return jdbc.sql(LOCAL_AND_USD.formatted("e.job_title", "e.country_code = :country"))
                .param("country", countryCode)
                .query(LocalStats.class)
                .list();
    }

    public List<UsdStats> byDepartment() {
        return jdbc.sql("""
                        SELECT e.department AS name,
                               COUNT(*) AS headcount,
                               ROUND(MIN(e.annual_salary * c.usd_per_unit)) AS min_salary_usd,
                               ROUND(MAX(e.annual_salary * c.usd_per_unit)) AS max_salary_usd,
                               ROUND(AVG(e.annual_salary * c.usd_per_unit)) AS average_salary_usd,
                               ROUND(percentile_cont(0.25) WITHIN GROUP (ORDER BY e.annual_salary * c.usd_per_unit)) AS p25_salary_usd,
                               ROUND(percentile_cont(0.5)  WITHIN GROUP (ORDER BY e.annual_salary * c.usd_per_unit)) AS median_salary_usd,
                               ROUND(percentile_cont(0.75) WITHIN GROUP (ORDER BY e.annual_salary * c.usd_per_unit)) AS p75_salary_usd,
                               ROUND(SUM(e.annual_salary * c.usd_per_unit)) AS total_payroll_usd
                        FROM employee e JOIN country c ON c.code = e.country_code
                        GROUP BY e.department
                        ORDER BY name
                        """)
                .query(UsdStats.class)
                .list();
    }

    // Without employees AVG, SUM and the median are NULL, which can't go into a long: COALESCE turns them into 0
    public CompanySummary summary() {
        return jdbc.sql("""
                        SELECT COUNT(*) AS headcount,
                               COUNT(DISTINCT e.country_code) AS countries,
                               COALESCE(ROUND(AVG(e.annual_salary * c.usd_per_unit)), 0) AS average_salary_usd,
                               COALESCE(ROUND(percentile_cont(0.5) WITHIN GROUP (ORDER BY e.annual_salary * c.usd_per_unit)), 0) AS median_salary_usd,
                               COALESCE(ROUND(SUM(e.annual_salary * c.usd_per_unit)), 0) AS total_payroll_usd
                        FROM employee e JOIN country c ON c.code = e.country_code
                        """)
                .query(CompanySummary.class)
                .single();
    }

    private static JobTitle jobTitle(String displayName) {
        try {
            return JobTitle.fromDisplayName(displayName);
        } catch (IllegalArgumentException e) {
            throw new InvalidFieldException("jobTitle", "unknown job title: " + displayName);
        }
    }
}
