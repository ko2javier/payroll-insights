# 0005 — From SQLite to PostgreSQL

**Date:** 2026-12-06
**Status:** accepted
**Replaces:** the SQLite choice in [REQUIREMENTS.md](../../REQUIREMENTS.md) (*Assumptions*)

## Context

SQLite was enough for the first version: one user, 10,000 rows, a single file in a Docker volume.
The next features need what it does not have:

- **Median and percentiles.** SQLite has no built-in function for them; PostgreSQL has
  `percentile_cont`.
- **Accent-insensitive search.** SQLite's `lower()` only handles ASCII; PostgreSQL has
  ICU collations.
- **Logins and more than one writer.** SQLite allows one writer at a time, which is why the
  connection pool was set to 1.
- **Real data volumes.** Measuring the queries with a million employees only makes sense on the
  database a real deployment would use.

## Decision

PostgreSQL 18, the same version in tests, locally and on the server.

- **The schema is rewritten in `V1`, not migrated in a `V3`.** No database with real data ever ran
  this schema, so there is nothing to carry over.
- **Types the database enforces.** `VARCHAR` with the same limits as the request validation,
  `DATE` for the hire date, `DOUBLE PRECISION` for the rate, and an identity column for the id.
- **Unique email whatever the case**: a unique index on `lower(email)`, in place of SQLite's
  `COLLATE NOCASE`.
- **Connection pool of 5** instead of 1.
- **Tests run against a real PostgreSQL in Docker** (Testcontainers), through the
  `jdbc:tc:postgresql:18.7:///` URL in `application-test.properties`. The tests did not change:
  the URL takes the place of the in-memory SQLite one. The seeder test gets its own container, so the
  employees it loads never reach the other tests.
- **Docker Compose** adds a `db` service with no published port; the backend waits for it to report
  healthy.

## What the move found

Six tests failed on the first run against PostgreSQL. SQLite accepted all six cases.

| Failure | Cause | Fix |
|---|---|---|
| `function lower(bytea) does not exist` (name search) | A null search parameter has no type; the driver sends it as binary | `cast(:search as String)` in the JPQL query |
| `could not determine data type of parameter $1` (insights) | Same thing in the plain SQL: `:jobTitle IS NULL` alone says nothing about the type | `CAST(:jobTitle AS VARCHAR) IS NULL` |
| A stored date read back as `java.sql.Date`, not as the text `"2024-01-15"` | SQLite kept dates as text; PostgreSQL has a real `DATE` type | The test checks the value, not its Java type |

`SqliteDateStorageTest` was removed. It guarded against a SQLite driver default that stored dates
as milliseconds in the writer's time zone. A PostgreSQL `DATE` is a calendar date with no time zone,
so that failure cannot happen.

## Consequences

- Running the tests needs Docker. GitHub's Ubuntu runners have it.
- The performance figures in [0004](0004-performance.md) were measured on SQLite. They have to be
  measured again on PostgreSQL.
- Backups are a `pg_dump`, not a file copy (see [deployment](../deployment.md)).
