# 0008 — Salary history

**Date:** 2026-12-07
**Status:** accepted
**Replaces:** "Salary history / audit log" in *Out of scope*

## Context

Until now an edit overwrote the salary: the app knew what each person earns, not what they used to
earn, nor who changed it. Both are the first questions in a pay review.

## Decision

- **A table of salaries, not of edits.** `salary_change` (`V5`) holds every salary an employee has
  had: amount, **currency**, when, and who set it. `employee.annual_salary` stays the current one,
  so the lists and the figures don't change.
- **What counts as a new salary:** a new amount, or the same amount in another currency (45,000 EUR
  and 45,000 GBP are not the same pay). A new name, job title, or a move within the euro adds nothing.
- **Who:** the user of the session (0007). The seed and `V5` start every existing employee with their
  salary on their hire date, marked `initial load`.
- **Written by the service, in the same transaction as the change.** A salary can't change without
  its line, nor the line exist without the change. A database trigger would do the same, but it
  would not know the user of the session, and it would hide the rule from anyone reading the Java.
- **Newest first**, ordered by time and then by id: two changes in one transaction share `now()`.
- **On screen:** the employee panel lists each salary with the change from the one before (+4.6%).
  Two currencies are not compared: a rate would mix the raise with the exchange. The panel says
  "New currency" instead.
- **Removing an employee removes their history** (`ON DELETE CASCADE`), consistent with the hard
  delete in [REQUIREMENTS.md](../../REQUIREMENTS.md).

## How it was checked

- API tests: the starting salary, a raise on top, a change that is not a new salary, the same
  amount in another currency, 404 for an unknown employee, the history gone with the employee.
- On the local stack with the 10,000 employees: `V5` filled the history of the existing employees
  in 0.17 s; a raise from the edit form showed in the panel as +4.6%; the cascade, inside a
  transaction rolled back afterwards.

## Limits

- A real HR system keeps the history of people who have left, at least for legal retention
  periods. That means a soft delete (an end date) instead of `DELETE`, a different decision about
  the whole employee lifecycle, not just this table.
- Dates are when the change was saved, not when it takes effect. Back-dated or future raises would
  need an `effective_from` column.
