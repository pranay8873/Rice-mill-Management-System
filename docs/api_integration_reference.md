# Backend API Integration Reference

For React frontend development with Google Antigravity.

## 1. Base URL and General Conventions

- Base URL: `http://localhost:8080` (dev) or configured production URL.
- All endpoints are prefixed with `/api/v1/`.
- Request/response body format: JSON (`Content-Type: application/json`).
- Authentication: Bearer token in `Authorization` header.
- Standard response envelope:

```json
{
  "timestamp": "2026-12-25T18:00:00",
  "status": 200,
  "message": "Operation successful",
  "data": { ... },
  "errors": null
}
```

On error:
```json
{
  "timestamp": "2026-12-25T18:00:00",
  "status": 400,
  "message": "Validation failed for one or more fields",
  "data": null,
  "errors": { "fieldName": "error message" }
}
```

## 2. Authentication Flow

### 2.1 Login
- **Endpoint:** `POST /api/v1/auth/login`
- **Content-Type:** `application/x-www-form-urlencoded`
- **Body:** `username=<username>&password=<password>`
- **Response (200):**
  - `data`: access token string (JWT)
  - `Authorization` header: `Bearer <accessToken>`
  - `Set-Cookie`: `refreshToken=<token>; HttpOnly; Secure (prod); SameSite=Strict; Path=/api/v1/auth`
- **Rate limiting:** 5 failed attempts locks account for 15 minutes. Returns 429 on lockout.

### 2.2 Refresh Token
- **Endpoint:** `POST /api/v1/auth/refresh`
- **No body required.**
- **Must include:** `refreshToken` cookie + `X-XSRF-TOKEN` header matching `XSRF-TOKEN` cookie (CSRF).
- **Response (200):** New access token in body and `Authorization` header. Rotated refresh cookie.
- **Error (401):** Invalid/expired/revoked refresh token. Body contains specific message.

### 2.3 Logout
- **Endpoint:** `POST /api/v1/auth/logout`
- **Must include:** `refreshToken` cookie + `X-XSRF-TOKEN` header matching `XSRF-TOKEN` cookie.
- **Response (200):** Clears refresh cookie. Access token becomes invalid on client side (discard it).

### 2.4 Get Current User
- **Endpoint:** `GET /api/v1/auth/me`
- **Auth:** Bearer token required.
- **Response (200):** User object (id, username, email, fullName, roles, etc.).

### 2.5 Change Password
- **Endpoint:** `POST /api/v1/auth/change-password`
- **Auth:** Bearer token required.
- **Params (query):** `currentPassword`, `newPassword`
- **Response (200):** Password changed. All refresh tokens revoked.

### 2.6 Bootstrap Admin (developer-only provisioning with setup key)
- **Endpoint:** `POST /api/v1/auth/bootstrap-admin`
- **Body (JSON):** `{ setupKey, username, password, email, fullName }`
- **Response (201):** Admin created. Only works if no admin exists and `ADMIN_SETUP_KEY` matches. Never exposed on the login page.

### 2.7 Public vs Authenticated Endpoint Policy

| Endpoint | Access | Notes |
|----------|--------|-------|
| `POST /api/v1/auth/login` | Public | Form-urlencoded (`username`, `password`) |
| `POST /api/v1/auth/refresh` | Public (Cookie + CSRF) | Requires `refreshToken` cookie + `X-XSRF-TOKEN` |
| `POST /api/v1/auth/logout` | Public (Cookie + CSRF) | Requires `refreshToken` cookie + `X-XSRF-TOKEN` |
| `POST /api/v1/auth/bootstrap-admin` | Public (Setup Key) | Developer-only one-time provisioning; not exposed in UI |
| `POST /api/v1/auth/farmer/request-otp` | Public | Requests 6-digit SMS OTP for an existing active farmer (5m expiry, 60s cooldown, IP + mobile rate limits, returns `503` if SMS provider unconfigured) |
| `POST /api/v1/auth/farmer/verify-otp` | Public | Verifies hashed single-use OTP and issues standard JWT access token + HttpOnly refresh cookie (`FARMER` role) |
| `GET /api/v1/farmer-portal/**` | `FARMER` only | Self-service profile, overview, procurements, milling batches & payment summaries (scoped strictly to authenticated farmer) |
| `POST /api/v1/public/farmers/register` | Public | Creates `Farmer` record only (never a `User` login); returns `{ farmerCode, message }` only |
| `GET /api/v1/farmers/**`, `POST/PUT/PATCH /api/v1/farmers/**` | Staff (`ADMIN`/`MANAGER`/`ACCOUNTANT`/`OPERATOR`) | Write (`POST`, `PUT`, `/deactivate`, `/activate`) requires `ADMIN`, `MANAGER`, or `OPERATOR`; `FARMER` denied (`403`) |
| `GET /api/v1/auth/me`, `POST /api/v1/auth/change-password` | Authenticated | Allowed even when `mustChangePassword=true` |
| `/api/v1/users/**` | `ADMIN` only | `POST` creates `MANAGER`/`ACCOUNTANT`/`OPERATOR` only with `mustChangePassword=true` |
| All other `/api/v1/**` endpoints | Authenticated + Role rules | Blocked with `403` while `mustChangePassword=true` |

