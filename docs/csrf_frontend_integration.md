# CSRF Frontend Integration Requirements

## Scope

CSRF protection applies only to two endpoints:

- `POST /api/v1/auth/refresh`
- `POST /api/v1/auth/logout`

All other endpoints are stateless (JWT Bearer token) and do not require CSRF
tokens. Login does not require a CSRF token.

## Mechanism

- Repository: `CookieCsrfTokenRepository` with `HttpOnly=false` so JavaScript can
  read the token.
- Cookie name: `XSRF-TOKEN`
- Header name: `X-XSRF-TOKEN`
- The token value in the header must match the value in the `XSRF-TOKEN` cookie.

## Frontend requirements

1. Use `credentials: 'include'` (fetch) or `withCredentials: true` (axios) on
   all requests to the API so cookies are sent.
2. On app load / before calling refresh or logout, read the `XSRF-TOKEN` cookie
   value and send it in the `X-XSRF-TOKEN` request header.
3. Do not set `HttpOnly` on the `XSRF-TOKEN` cookie (server already sets
   `HttpOnly=false`); the frontend must be able to read it via `document.cookie`.
4. Refresh and logout requests must include both the `refreshToken` cookie and
   the `X-XSRF-TOKEN` header. Missing either results in `403 Forbidden`.
5. CORS must allow credentials (`Access-Control-Allow-Credentials: true`) and
   the frontend origin must be in `CORS_ALLOWED_ORIGINS`.

## Notes

- Access-token requests use `Authorization: Bearer <token>` and are not
  CSRF-protected.
- The `refreshToken` cookie is `HttpOnly`, `Secure` (prod), `SameSite=Strict`,
  scoped to `Path=/api/v1/auth`.