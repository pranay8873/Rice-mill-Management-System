# Rice Mill Management System

Full-stack ERP for a Rice Mill Management System built with a **Java 21 / Spring Boot 3.5.16** REST API backend and a **React 19 / TypeScript / Vite / Tailwind CSS v4** frontend (`frontend/`).

## Modules Overview

### Backend Modules (`src/main/java/com/ricemill/management/`)

| Module | Package | Capabilities |
|---|---|---|
| **Security & Auth** | `security` | JWT access tokens (in-memory on client), HttpOnly rotating refresh tokens with reuse detection, CSRF double-submit cookie on refresh/logout, login rate limiting, token versioning, BCrypt hashing, `ADMIN`-only user management, and Farmer OTP login/registration |
| **Dashboard** | `dashboard` | Live overview KPIs, procurement, milling, inventory, sales, role-restricted accounting snapshot, and recent activities |
| **Farmers** | `farmer` | Farmer master records (`FRM000001`, ...), duplicate-phone protection, search, soft deactivation/reactivation, and farmer portal endpoints |
| **Procurement** | `procurement` | Direct paddy purchases (`PROC-YYYY-NNNN`), `BigDecimal` net weight/total/balance/payment status calculations, farmer/date queries, and farmer procurement summaries |
| **Milling** | `milling` | Direct procurement (`MILL_OWNED`) and custom milling (`FARMER_OWNED`) batches (`MILL-YYYY-NNNN`), output/loss/charge calculations, over-processing guards, and farmer/procurement summaries |
| **Inventory** | `inventory` | Item master (`ITM000001`, ...), stock-in/out/adjustment operations backed by an immutable `inventory_transactions` ledger, low-stock checks, and idempotent milling-to-inventory posting |
| **Customers** | `customer` | Wholesale, retail, and distributor customer accounts, search by name/phone/type/city, soft deactivation, and account balances |
| **Sales** | `sales` | Sales order lifecycle (`DRAFT` → confirm → complete / cancel) with stock deduction/restoration, auto-generated order numbers (`SO000001`, ...), and payment recording (`UNPAID` / `PARTIALLY_PAID` / `PAID`) |
| **Accounting** | `accounting` | Chart of Accounts, double-entry Journal Entries (post/reverse/balanced checks), Expenses (draft/edit/post), Financial Transactions (`INCOME`, `EXPENSE`, `TRANSFER`), and accounting report services |
| **Reports** | `reports` | Inventory, sales, farmer/procurement, milling, and accounting reports (Profit & Loss, Cash Flow, Trial Balance, Account Balance, Journal Entry, AR & AP) |

### Frontend Modules (`frontend/src/`)

| Route | Module | Status | Access |
|---|---|---|---|
| `/login`, `/farmer/login`, `/farmer-registration`, `/force-password-change` | Auth & Farmer Onboarding | Live | Public / Authenticated |
| `/farmer/dashboard` | Farmer Portal | Live | `FARMER` |
| `/dashboard` | Dashboard | Live | All staff roles (Accounting KPIs: `ADMIN`, `MANAGER`, `ACCOUNTANT`) |
| `/farmers`, `/farmers/:id` | Farmers | Live | All staff roles |
| `/procurements`, `/procurements/:id` | Procurements | Live | All staff roles |
| `/milling`, `/milling/:id` | Milling Batches | Live | All staff roles |
| `/inventory`, `/inventory/:id` | Inventory | Live | All staff roles |
| `/customers`, `/customers/:id` | Customers | Live | All staff roles |
| `/sales`, `/sales/:id` | Sales Orders | Live | All staff roles |
| `/accounting`, `/accounting/accounts/:id`, `/accounting/journal-entries/:id` | Accounting (Overview, Chart of Accounts, Journal Entries, Expenses, Transactions, Statements) | Live | View: `ADMIN`, `MANAGER`, `ACCOUNTANT` · Write: `ADMIN`, `ACCOUNTANT` |
| `/reports` | Standalone Reports | Planned | All staff roles |
| `/users` | User Management | Live | `ADMIN` only |
| `/profile` | Account & Security | Live | Authenticated staff |

