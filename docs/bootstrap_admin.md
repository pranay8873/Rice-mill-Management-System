# First-Time ADMIN Bootstrap Registration

## Overview

The Rice Mill Management System does **not** create a default ADMIN account automatically.
The first administrator must explicitly register using a one-time secret setup key.

Endpoint: `POST /api/v1/auth/bootstrap-admin`

This endpoint is permanently disabled once an ADMIN account exists.

---

## 1. Generate the Setup Key

Generate a strong, cryptographically random key (32 bytes minimum):

```bash
# Linux / macOS / Git Bash
openssl rand -base64 32

# Windows PowerShell
[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

Store the generated key securely. Do **not** commit it to Git.

---

## 2. Configure the Setup Key

Set the environment variable `ADMIN_SETUP_KEY` before starting the application:

```bash
# Linux / macOS / Git Bash
export ADMIN_SETUP_KEY="<your-generated-key>"

# Windows (system environment variable or IntelliJ run config)
ADMIN_SETUP_KEY=<your-generated-key>
```

In `application.yml` / `application-prod.yml`:

```yaml
app:
  security:
    admin-setup-key: ${ADMIN_SETUP_KEY:}
```

If `ADMIN_SETUP_KEY` is not set (blank), the bootstrap endpoint returns
`409 Conflict` ("Setup key is not configured").

---

## 3. Register the First ADMIN

Send a POST request to the bootstrap endpoint:

```
POST /api/v1/auth/bootstrap-admin
Content-Type: application/json

{
  "setupKey": "<your-generated-key>",
  "username": "admin",
  "password": "strong-password",
  "email": "admin@example.com",
  "fullName": "System Administrator"
}
```

### Expected Responses

| Scenario | HTTP Status | Message |
|---|---|---|
| Success | 201 Created | "Bootstrap administrator created successfully" |
| Invalid setup key | 401 Unauthorized | "Invalid setup key" |
| Setup key not configured | 409 Conflict | "Setup key is not configured." |
| ADMIN already exists | 409 Conflict | "An administrator account already exists. Bootstrap is permanently disabled." |
| Username/email already exists | 409 Conflict | "Username already exists: ..." / "Email already exists: ..." |
| Validation error (missing fields, short password, invalid email) | 400 Bad Request | Field-level validation errors |

---

## 4. Postman Request

- **Method:** POST
- **URL:** `{{baseUrl}}/api/v1/auth/bootstrap-admin`
- **Headers:** `Content-Type: application/json`
- **Body (raw JSON):**
```json
{
  "setupKey": "{{adminSetupKey}}",
  "username": "admin",
  "password": "StrongPass@123",
  "email": "admin@example.com",
  "fullName": "System Administrator"
}
```

Set `adminSetupKey` as a Postman environment variable (secret). Do not hardcode it.

---

## 5. Bootstrap Becomes Permanently Unavailable

Once the first ADMIN is created:
- The endpoint checks if any active ADMIN user exists.
- If one exists, it returns `409 Conflict` on every subsequent request.
- No additional bootstrap registrations are possible.

---

## 6. Security Notes

- Setup key is never logged, returned in responses, or exposed in error messages.
- Constant-time comparison (`MessageDigest.isEqual`) prevents timing attacks.
- Concurrency protection uses a database-level pessimistic write lock (`SELECT ... FOR UPDATE`) on the ADMIN role row, which serializes concurrent bootstrap requests across JVM instances and across application restarts. `SERIALIZABLE` transaction isolation is retained as defense-in-depth.
- Passwords are hashed with BCrypt (strength 12) using the existing `PasswordEncoder`.
- The bootstrap user receives **only** the ADMIN role.
- HTTPS is required in production (`application-prod.yml` sets `cookie.secure: true`).
- Rate limiting (5 attempts / 5-minute lockout) applies per client IP.

---

## 7. Key Loss Recovery (Before Initial Registration)

If the setup key is lost before the first ADMIN is created:

1. Generate a new setup key.
2. Update the `ADMIN_SETUP_KEY` environment variable.
3. Restart the application.
4. Register the first ADMIN with the new key.

There is no permanent master password or reusable backdoor. The setup key is a
deployment-time secret, not a backdoor.

---

## 8. Automatic AdminSeeder Disabled

The previous `AdminSeeder` that auto-created an admin from `ADMIN_USERNAME` /
`ADMIN_PASSWORD` environment variables has been disabled (no-op). The bootstrap
endpoint is now the only supported way to create the first administrator.
Role seeding (`RoleSeeder`) remains active to ensure all roles exist.
