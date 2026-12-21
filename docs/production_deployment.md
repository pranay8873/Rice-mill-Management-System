# Production Deployment Configuration

## Required environment variables

The production profile (`SPRING_PROFILES_ACTIVE=prod`) requires the following.
Startup fails with a clear error if any is missing or invalid.

| Variable | Required | Description |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | yes | Set to `prod`. |
| `DB_URL` | yes | JDBC URL, e.g. `jdbc:mysql://db:3306/rice_mill_db?useSSL=true&serverTimezone=UTC` |
| `DB_USERNAME` | yes | Database user. |
| `DB_PASSWORD` | yes | Database password. |
| `JWT_SECRET` | yes | At least 32 bytes (256 bits), high entropy. Generate with `openssl rand -base64 48`. |
| `CORS_ALLOWED_ORIGINS` | no | Comma-separated frontend origins. Empty disables cross-origin requests. |
| `SERVER_PORT` | no | Default 8080. |
| `JWT_ACCESS_TOKEN_VALIDITY_MINUTES` | no | Default 15. |
| `JWT_REFRESH_TOKEN_VALIDITY_DAYS` | no | Default 7. |
| `ADMIN_USERNAME` | no | Seeds an admin on first start if set together with `ADMIN_PASSWORD`. |
| `ADMIN_PASSWORD` | no | Admin password (seeded only if `ADMIN_USERNAME` set). |
| `ADMIN_EMAIL` | no | Default `admin@ricemill.local`. |

## Database schema

- Hibernate `ddl-auto=validate` in production: schema must already exist and
  match entities.
- Apply versioned migrations in `docs/migrations/` before deploying.
- At minimum, ensure the `token_version` column exists on `users`
  (see `docs/migrations/V1__add_token_version_to_users.sql` and
  `docs/token_version_migration.md`).

## Rate limiting

The built-in login rate limiter is in-memory and single-instance only. Production
deployments must enforce login rate limits at the edge/gateway (see
`docs/login_rate_limiting.md`).

## Cookies / HTTPS

- `app.security.cookie.secure=true` in production: the refresh token cookie is
  only sent over HTTPS. Terminate TLS at the proxy or application.
- CSRF frontend integration: see `docs/csrf_frontend_integration.md`.

## Startup check

Run with the production profile and missing variables to confirm failure:

```bash
SPRING_PROFILES_ACTIVE=prod ./mvnw spring-boot:run
# Expected: startup fails with IllegalStateException listing the missing variable.
```