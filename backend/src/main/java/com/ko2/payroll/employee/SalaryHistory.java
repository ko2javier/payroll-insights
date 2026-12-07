package com.ko2.payroll.employee;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.List;

// The past salaries of each employee (V5). Written in the same transaction as the change it records,
// so a salary can't change without leaving its line, nor the line exist without the change.
@Component
public class SalaryHistory {

    private final JdbcClient jdbc;

    SalaryHistory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void record(Employee employee, String changedBy) {
        jdbc.sql("""
                        INSERT INTO salary_change (employee_id, annual_salary, currency, changed_at, changed_by)
                        VALUES (:employee, :salary, :currency, now(), :changedBy)
                        """)
                .param("employee", employee.id())
                .param("salary", employee.annualSalary())
                .param("currency", employee.country().currency())
                .param("changedBy", changedBy)
                .update();
    }

    // For the seed: every employee without a history starts it with their salary, on their hire date
    public void recordStartingSalaries() {
        jdbc.sql("""
                        INSERT INTO salary_change (employee_id, annual_salary, currency, changed_at, changed_by)
                        SELECT e.id, e.annual_salary, c.currency, e.hire_date::timestamp AT TIME ZONE 'UTC', 'initial load'
                        FROM employee e
                        JOIN country c ON c.code = e.country_code
                        WHERE NOT EXISTS (SELECT 1 FROM salary_change s WHERE s.employee_id = e.id)
                        """)
                .update();
    }

    // Two changes in one transaction share now(): the id breaks the tie, newest last inserted
    List<SalaryChange> of(int employeeId) {
        return jdbc.sql("""
                        SELECT annual_salary, currency, changed_at, changed_by
                        FROM salary_change
                        WHERE employee_id = :employee
                        ORDER BY changed_at DESC, id DESC
                        """)
                .param("employee", employeeId)
                .query(SalaryChange.class)
                .list();
    }
}