Public `/api/v1/auth/setup/status` and `/api/v1/auth/setup/register-admin` endpoints have been **removed**.

### 2.8 Safe Legacy `admin` Account Recovery (No HTTP Endpoint)
If an older database already contains the seeded `username='admin'`, `email='admin@ricemill.local'` row with `phone_number IS NULL`, start the backend **once** with:
- `RECOVER_LEGACY_ADMIN=true`
- `LEGACY_ADMIN_FULL_NAME`
- `LEGACY_ADMIN_USERNAME`
- `LEGACY_ADMIN_EMAIL`
- `LEGACY_ADMIN_PHONE`
- `LEGACY_ADMIN_PASSWORD`

This updates the existing row in place (BCrypt password, increments `token_version`, revokes all refresh tokens), preserves all business data, refuses to run again once migrated, and exposes **no public HTTP endpoint**. Unset these environment variables after the first successful startup.

## 3. JWT and Token Handling

| Token | Type | Lifetime | Storage | Transport |
|-------|------|----------|---------|-----------|
| Access Token | JWT (HS512) | 15 minutes | Memory (React state) | `Authorization: Bearer` header |
| Refresh Token | Opaque string | 7 days | HttpOnly cookie | Cookie (automatic) |

- Access token contains: subject (username), user id, email, roles, token version.
- Refresh token is rotated on each refresh (old token revoked, new one issued).
- Reuse detection: if a revoked refresh token is reused, all tokens for that user are revoked.

## 4. CSRF Requirements

CSRF protection applies **only** to cookie-based operations:
- `POST /api/v1/auth/refresh`
- `POST /api/v1/auth/logout`

**Frontend must:**
1. Read the `XSRF-TOKEN` cookie value (non-HttpOnly, readable by JS).
2. Send it as `X-XSRF-TOKEN` header in refresh and logout requests.
3. Include the `refreshToken` cookie (automatic with `credentials: 'include'`).

**Implementation note:** Use `CookieCsrfTokenRepository` pattern. The token is generated by the server when the cookie is missing. Prime it by making a request to any endpoint that sets the cookie, or by calling logout once (which sets the cookie even on 401).

## 5. CORS Configuration

- Allowed origins configured via `CORS_ALLOWED_ORIGINS` env var.
- Default dev origins: `http://localhost:3000`, `http://localhost:5173`.
- Credentials allowed (`allowCredentials: true`).
- Allowed methods: GET, POST, PUT, PATCH, DELETE, OPTIONS.
- Allowed headers: all (`*`).

**Frontend must set:** `credentials: 'include'` on all fetch/axios requests.

## 6. Role-Based Permissions

| Role | Description | Access |
|------|-------------|--------|
| ADMIN | Full system access | All endpoints including user management |
| MANAGER | Operational management | Most business operations, no user management |
| ACCOUNTANT | Financial operations | Accounting module, reports, dashboard accounting |
| OPERATOR | Day-to-day operations | Create/read operations, no admin functions |

### Endpoint Access Matrix

