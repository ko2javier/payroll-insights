package com.ko2.payroll.insights;

// Figures for a group inside one country: in its currency and in USD
public record LocalStats(
        String name,
        String currency,
        long headcount,
        long minSalary,
        long maxSalary,
        long averageSalary,
        long p25Salary,
        long medianSalary,
        long p75Salary,
        long totalPayroll,
        long minSalaryUsd,
        long maxSalaryUsd,
        long averageSalaryUsd,
        long p25SalaryUsd,
        long medianSalaryUsd,
        long p75SalaryUsd,
        long totalPayrollUsd) {
}
