# Payroll Insights

Salary management and pay analytics for a company of **10,000 employees in 7 countries**, each paid in its own currency. It replaces a spreadsheet with one place to keep salary data correct and to answer, in a couple of clicks, questions like *"what do we pay engineers in Spain compared to Germany?"*

**▶ Live demo: [payroll.ko2-oreilly.com](https://payroll.ko2-oreilly.com)** · log in with **demo / demo** (read-only account)

[![CI/CD](https://github.com/ko2javier/payroll-insights/actions/workflows/ci.yml/badge.svg)](https://github.com/ko2javier/payroll-insights/actions/workflows/ci.yml)

**Java 21 · Spring Boot 4 · Spring Security · PostgreSQL 18 · Flyway · Angular 22 · Testcontainers · Docker · GitHub Actions**

## Highlights

- **In production with CI/CD.** Every push to `main` runs the tests, builds two Docker images, publishes them to GitHub Container Registry and deploys them to a Linux VPS, then checks that the API answers. Nothing is built on the server.
- **Analytics in SQL, not in Java.** Min, max, average, **median and 25th/75th percentiles** (`percentile_cont`) per country, department and job title, in local currency and in USD. Each salary is converted *before* aggregating: averaging first and converting later gives wrong results.
- **Security done as in production.** Session login with an `HttpOnly`, `Secure`, `SameSite=Strict` cookie, CSRF protection kept on, a new session id at login, role-based access (`@PreAuthorize`), BCrypt passwords and a rate limit on the login. [Why a session and not a JWT](docs/decisions/0007-session-login.md).
- **Salary history.** Every change is kept with its currency, date and author, written in the same transaction as the change.
- **Search that ignores accents**, as you type: "jose perez" finds "José Pérez", through an ICU collation in PostgreSQL.
- **Test-first, against a real database.** The backend tests run against PostgreSQL in Docker (Testcontainers), not an in-memory substitute; the security tests check the real HTTP cookies. The history shows most features as a `test:` commit in red followed by a `feat:` commit in green.
- **Every decision written down**, with the options and the reason: [docs/decisions/](docs/decisions/).

## What it does

Each screen answers a question from [REQUIREMENTS.md](REQUIREMENTS.md).

| Question | In the app | API |
|---|---|---|
| What is the salary range in each country? | Insights → *By country* | `GET /api/insights/countries` |
| What does each job title pay inside one country? | Insights → *Job titles in a country*, and the employee panel | `GET /api/insights/countries/{code}/job-titles` |
| And per department? | Insights → *By department* | `GET /api/insights/departments` |
| Headcount and total payroll, for the whole company too | KPI cards and table totals | `GET /api/insights/summary` |
| How does one job title compare across countries? | Insights → *By country*, choosing a job title | `GET /api/insights/countries?jobTitle=...` |
| Who works where, sorted by salary? | Employees: search, filters, sorting, pages | `GET /api/employees?search&country&department&jobTitle&sort&page&size` |
| How has someone's pay changed? | Employee panel → *Salary history* | `GET /api/employees/{id}/salary-history` |

The HR manager adds, edits and removes employees (`POST`, `PUT`, `DELETE /api/employees/{id}`); the demo account can only read, and the server refuses its changes even if the screen is bypassed. Validation errors come back as RFC 9457 problem details, one message per field.

## Architecture

```
browser ──HTTPS──▶ nginx on the VPS (TLS, login rate limit)
                     └──▶ nginx container: Angular files, and /api/ forwarded
                            └──▶ Spring Boot (no public port) ──▶ PostgreSQL 18
```

The app and the API share one origin, so there is no CORS: the session cookie and the CSRF token rely on it. In development, `ng serve` does the same with a proxy.

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security, Spring Data JPA for the employees, `JdbcClient` and plain SQL for the figures, Flyway migrations |
| Database | PostgreSQL 18 ([why it replaced SQLite](docs/decisions/0005-postgresql.md)) |
| Frontend | Angular 22: standalone components, signals, zoneless, reactive forms |
| Tests | JUnit 5, AssertJ, MockMvc, Testcontainers; Vitest for Angular |
| Delivery | Docker, GitHub Actions, GitHub Container Registry, a Linux VPS with nginx and Let's Encrypt ([CI/CD](docs/deployment.md#cicd)) |

## Engineering decisions

| | Decision |
|---|---|
| [0001](docs/decisions/0001-seed-data.md), [0002](docs/decisions/0002-salary-bands.md), [0003](docs/decisions/0003-seed-execution.md) | A reproducible data set: 10,000 employees with believable salary bands per country and job title |
| [0004](docs/decisions/0004-performance.md) | What keeps the endpoints fast: everything computed in the database, indexes on the filters |
| [0005](docs/decisions/0005-postgresql.md) | From SQLite to PostgreSQL, and what SQLite had been letting through |
| [0006](docs/decisions/0006-accent-insensitive-search.md) | Accent-insensitive search: an ICU collation instead of a normalised column or `unaccent()` |
| [0007](docs/decisions/0007-session-login.md) | A server session instead of a JWT, and how each protection is tested |
| [0008](docs/decisions/0008-salary-history.md) | Salary history: what counts as a new salary, and its limits |

## Tests

```bash
cd backend && ./gradlew test                 # 134 tests, needs Docker
cd frontend && npx ng test --watch=false     # 93 tests
```

The figures are computed in SQL, so mocking the repository would test nothing: they are tested against a small data set in a throwaway PostgreSQL container, where every expected number is worked out by hand in the test. The 10,000-row seed is never used in tests.

## Run it locally

Only Docker is needed.

```bash
git clone https://github.com/ko2javier/payroll-insights.git
cd payroll-insights
docker compose up --build
```

Open **http://localhost:8095** and log in with **demo / demo**. The first start loads the 10,000 employees. To edit as well, start it with a password for the HR manager, `HR_MANAGER_PASSWORD=<choose one> docker compose up --build`, and log in as `hr-manager`.

Developing without Docker (Java 21, Node 22, a local PostgreSQL) and deploying to a server: [docs/deployment.md](docs/deployment.md).

## Limits and next steps

- **Performance on PostgreSQL is not measured yet.** On the first version (SQLite, 10,000 employees) every endpoint answered with a median of 8–56 ms against a 300 ms target ([0004](docs/decisions/0004-performance.md)). Next: the same measurement on PostgreSQL, and at one million employees.
- Exchange rates are fixed, and there are no payroll taxes or Excel import: left out on purpose, each with its reason in [REQUIREMENTS.md](REQUIREMENTS.md).
- Removing an employee removes their history too; a real HR system would keep it ([0008](docs/decisions/0008-salary-history.md)).
