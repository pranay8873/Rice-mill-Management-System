# Migration: Add `token_version` column to `users` table

## Background

The `User` entity includes a `token_version` column (type `BIGINT`, default `0`, NOT NULL).
This column is used to invalidate all JWT access tokens for a user when their password
is changed or account is deactivated.

## Schema management approach

This project does **not** use Flyway or Liquibase. Schema management is handled by
Hibernate's `ddl-auto=update` (development) and `ddl-auto=update` (production, per
`application.yml`). Hibernate will add the `token_version` column automatically with
a default value of `0` for existing rows when the application starts.

## Production migration SQL (run manually before deploying)

A versioned, idempotent copy is available at
`docs/migrations/V1__add_token_version_to_users.sql`.

If you manage the production schema manually (recommended for production), run the
following SQL against the production database before deploying the new application
version:

```sql
-- Add token_version column with a safe default for existing users.
ALTER TABLE users
    ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0;

-- Backfill: ensure all existing users have token_version = 0.
-- (The DEFAULT already handles this, but this is explicit for clarity.)
UPDATE users SET token_version = 0 WHERE token_version IS NULL;
```

### Rollback

```sql
ALTER TABLE users DROP COLUMN token_version;
```

## Notes

- The `token_version` column must not be added with a NOT NULL constraint without
  a default value, as existing rows would fail the constraint.
- Hibernate `ddl-auto=update` handles this automatically in development/test, but
  manual migration is required for production to ensure safe, controlled schema
  changes.
- No Flyway migration file is included because Flyway is not a project dependency.
  Leaving a `V1__*.sql` file in `src/main/resources/db/migration/` would be
  misleading since it would never be executed.
- The empty `src/main/resources/db/migration/` directory has been removed.
