# Database Migrations (Manual, Versioned)

This project does **not** use Flyway or Liquibase. Schema changes are applied manually
in a controlled, versioned way. Hibernate `ddl-auto` is set to `validate` in the
production profile, so the application will refuse to start if the schema does not
match the entities.

## Conventions

- One file per change, named `V<n>__<short_description>.sql`, where `<n>` is an
  incrementing integer (V1, V2, ...). Never reuse or edit a released version.
- Migrations must be **non-destructive** and **idempotent where possible**: prefer
  `ADD COLUMN ... DEFAULT ...`, never `DROP COLUMN` or `DROP TABLE` in a forward
  migration. Rollback SQL is documented separately at the bottom of each file.
- Apply migrations in order against the target database before deploying the
  matching application version.
- Record which versions have been applied in your deployment log (a simple
  `schema_version` note is sufficient; no tooling is required).

## Applying a migration

```bash
mysql -u "$DB_USERNAME" -p "$DB_NAME" < docs/migrations/V1__add_token_version_to_users.sql
```

## Baseline

The baseline schema is the one produced by Hibernate during development
(`ddl-auto=update`). The first versioned migration in this directory covers the
`User.token_version` column added for JWT invalidation on password change.

## Future changes

Add a new `V<n>__*.sql` file for every schema change. Do not modify files that
have already been applied to a shared/production database.