| Module | ADMIN | MANAGER | ACCOUNTANT | OPERATOR |
|--------|-------|---------|------------|----------|
| Auth (login/refresh/logout/me) | All | All | All | All |
| User management | Full | None | None | None |
| Farmers (read) | Yes | Yes | Yes | Yes |
| Farmers (create/update/deactivate) | Yes | Yes | No | Yes |
| Procurements (read) | Yes | Yes | Yes | Yes |
| Procurements (create/update/deactivate) | Yes | Yes | No | Yes |
| Milling (read) | Yes | Yes | Yes | Yes |
| Milling (create/update/deactivate) | Yes | Yes | No | Yes |
| Inventory (read) | Yes | Yes | Yes | Yes |
| Inventory (create/update/deactivate/stock ops) | Yes | Yes | No | No |
| Customers (read) | Yes | Yes | Yes | Yes |
| Customers (create/update/deactivate) | Yes | Yes | No | Yes |
| Sales (read) | Yes | Yes | Yes | Yes |
| Sales (create/update/confirm/complete/cancel/payment) | Yes | Yes | No | Yes |
| Accounting (read) | Yes | Yes | Yes | No |
| Accounting (create/update/deactivate/post) | Yes | Yes | Yes | No |
| Dashboard (all) | Yes | Yes | Accounting only | Yes (except accounting) |
| Reports (all) | Yes | Yes | Yes | Yes |

## 7. Module API Reference

### 7.1 Farmers (`/api/v1/farmers` & public `/api/v1/public/farmers/register`)
- `POST /api/v1/public/farmers/register` — Public farmer self-registration (no auth). Body: same as create below. Returns `201` with `{ farmerCode, message }` only; never creates a `User` login account.
- `POST /api/v1/farmers/` — Register farmer (authenticated: `ADMIN`, `MANAGER`, `OPERATOR`). Body: `{ fullName, phoneNumber, alternatePhoneNumber?, village?, mandal?, district?, state?, pinCode? }`. Returns 201.
- `PATCH /api/v1/farmers/{id}/activate` — Reactivate an inactive farmer (`ADMIN`, `MANAGER`, `OPERATOR`). Returns `200`, `409` if already active, `404` if not found.

### 7.1b Farmer OTP Environment Variables
- `OTP_SMS_ENABLED` (`false` by default — must be `true` for real SMS delivery)
- `OTP_SMS_PROVIDER_URL` (HTTP/REST SMS gateway URL accepting JSON POST `{ to, senderId, message }`)
- `OTP_SMS_API_KEY` (Bearer API key for SMS gateway)
- `OTP_SMS_SENDER_ID` (defaults to `RICEMILL`)
- `OTP_HMAC_SECRET` (optional dedicated HMAC-SHA256 secret for OTP hashing; defaults to `JWT_SECRET`)

### 7.1c Farmer Portal (`/api/v1/farmer-portal`) — `FARMER` role only
- `GET /profile` — Authenticated farmer's own profile.
- `GET /overview` — Own procurement & milling summaries plus `unsupportedMetrics` notes.
- `GET /procurements` — Own procurement records.
- `GET /milling-batches` — Own milling batches.
- `GET /payments` — Own per-record payment summaries (`PROCUREMENT` / `MILLING`).
- `GET /{id}` — Get by ID.
- `GET /` — Get all active farmers.
- `PUT /{id}` — Update farmer. Body: same as create.
- `PATCH /{id}/deactivate` — Deactivate (soft delete).
- `GET /search?name=` — Search by name.
- `GET /active` — Get active farmers only.

### 7.2 Procurements (`/api/v1/procurements`)
- `POST /` — Create procurement. Body: `{ farmerId, procurementDate, paddyVariety, grossWeight, tareWeight, pricePerKg, paidAmount?, vehicleNumber?, notes? }`. Returns 201.
- `GET /{id}` — Get by ID.
- `GET /` — Get all procurements.
- `PUT /{id}` — Update procurement.
- `PATCH /{id}/deactivate` — Deactivate.
- `GET /farmer/{farmerId}` — Get by farmer.
- `GET /date-range?startDate=&endDate=` — Get by date range (yyyy-MM-dd).
- `GET /search?farmerName=` — Search by farmer name.
- `GET /farmer/{farmerId}/summary` — Farmer procurement summary.

### 7.3 Milling (`/api/v1/milling-batches`)
- `POST /` — Create milling batch. Body: `{ farmerId, procurementId?, millingType (DIRECT_PROCUREMENT|CUSTOM_MILLING), millingDate, paddyVariety, inputPaddyWeight, headRiceWeight, brokenRiceWeight, branWeight, huskWeight, millingChargePerKg?, paidAmount?, notes? }`. Returns 201.
  - `procurementId` required for DIRECT_PROCUREMENT, must be null for CUSTOM_MILLING.
