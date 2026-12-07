# Payroll Insights

A salary management tool for ACME's HR Manager: 10,000 employees in 7 countries, each paid in its own currency. It replaces a spreadsheet with one place to keep salary data correct and to answer, in a couple of clicks, questions like *"what do we pay engineers in Spain compared to Germany?"*

**Live:** [payroll.ko2-oreilly.com](https://payroll.ko2-oreilly.com), log in with **demo / demo** (read only).

[![CI](https://github.com/ko2javier/payroll-insights/actions/workflows/ci.yml/badge.svg)](https://github.com/ko2javier/payroll-insights/actions/workflows/ci.yml)

## Run it

Only Docker is needed: no Java, no Node, no secrets.

```bash
git clone https://github.com/ko2javier/payroll-insights.git
cd payroll-insights
docker compose up --build
```

Open **http://localhost:8095** and log in with **demo / demo**, a read-only account. The first start loads 10,000 reproducible employees (fixed random seed) before the app answers; restarts keep the data.

To edit as well, give the HR manager a password: `HR_MANAGER_PASSWORD=<choose one> docker compose up --build`, then log in as `hr-manager`. Without it there is only the read-only account ([0007 — Login](docs/decisions/0007-session-login.md)).

## What it answers

Everything in the app exists to answer one of these questions ([REQUIREMENTS.md](REQUIREMENTS.md)).

| | Question | In the app | API |
|---|---|---|---|
| Q1 | Min, max and average salary per country | Insights → *By country* | `GET /api/insights/countries` |
| Q2 | The same for a job title within a country | Insights → *Job titles in a country*; and the employee panel, which places each person between the lowest and the highest of their job title in their country | `GET /api/insights/countries/{code}/job-titles` |
| Q3 | The same per department | Insights → *By department* | `GET /api/insights/departments` |
| Q4 | Headcount and total payroll per country and per department | Both tables above, plus the company KPIs | `GET /api/insights/summary` |
| Q5 | One job title compared across countries | Insights → *By country*, choosing a job title | `GET /api/insights/countries?jobTitle=...` |
| Q6 | Who works in a country / department / job title, sorted by salary | Employees: search, filters, sort and pages | `GET /api/employees?search&country&department&jobTitle&sort&page&size` |

Employees are created, edited and removed from the same screen, by the HR manager only: `POST`, `PUT` and `DELETE /api/employees/{id}`. Every salary change is kept with its currency, date and author, and shown in the employee panel: `GET /api/employees/{id}/salary-history` ([0008](docs/decisions/0008-salary-history.md)). Validation errors come back as RFC 9457 problem details with one message per field, shown next to each field in the form.

**Currencies.** Salaries are stored in each country's currency, as whole units. Anything that mixes countries is shown in USD, converted employee by employee *before* aggregating (averaging first and converting later gives wrong results). Inside one country the app shows USD with the local amount underneath. Rates are fixed and stored in the database.

## Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security (session login, roles, CSRF), Spring Data JPA for the employees, `JdbcClient` and plain SQL for the figures, Flyway |
| Database | PostgreSQL 18 ([why](docs/decisions/0005-postgresql.md)) |
| Frontend | Angular 22 (standalone components, signals, zoneless), reactive forms |
| Tests | JUnit 5, AssertJ, MockMvc and Testcontainers (real PostgreSQL); Vitest for Angular |
| Delivery | Docker Compose (nginx serves Angular and forwards `/api/`), GitHub Actions CI/CD: images to ghcr.io and a deploy to a VPS on every green push to `main` |

## Develop without Docker

Requires Java 21 and Node 22.

```bash
# Backend on http://localhost:8080, against a local PostgreSQL (DB_URL, DB_USER, DB_PASSWORD)
cd backend
HR_MANAGER_PASSWORD=<choose one> ./gradlew bootRun

# Frontend on http://localhost:4200
cd frontend
npm ci
npx ng serve
```

`ng serve` forwards `/api/` to the backend (`proxy.conf.json`), so the app and the API share one origin, as behind nginx in Docker. The session cookie and the CSRF token rely on that; there is no CORS.

## Tests

```bash
cd backend && ./gradlew test                 # 133 tests, needs Docker
cd frontend && npx ng test --watch=false     # 93 tests
```

Written test-first: the history shows almost every feature as a `test:` commit in red followed by a `feat:` commit in green. The figures are computed in SQL, so mocking the repository would test nothing: they are tested against a small dataset in a throwaway PostgreSQL container, where the expected numbers can be worked out by hand. The 10,000-row seed is never used in tests.

GitHub Actions runs the backend tests, the frontend tests and the production build on every push; on `main` it then builds both images and deploys them ([CI/CD](docs/deployment.md#cicd)).

## Performance

Measured on the first version, still on SQLite, with the 10,000 employees: every list and summary endpoint answered with a median between 8 and 56 ms, against a target of 300 ms. Filtering, sorting, pagination and grouping all happen in the database, with indexes on the filtered columns. To be measured again on PostgreSQL. Details, query plans and where it would stop scaling: [0004 — Performance](docs/decisions/0004-performance.md).

## Repository

```
backend/       Spring Boot API, Flyway migrations, seed
frontend/      Angular app, nginx.conf, Dockerfile
docs/
  decisions/   why the data, the salary bands, the seed and the performance work the way they do
  deployment.md  running it on a VPS behind a reverse proxy with TLS
REQUIREMENTS.md  goal, the six questions, scope, assumptions, what is out of scope and why
```

## Decisions and limits

- [REQUIREMENTS.md](REQUIREMENTS.md): scope, assumptions, and what was left out on purpose (live exchange rates, payroll and taxes, Excel import), each with the reason.
- [docs/decisions/](docs/decisions/): seed data, salary bands, seed execution, performance, PostgreSQL, accent-insensitive search, login, salary history.
- [docs/deployment.md](docs/deployment.md): deployment, backups, CI and possible improvements, such as continuous deployment.