## Technology Stack

### Backend
- **Java 21** & **Spring Boot 3.5.16**
- **Spring Web**, **Spring Data JPA / Hibernate**, **Spring Security**
- **JWT** (`io.jsonwebtoken:jjwt` 0.12.6)
- **MySQL 8.x** (runtime database) & **H2** (in-memory database for tests)
- **Jakarta Validation**, **Lombok**, **ModelMapper 3.2.8**
- **JUnit 5**, **Mockito**, **MockMvc**

### Frontend (`frontend/`)
- **React 19**, **TypeScript 5.8**, **Vite 6**
- **React Router 7**, **Axios 1.8**, **Tailwind CSS 4**, **Lucide React**

## Project Structure

```text
rice-mill-management/
├── src/
│   ├── main/java/com/ricemill/management/
│   │   ├── accounting/      # Chart of accounts, journal entries, expenses, transactions, report services
│   │   ├── common/          # ApiResponse envelope, exceptions, GlobalExceptionHandler
│   │   ├── config/          # Shared Spring configuration
│   │   ├── customer/        # Customer management
│   │   ├── dashboard/       # Operational & accounting dashboard endpoints
│   │   ├── farmer/          # Farmer management & farmer portal
│   │   ├── inventory/       # Stock items, transactions ledger, milling posting
│   │   ├── milling/         # Direct & custom milling batches
│   │   ├── procurement/     # Paddy purchases
│   │   ├── reports/         # REST controllers for operational & accounting reports
│   │   ├── sales/           # Sales orders & payments
│   │   └── security/        # JWT, refresh tokens, CSRF, rate limiting, users
│   └── test/java/com/ricemill/management/
│       └── ...              # Unit, MVC slice, repository, mapper, security & integration tests
├── frontend/
│   ├── src/
│   │   ├── api/             # Axios client (in-memory JWT + single-flight refresh) & module APIs
│   │   ├── components/      # Layout, auth guards, UI primitives & module modals/badges
│   │   ├── config/          # env.ts (API endpoints), navigation.ts (RBAC sidebar)
│   │   ├── context/         # AuthContext, ToastContext
│   │   ├── hooks/           # Shared React hooks
│   │   ├── lib/             # CSRF helper, error normalization, INR/date formatting, token store
│   │   ├── pages/           # Route-level pages (lazy-loaded)
│   │   └── types/           # TypeScript contracts matching backend DTOs
│   ├── .env.example
│   ├── package.json
│   └── vite.config.ts       # Proxies /api -> http://localhost:8080 in dev
├── docs/                    # Architecture, integration, security & SQL migration guides
├── postman/                 # Postman collection, environment & Newman runner
├── pom.xml
└── mvnw / mvnw.cmd
```

## Security Model

- **Staff roles:** `ADMIN`, `MANAGER`, `ACCOUNTANT`, `OPERATOR` (plus `FARMER` for the OTP-based Farmer Portal).
- **Auth endpoints:** `POST /api/v1/auth/login`, `/refresh`, `/logout`, `/change-password`, `GET /api/v1/auth/me`, plus `POST /api/v1/auth/farmer/request-otp` and `/verify-otp`.
- **User management (`ADMIN` only):** `/api/v1/users` (`POST`, `GET`, `PUT`, `deactivate`, `activate`, `reset-password`, `role`).
- **Token handling:** short-lived Bearer JWT kept in memory on the frontend; HttpOnly rotating refresh cookie with reuse detection and SHA-256 server storage.
- **CSRF & lockout:** `X-XSRF-TOKEN` cookie/header on cookie-authenticated refresh/logout requests and login rate limiting (5 failed attempts → 15-minute lockout).

## Prerequisites

- **JDK 21** (`java -version`)
- **MySQL 8.x** running on port `3306`
- **Node.js** & **npm** (for `frontend/`)
- No global Maven install needed (use `./mvnw` or `mvnw.cmd`)