- `GET /{id}` — Get by ID.
- `GET /` — Get all active batches.
- `PUT /{id}` — Update batch.
- `PATCH /{id}/deactivate` — Deactivate.
- `GET /farmer/{farmerId}` — Get by farmer.
- `GET /procurement/{procurementId}` — Get by procurement.
- `GET /date-range?startDate=&endDate=` — Get by date range.
- `GET /search?farmerName=` — Search by farmer name.
- `GET /farmer/{farmerId}/summary` — Farmer milling summary.

### 7.4 Inventory (`/api/v1/inventory/items`)
- `POST /` — Create item. Body: `{ itemName, itemCode, category, unit, currentStock?, reorderLevel?, ... }`. Returns 201.
- `GET /{id}` — Get by ID.
- `GET /` — Get all items.
- `PUT /{id}` — Update item.
- `PATCH /{id}/deactivate` — Deactivate.
- `POST /{id}/stock-in` — Add stock. Body: `{ quantity, unitPrice?, notes? }`.
- `POST /{id}/stock-out` — Reduce stock. Body: `{ quantity, notes? }`.
- `POST /{id}/adjust` — Adjust stock. Body: `{ newQuantity, reason? }`.
- `GET /{id}/stock` — Get current stock.
- `GET /low-stock` — Get low stock items.
- `GET /search?name=` — Search by name.
- `GET /category/{category}` — Get by category.
- `GET /{id}/transactions` — Get transaction history.

### 7.5 Milling-to-Inventory (`/api/v1/inventory/milling-batches`)
- `POST /{millingBatchId}/post` — Post milling batch output to inventory. Idempotent (safe to retry).

### 7.6 Customers (`/api/v1/customers`)
- `POST /` — Create customer. Body: `{ customerName, phoneNumber, customerType (WHOLESALE|RETAIL|DISTRIBUTOR|OTHER), address?, city?, ... }`. Returns 201.
- `GET /{id}` — Get by ID.
- `GET /` — Get all active customers.
- `GET /code/{customerCode}` — Get by code.
- `PUT /{id}` — Update customer.
- `PATCH /{id}/deactivate` — Deactivate.
- `GET /search?name=` — Search by name.
- `GET /search/phone?phoneNumber=` — Search by phone.
- `GET /type/{customerType}` — Filter by type.
- `GET /city/{city}` — Filter by city.
- `GET /{id}/account` — Get account summary.

### 7.7 Sales (`/api/v1/sales`)
- `POST /orders` — Create draft order. Body: `{ customerId, items: [{ itemId, quantity, unitPrice }], ... }`. Returns 201.
- `GET /orders` — Get all orders.
- `GET /orders/{id}` — Get by ID.
- `GET /orders/number/{orderNumber}` — Get by order number.
- `PUT /orders/{id}` — Update draft order.
- `PATCH /orders/{id}/confirm` — Confirm order (deducts stock).
- `PATCH /orders/{id}/complete` — Complete order.
- `PATCH /orders/{id}/cancel` — Cancel order.
- `POST /orders/{id}/payments` — Record payment. Body: `{ amount, paymentMethod, notes? }`.
- `GET /orders/customer/{customerId}` — Get by customer.
- `GET /orders/status/{status}` — Filter by status (DRAFT, CONFIRMED, PROCESSING, COMPLETED, CANCELLED).
- `GET /orders/payment-status/{status}` — Filter by payment status (UNPAID, PARTIALLY_PAID, PAID).
- `GET /orders/date-range?startDate=&endDate=` — Get by date range.
- `GET /orders/search?keyword=` — Search orders.
- `GET /orders/{id}/summary` — Get order summary.

### 7.8 Accounting — Accounts (`/api/v1/accounting/accounts`)
- `POST /` — Create account (query params: `accountCode`, `accountName`, `accountType`, `description?`, `openingBalance?`). Returns 201.
- `GET /{id}` — Get by ID.
- `GET /` — Get all active accounts.
- `PUT /{id}` — Update account (query params).
- `PATCH /{id}/deactivate` — Deactivate.
- `GET /{id}/balance` — Get balance.
- `GET /type/{type}` — Get by type (ASSET, LIABILITY, EQUITY, INCOME, EXPENSE).
- `GET /search?keyword=` — Search.

