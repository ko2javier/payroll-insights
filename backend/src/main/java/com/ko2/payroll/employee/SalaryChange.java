package com.ko2.payroll.employee;

import java.time.Instant;

// One line of an employee's salary history, in the currency they were paid in at the time
public record SalaryChange(long annualSalary, String currency, Instant changedAt, String changedBy) {
}
