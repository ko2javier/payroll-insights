-- Name search that ignores case and accents: "jose perez" finds "José Pérez", and "GARCÍA"
-- finds "Ana Garcia". ICU level 1 compares base letters only; nondeterministic, because equal
-- strings may differ in bytes. PostgreSQL 18 is the first version that allows LIKE with it.
CREATE COLLATION ci_ai (provider = icu, locale = 'und-u-ks-level1', deterministic = false);

ALTER TABLE employee ALTER COLUMN full_name TYPE VARCHAR(200) COLLATE ci_ai;
