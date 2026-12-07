-- Every salary an employee has had: the amount, its currency (45,000 EUR and 45,000 GBP are
-- different salaries), when it took effect and who set it. The employee row keeps the current
-- salary for the lists and the figures; this table keeps the past.
CREATE TABLE salary_change (
    id            BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Removing an employee is a hard delete (REQUIREMENTS.md), and their history goes with them
    employee_id   INTEGER      NOT NULL REFERENCES employee (id) ON DELETE CASCADE,
    annual_salary BIGINT       NOT NULL CHECK (annual_salary > 0),
    currency      VARCHAR(3)   NOT NULL CHECK (length(currency) = 3),
    changed_at    TIMESTAMPTZ  NOT NULL,
    changed_by    VARCHAR(50)  NOT NULL
);

-- One employee's history, newest first
CREATE INDEX idx_salary_change_employee ON salary_change (employee_id, changed_at DESC, id DESC);

-- Employees already in the database start their history with today's salary, from their hire date
INSERT INTO salary_change (employee_id, annual_salary, currency, changed_at, changed_by)
SELECT e.id, e.annual_salary, c.currency, e.hire_date::timestamp AT TIME ZONE 'UTC', 'initial load'
FROM employee e
JOIN country c ON c.code = e.country_code;