### 7.9 Accounting — Expenses (`/api/v1/accounting/expenses`)
- `POST /` — Create expense (query params: `category`, `amount`, `paymentMethod?`, `description?`, `notes?`). Returns 201.
- `GET /{id}` — Get by ID.
- `GET /` — Get all expenses.
- `PUT /{id}` — Update expense (query params).
- `PATCH /{id}/post` — Post expense.
- `GET /category/{category}` — Filter by category.
- `GET /date-range?startDate=&endDate=` — Filter by date range (LocalDateTime format).
- `GET /search?keyword=` — Search.

### 7.10 Accounting — Transactions (`/api/v1/accounting/transactions`)
- `POST /income` — Record income (query params: `accountId`, `amount`, `description`, `paymentMethod?`, `notes?`, `referenceId?`, `referenceType?`).
- `POST /expense` — Record expense (same params).
- `POST /transfer` — Record transfer (query params: `fromAccountId`, `toAccountId`, `amount`, `paymentMethod?`, `description?`, `notes?`).
- `GET /` — Get all transactions.
- `GET /{id}` — Get by ID.
- `GET /type/{type}` — Filter by type.
- `GET /account/{accountId}` — Filter by account.
- `GET /date-range?startDate=&endDate=` — Filter by date range.
- `GET /payment-method/{method}` — Filter by payment method.
- `GET /search?keyword=` — Search.

### 7.11 Accounting — Journal Entries (`/api/v1/accounting/journal-entries`)
- `POST /` — Create entry (query params: `journalNumber`, `description?`, `referenceType?`, `referenceId?`). Returns 201.
- `GET /{id}` — Get by ID.
- `PATCH /{id}/post` — Post entry.
- `PATCH /{id}/reverse` — Reverse entry.
- `GET /` — Get all entries.
- `GET /posted` — Get posted entries.
- `GET /draft` — Get draft entries.
- `GET /search?keyword=` — Search.
- `GET /{id}/balanced` — Check if balanced.
- `GET /{id}/lines` — Get entry lines.

### 7.12 Dashboard (`/api/v1/dashboard`)
- `GET /overview?startDate=&endDate=` — Overview stats.
- `GET /procurement?startDate=&endDate=` — Procurement stats.
- `GET /milling?startDate=&endDate=` — Milling stats.
- `GET /inventory?startDate=&endDate=` — Inventory stats.
- `GET /sales?startDate=&endDate=` — Sales stats.
- `GET /accounting?startDate=&endDate=` — Accounting stats (ADMIN, ACCOUNTANT, MANAGER only).
- `GET /recent-activities?startDate=&endDate=` — Recent activities.

### 7.13 Reports (`/api/v1/reports`)
- Milling: `GET /milling/summary/{batchId}`, `GET /milling/production?startDate=&endDate=`, `GET /milling/batch-wise?farmerId=&startDate=&endDate=`
- Accounting: `GET /accounting/profit-loss?startDate=&endDate=`, `GET /accounting/cash-flow?startDate=&endDate=`, `GET /accounting/trial-balance?startDate=&endDate=`, `GET /accounting/account-balance`, `GET /accounting/journal-entry?startDate=&endDate=`, `GET /accounting/receivables`, `GET /accounting/payables`
- Inventory: `GET /inventory/summary`, `GET /inventory/low-stock`
- Sales: `GET /sales/summary`, `GET /sales/summary-by-date?startDate=&endDate=`, `GET /sales/outstanding`, `GET /sales/payment-status`
- Farmer Procurement: `GET /farmer-procurement/summary/{farmerId}`, `GET /farmer-procurement/by-date-range?startDate=&endDate=`

### 7.14 Users (`/api/v1/users`) — ADMIN only
- `POST /` — Create staff account. Body (JSON): `{ fullName, username, email, phoneNumber, role (MANAGER|ACCOUNTANT|OPERATOR), temporaryPassword }`. Rejects `ADMIN` role. Sets `mustChangePassword=true`.
- `GET /` — Get all users.
- `GET /{id}` — Get by ID.
- `PUT /{id}` — Update user (query params: `email?`, `fullName?`).
- `PATCH /{id}/deactivate` — Deactivate user and revoke refresh tokens.
- `PATCH /{id}/role` — Assign staff roles (query param: `roles`; rejects `ADMIN`).
- `PATCH /{id}/reset-password` — Reset temporary password (query param: `newPassword`, min 8 chars; sets `mustChangePassword=true` and revokes refresh tokens).