## Getting Started

### 1. Database Setup (MySQL)

Create the database once (Hibernate updates tables in dev; see `docs/migrations/` and `docs/sql/` for SQL scripts and manual migrations):

```sql
CREATE DATABASE rice_mill_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

Set backend environment variables:

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/rice_mill_db?...` | JDBC connection URL |
| `DB_USERNAME` | `root` | Database username |
| `DB_PASSWORD` | *(empty)* | Database password (never commit secrets) |

### 2. Run the Backend (`http://localhost:8080`)

Git Bash / Linux / macOS:

```bash
export DB_URL='jdbc:mysql://localhost:3306/rice_mill_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
export DB_USERNAME='ricemill'
export DB_PASSWORD='change-me'
./mvnw spring-boot:run
```

Windows PowerShell:

```powershell
$env:DB_USERNAME="ricemill"
$env:DB_PASSWORD="change-me"
.\mvnw.cmd spring-boot:run
```

### 3. Run the Frontend (`http://localhost:5173`)

```bash
cd frontend
cp .env.example .env   # optional; defaults proxy /api -> http://localhost:8080
npm install
npm run dev
```

Useful frontend commands:

```bash
npm run typecheck      # tsc --noEmit
npm run build          # tsc -b && vite build
npm run preview        # preview production build on port 4173
```

Leaving `VITE_API_BASE_URL` empty in local development routes requests through the Vite dev proxy (`/api` → `VITE_DEV_PROXY_TARGET`, default `http://localhost:8080`) so cookies stay same-origin.

## Key API Base Paths

| Area | Base Path |
|---|---|
| Authentication | `/api/v1/auth` |
| Dashboard | `/api/v1/dashboard` |
| Farmers & Farmer Portal | `/api/v1/farmers`, `/api/v1/farmer-portal`, `/api/v1/public/farmers/register` |
| Procurements | `/api/v1/procurements` |
| Milling Batches | `/api/v1/milling-batches` |
| Inventory | `/api/v1/inventory/items`, `/api/v1/inventory/milling-batches/{id}/post` |
| Customers | `/api/v1/customers` |
| Sales Orders | `/api/v1/sales/orders` |
| Accounting | `/api/v1/accounting/accounts`, `/journal-entries`, `/expenses`, `/transactions` |
| Reports | `/api/v1/reports` (`/inventory`, `/sales`, `/accounting/{profit-loss,cash-flow,trial-balance,account-balance,journal-entry,receivables,payables}`) |
| Users (`ADMIN`) | `/api/v1/users` |

All monetary and weight calculations use `BigDecimal` (`HALF_UP` rounding) and return the standard `ApiResponse` envelope.

## Automated Tests

Tests run against an isolated in-memory H2 database (`src/test/resources/application-test.yml`, MySQL compatibility mode) and never touch the development MySQL database.

```bash
./mvnw clean compile
./mvnw test
./mvnw clean verify
```

## Documentation

Additional project guides live under `docs/`:

- `docs/api_integration_reference.md` — full endpoint & role reference
- `docs/api_coverage_inventory.md` — API coverage inventory
- `docs/bootstrap_admin.md` — initial admin bootstrap guide
- `docs/csrf_frontend_integration.md` — CSRF cookie/header flow
- `docs/login_rate_limiting.md` — lockout behavior
- `docs/production_deployment.md` — deployment guidance
- `docs/token_version_migration.md` — token versioning migration notes
- `docs/integration_audit_report.md` — cross-module integration audit
- `docs/migrations/` & `docs/sql/` — SQL migration and seed scripts

## Roadmap

- Dedicated standalone `/reports` page in the frontend
- Pagination and sorting improvements for large list endpoints
- Managed schema migrations (Flyway) for production environments
- Procurement partial payment history & richer stock valuation reports
- Testcontainers-based integration tests

## License

This project is for learning and internal development purposes.
