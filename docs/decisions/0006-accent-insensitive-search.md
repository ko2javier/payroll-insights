# 0006 — Name search that ignores accents

**Date:** 2026-12-06
**Status:** accepted
**Builds on:** [0005 — PostgreSQL](0005-postgresql.md)

## Context

Seven countries, three of them with accented names: José, Müller, Ramírez. On SQLite, `lower()`
only handled ASCII, so "jose" did not find "José". The first version worked around it by stripping
the accents from the seeded names, and left the search itself out of scope.

## Options

| Option | Why not, or why |
|---|---|
| A `search_name` column, normalized in Java on every save | Two columns to keep in step, and every write path has to remember it |
| `unaccent()` in the query | Not `IMMUTABLE`, so it can't go into an index; and it is one more extension |
| **An ICU collation on `full_name`** | **The column itself compares base letters only. No extra column, no extension, nothing to remember in Java** |

## Decision

`V3` creates `ci_ai`, an ICU collation at strength level 1 (`und-u-ks-level1`), and gives it to
`full_name`. Level 1 compares base letters only, so case and accents are both ignored. It has to be
nondeterministic, because strings that compare equal can still differ in bytes.

- The query drops `lower()`: `e.fullName like concat('%', :search, '%')` already ignores case and
  accents, because the column's collation wins over the parameter's.
- **PostgreSQL 18 is required.** It is the first version that allows `LIKE` with a nondeterministic
  collation.
- The seed keeps the accents: 1,070 of the 10,000 names have them.
- It works in both directions: "jose perez" finds "José Pérez", and "GARCÍA" finds "Ana Garcia".

## Consequences

- Regular expressions are not allowed on a nondeterministic column. A query that needs one has to
  say `full_name COLLATE "C" ~ '...'`.
- A search for `%text%` still reads every row; no B-tree index helps a leading `%`. With 10,000 rows,
  measured on a development PC through Docker, a search answered in 0.25–0.34 s end to end, like the
  other list requests on the same machine. A full-text or trigram index is the next step when the
  measurement on the server says so.
- `V3` was applied to a database already holding the 10,000 employees, the way it would run on a
  server: 26 ms.