## 8. Missing or Problematic API Functionality

### 8.1 Potential Frontend Blockers

1. **Accounting endpoints use query params instead of JSON body.** The Account, Expense, Financial Transaction, and Journal Entry controllers use `@RequestParam` instead of `@RequestBody`. Frontend must send these as query parameters, not JSON bodies.

2. **Date format inconsistencies.**
   - Milling date-range: `yyyy-MM-dd` (LocalDate).
   - Expense date-range: `yyyy-MM-ddTHH:mm:ss` (LocalDateTime) — different format.
   - Accounting report date params: `yyyy-MM-ddTHH:mm:ss` (LocalDateTime).
   - Sales date-range: `yyyy-MM-dd` (String parsed to LocalDate).
   - Dashboard date params: `yyyy-MM-dd` (String).

3. **No pagination.** All list endpoints return full arrays. For large datasets, frontend may experience performance issues. Consider adding pagination in future.

4. **No sorting parameters.** List endpoints do not accept sort parameters.

5. **Missing endpoints for frontend convenience:**
   - No "get all active" filter for procurements (only `findByActiveTrue` internally, but endpoint returns all).
   - No batch delete/deactivate for multiple records.
   - No file upload endpoints (for documents, images).

6. **Error response for missing required query params returns 500 instead of 400.** `MissingServletRequestParameterException` is not handled by the GlobalExceptionHandler, so it falls through to the generic 500 handler. Frontend should handle both 400 and 500 for missing params.

7. **No health check endpoint.** Frontend cannot easily verify backend availability.

8. **CORS origins must be configured.** Default is localhost:3000 and localhost:5173. If frontend runs on a different port, `CORS_ALLOWED_ORIGINS` must be updated.

### 8.2 Data Considerations

- All monetary values use `BigDecimal` (serialized as numbers in JSON).
- Weight values use 3 decimal places.
- Dates use ISO format (yyyy-MM-dd).
- Timestamps use ISO format with microseconds.
- Enums are serialized as strings (e.g., "CUSTOM_MILLING", "ASSET").

## 9. Frontend Integration Checklist

- [ ] Configure `credentials: 'include'` on all HTTP requests.
- [ ] Implement token refresh interceptor (refresh on 401, retry original request).
- [ ] Implement CSRF token management (read XSRF-TOKEN cookie, send as header on refresh/logout).
- [ ] Store access token in memory (not localStorage) for security.
- [ ] Handle rate limiting (429 responses) with user-friendly messages.
- [ ] Handle session expiry (redirect to login on refresh failure).
- [ ] Configure CORS origins if frontend port differs from defaults.
- [ ] Use consistent date format handling per endpoint (see 8.1 #2).
- [ ] Send accounting requests as query params, not JSON body.
- [ ] Handle empty arrays vs null in list responses.

## 10. Environment Variables (Backend)

| Variable | Description | Default |
|----------|-------------|---------|
| `DB_URL` | Database JDBC URL | `jdbc:mysql://localhost:3306/ricemill_test` |
| `DB_USERNAME` | Database user | `ricemill_test_user` |
| `DB_PASSWORD` | Database password | (empty) |
| `JWT_SECRET` | JWT signing secret | (test default) |
| `ADMIN_USERNAME` | Bootstrap admin username | (empty) |
| `ADMIN_PASSWORD` | Bootstrap admin password | (empty) |
| `ADMIN_EMAIL` | Bootstrap admin email | `admin@ricemill.local` |
| `ADMIN_SETUP_KEY` | Bootstrap setup key | (empty) |
| `CORS_ALLOWED_ORIGINS` | Allowed CORS origins | `http://localhost:3000,http://localhost:5173` |

## 11. Testing

- Newman collection: `postman/globals/Ricemill project.postman_collection.json`
- Environment: `postman/globals/Ricemill project.postman_environment.json`
- Run script: `postman/run-newman.ps1`
- Test database: `ricemill_test` only (never `rice_mill_db`)
- Current coverage: 28 requests, 107 assertions, 0 failures (Auth + Milling modules)
- Additional modules to be added: Dashboard, Farmer, Procurement, Inventory, Customer, Sales, Accounting.