# Rice Mill Management System — Business Workflow Integration Audit Report

Date: 2026-12-26  
Execution Environment: Windows 11, JDK 21.0.12.1 (`mvnw.cmd -o test`), H2 in-memory MySQL-mode (`jdbc:h2:mem:ricemill_test`) for automated Spring Boot tests; Node / Vite 6.4.6 / TypeScript 5.8.2 for frontend verification.

> **Important Honesty & Scope Note:** This report strictly separates what was **executed and verified** from what was **prepared/syntax-validated but not executed live** in this session (Newman against MySQL `ricemill_test` and interactive browser testing). No credentials were read, printed, guessed, or committed, and the development database (`rice_mill_db`) was never touched.

---

## 1. Execution Summary

| Validation Layer | Command / Tool | Result | Status |
|---|---|---|---|
| Full Backend Test Suite (Service + MockMvc + Repository + Unit) | `.\mvnw.cmd -o test` (JDK 21) | `Tests run: 419, Failures: 0, Errors: 0, Skipped: 4` (4m 01s) | **PASS** |
| Frontend TypeScript Check | `cd frontend && npm run typecheck` (`tsc --noEmit`) | Exit code 0, zero type errors | **PASS** |
| Frontend Production Build | `cd frontend && npm run build` (`tsc -b && vite build`) | Exit code 0, 1722 modules built in 15.39s | **PASS** |
| Postman Collection & Newman Script | Node JSON validator + PowerShell parser (`postman/run-newman.ps1`) | 5 folders, 95 requests, 32 JSON bodies valid (0 errors); PS1 syntax OK | **PASS (static)** |
| Live Newman Run (`ricemill_test` MySQL) | `postman/run-newman.ps1 -Folder "Workflow Audit (E2E)" -GenerateJUnit` | Not executed: backend not running on port 8080 and `DB_PASSWORD` / `RICEMILL_USERNAME` / `RICEMILL_PASSWORD` unset | **NOT EXECUTED (env blocked)** |
| Live Browser E2E Verification | Playwright / Chromium / interactive browser | Not executed: no browser tool or Playwright dependency installed (`@playwright/test` absent) | **NOT EXECUTED (tooling unavailable)** |
| MySQL-Specific Concurrency & Isolation Tests | `-Dmysql.test=true` (4 tests) | Skipped under default H2 profile (`DatabaseIsolationVerificationTest`, `ConcurrentBootstrapIntegrationTest`, `ConcurrentRefreshIntegrationTest`, `RefreshTokenReuseMySQLIntegrationTest`) | **SKIPPED** |

---

## 2. Automated Service-Level Cross-Module Audit Tests

Profile: `@ActiveProfiles("test")` (H2 in-memory `ricemill_test`).

### 2.1 `CrossModuleWorkflowAuditTest` (11/11 PASS, `@Transactional`)

| Scenario | Test Method | Expected Outcome | Actual Outcome | Status |
|---|---|---|---|---|
| A. Farmer procurement, multiple updates & deactivation guard | `scenarioA_farmerProcurementMultipleUpdatesAndDeactivationGuard` | Inactive farmer rejected (`ResourceNotFoundException`); repeated updates create unique short JE suffixes (`-U1`, `-U2`, `<=30` chars), reverse prior JEs, and match `FarmerProcurementSummaryDTO` | All assertions passed | **PASS** |
| B. Procurement → milling → inventory idempotent posting | `scenarioB_procurementToMillingToInventoryIdempotentPosting` | First post books 4 output items (`alreadyPosted=false, itemsPosted=4`); second post is idempotent (`alreadyPosted=true, itemsPosted=0`); exact stock weights match | All assertions passed | **PASS** |
| C. Sales stock, payment & cross-module JE reversal isolation | `scenarioC_salesStockPaymentAndCrossModuleReversalIsolation` | Draft leaves stock/AR untouched; oversell throws `InsufficientStockException`; confirm deducts stock & increases AR; partial payment reduces AR; cancel restores stock & never reverses procurement JE; procurement deactivation never reverses sales JE | All assertions passed | **PASS** |
| D. Trial Balance, P&L & Dashboard consistency | `scenarioD_trialBalanceProfitLossAndDashboardConsistency` | Trial Balance nets to `0.00`; P&L income matches confirmed sales only (excludes `DRAFT`); Dashboard `totalFarmers > activeFarmers` and excludes `DRAFT` revenue | All assertions passed | **PASS** |
| E. Custom milling from farmer-owned paddy & milling charge accounting | `scenarioE_customMillingFarmerOwnedAndChargeAccountingTreatment` | `CUSTOM_MILLING` has `OwnershipType.FARMER_OWNED`, `procurementId=null`, accurate charge/paid/balance/summary; farmer-owned inventory rejected by Sales (`IllegalArgumentException`); zero GL JEs created for milling charges | All assertions passed (GL gap confirmed & logged below) | **PASS** |
| F. Packaging/bag inventory usage & weight-unit guard | `scenarioF_packagingAndBagInventoryUsageAndWeightUnitGuard` | `GUNNY_BAGS` (`BAG`) and `PACKAGING_MATERIALS` (`PIECE`) support stock-in/out; ledger net equals `currentStock`; overdraw throws `InsufficientStockException`; weight-based milling post rejects `BAG`-measured item (`IllegalArgumentException`) | All assertions passed | **PASS** |
| G. Procurement payments & farmer payable reconciliation | `scenarioG_procurementPaymentsAndFarmerPayableReconciliation` | `UNPAID`, `PARTIALLY_PAID`, `PAID` lots aggregate accurately in `FarmerProcurementSummaryDTO`; `getAccountsPayableReconciliation()` matches subledger and GL `AP-001` (`5500.00` → `2000.00` after settlement) | All assertions passed | **PASS** |
| H. Inventory adjustments & ledger consistency | `scenarioH_inventoryAdjustmentsAndLedgerConsistency` | No-op adjustment rejected (`IllegalArgumentException`); upward adjustment allowed above `maximumStockLevel`; downward adjustment updates stock; ledger stores `ADJUSTMENT` rows with `difference.abs()` | All assertions passed (missing direction flag noted below) | **PASS** |
| I. Sales partial/full payment accounting & exactly-once cancellation | `scenarioI_salesPartialFullPaymentAccountingAndExactlyOnceCancellation` | Partial payment → `PARTIALLY_PAID` (`1800` due); final payment → `PAID` (`0` due); overpayment rejected; Trial Balance nets to `0.00`, P&L equals `3000.00` once, `CASH-001=3000.00`, `AR-001=0.00`; cancel restores stock once; repeat cancel throws `IllegalArgumentException` without double restoration | All assertions passed | **PASS** |
| J. Farmer reactivation followed by new procurement | `scenarioJ_farmerReactivationFollowedByProcurementAndSummary` | Deactivated farmer rejected on procurement; reactivation succeeds; duplicate reactivation throws `IllegalStateException`; new procurement succeeds and summary aggregates pre- and post-reactivation records | All assertions passed | **PASS** |
| K. Inactive customer & farmer restrictions | `scenarioK_inactiveCustomerAndFarmerRestrictions` | Inactive farmer rejected on create/update procurement and `CUSTOM_MILLING`; inactive customer rejected on `createOrder` and `confirmOrder` of a previously created `DRAFT` order; stock unchanged | All assertions passed | **PASS** |

### 2.2 `CrossModuleTransactionIntegrityTest` (4/4 PASS, **NO class-level `@Transactional`**)

These tests commit real rows to H2 (and clean up strictly the rows and accounts they create in `@AfterEach`), ensuring Spring's test-rollback harness never hides partial commits.

| Scenario | Test Method | Expected Outcome | Actual Outcome | Status |
|---|---|---|---|---|
| Multi-line sales confirm rollback | `salesConfirmRollback_secondItemInsufficient_rollsBackFirstItemStockAndLedger` | Second item short of stock throws `InsufficientStockException`; first item stock stays `100.000`, zero `SALE` inventory transactions, zero JEs, order remains `DRAFT` (`stockDeducted=false`), customer AR stays `0.00` | All committed-state checks passed | **PASS** |
| Milling post rollback on missing category | `millingPostRollback_missingSecondOutputCategory_rollsBackFirstOutput` | Missing `BROKEN_RICE` item throws `ResourceNotFoundException`; `HEAD_RICE` increment rolls back to `0.000` and zero `MILLING` inventory transactions exist | All committed-state checks passed | **PASS** |
| Duplicate milling post & sales cancel idempotency | `repeatedMillingPostAndSalesCancel_preserveExactStockAndLedgerCounts` | Second milling post returns `alreadyPosted=true` with 1 ledger row; duplicate confirm and duplicate cancel throw `IllegalArgumentException` and preserve exact stock & AR | All committed-state checks passed | **PASS** |
| Non-negative inventory & JE reversal scoping | `inventoryNeverBecomesNegative_andJournalReversalScopedByTypeAndId` | Overdraw and no-op adjustment rejected with stock `>= 0`; reversing `ADJUSTMENT/777` leaves `INCOME/777` unreversed | All committed-state checks passed | **PASS** |

*(During full-suite verification, we also caught and fixed a test-isolation leak in `CrossModuleTransactionIntegrityTest` where seeded `accounts` rows were left behind for `InventoryIntegrationTest`, `MillingIntegrationTest`, `ProcurementIntegrationTest`, and `SalesIntegrationTest`; after tracking and deleting created accounts in `@AfterEach`, the full 419-test suite passed cleanly.)*

---

## 3. Automated HTTP (`MockMvc`) Integration Tests

All executed inside `.\mvnw.cmd -o test` against H2 `ricemill_test`:

| Test Class | Tests | Failures | Errors | Coverage Highlights |
|---|---|---|---|---|
| `FarmerIntegrationTest` | 5 | 0 | 0 | Farmer CRUD, duplicate phone, 404, inactive procurement guard, 400 validation |
| `FarmerReactivationIntegrationTest` | 3 | 0 | 0 | Staff farmer reactivation endpoint, duplicate conflict, subsequent operations |
| `ProcurementIntegrationTest` | 7 | 0 | 0 | Create/update/deactivate procurement, farmer summary, weight/paid validation, date/search queries |
| `MillingIntegrationTest` | 8 | 0 | 0 | Direct & custom milling, remaining weight lock, ownership rules, summaries, soft delete |
| `InventoryIntegrationTest` | 8 | 0 | 0 | Milling output posting, idempotency, stock-in/out/adjust ledger, low stock, deactivated item guard |
| `SalesIntegrationTest` | 25 | 0 | 0 | Draft/confirm/complete/cancel lifecycle, credit limits, prepayments, partial/full payments, duplicate confirm/cancel |
| `AccountingReportIntegrationTest` | 10 | 0 | 0 | Trial Balance, P&L, Cash Flow, AR/AP reconciliation, JE report edge cases |
| `AccountingReversalIntegrationTest` | 1 | 0 | 0 | Full reversal restores account balances |
| `AccountingRollbackIntegrationTest` | 1 | 0 | 0 | Posting failure rolls back status & balances |
| `DashboardControllerTest` / `DashboardServiceImplTest` | 6 / 17 | 0 | 0 | Dashboard HTTP endpoints, date validation, KPI accuracy |
| `AccessPolicyIntegrationTest` | 5 | 0 | 0 | Public farmer registration, removed setup endpoints, role boundaries |
| `FarmerPortalAndOtpIntegrationTest` | 4 | 0 | 0 | Farmer OTP request/verify, `FARMER` portal isolation, staff routes blocked for `FARMER` |
| `StaffLifecycleIntegrationTest` | 3 | 0 | 0 | Admin creates staff (`mustChangePassword=true`), forced password change filter, deactivate/reactivate |
| `SecurityAuthenticationIntegrationTest` | 16 | 0 | 0 | Login, token issuance, invalid credentials, rate limiting |
| `SecurityAuthorizationIntegrationTest` | 12 | 0 | 0 | Role matrix across controllers |
| `SecurityCsrfIntegrationTest` | 5 | 0 | 0 | CSRF enforcement on cookie refresh/logout |
| `SecurityEdgeCaseIntegrationTest` | 9 | 0 | 0 | Token version invalidation, edge cases |
| `SecurityMultiRoleIntegrationTest` | 3 | 0 | 0 | Multi-role access rules |
| `SecurityCookieAttributeIntegrationTest` / `SecureAttribute` | 5 / 1 | 0 | 0 | HttpOnly/SameSite/Secure cookie attributes |
| `BootstrapAdminIntegrationTest` / `MissingKeyTest` | 6 / 1 | 0 | 0 | One-time bootstrap admin with setup key |
| `LegacyAdminRecoveryRunnerTest` | 2 | 0 | 0 | Env-driven one-shot legacy admin recovery |
| `RefreshTokenReuseIntegrationTest` | 1 | 0 | 0 | Refresh token rotation/reuse detection |

---

## 4. Postman Collection & Newman Automation

### Changes Made
- Extended [Ricemill project.postman_collection.json](file:///C:/pranay%20d%20drive/ricemill%20project/rice-mill-management/postman/globals/Ricemill%20project.postman_collection.json) with a new 56-request folder **`Workflow Audit (E2E)`** covering:
  - Auth login, `/api/v1/auth/me`, unauthenticated 401 guard
  - Core account seeding (`INV-001`, `AP-001`, `CASH-001`, `AR-001`, `REV-001`, `ADV-001`)
  - Farmer create → deactivate → procurement rejected (404) → reactivate → duplicate reactivation rejected (409)
  - Procurement create (partial paid) → update v1 → update v2 (unique JE suffix) → farmer procurement summary
  - Custom milling (`FARMER_OWNED`) & direct milling (`MILL_OWNED`)
  - Output item creation + `GUNNY_BAGS` (`BAG`) stock-in, stock-out usage, overdraw rejection, physical adjustment, ledger count check
  - Direct milling output posting (1st call posts 4 items; 2nd call idempotent `alreadyPosted=true`)
  - Customer create → sales order `DRAFT` → confirm → duplicate confirm rejected → partial payment → final full payment → second order cancel → duplicate cancel rejected → customer deactivate → inactive order rejected
  - Accounting, inventory, sales, and farmer procurement reports
  - Dashboard overview, sales, accounting, recent activities, and invalid date-range 400 check
- Fixed two pre-existing bugs in the **`Access Policy`** folder:
  - Replaced double-escaped `\\n` literals in raw JSON bodies with valid JSON.
  - Added `auth: { type: "noauth" }` to unauthenticated/public requests so collection-level Bearer auth is not inadvertently attached.
- Extended [run-newman.ps1](file:///C:/pranay%20d%20drive/ricemill%20project/rice-mill-management/postman/run-newman.ps1) with `-Folder` support and an explicit safety warning for write/audit runs.

### Execution Status & How to Run Live
- Static validation: **PASS** (5 folders, 95 requests, 32 JSON request bodies parsed with 0 errors; `run-newman.ps1` PowerShell syntax valid).
- Live execution against MySQL `ricemill_test`: **NOT EXECUTED** in this session because port `8080` is not running and `DB_PASSWORD`, `RICEMILL_USERNAME`, and `RICEMILL_PASSWORD` are not configured in this shell environment.
- To run against the isolated test DB with CLI + JUnit XML reports:
  ```powershell
  # 1. Start Spring Boot with SPRING_PROFILES_ACTIVE=test against ricemill_test ONLY
  # 2. Export RICEMILL_USERNAME / RICEMILL_PASSWORD in your shell
  powershell -ExecutionPolicy Bypass -File postman/run-newman.ps1 -Folder "Workflow Audit (E2E)" -GenerateJUnit
  ```

---

## 5. Live Frontend Verification Status

### Build & Static Checks (Executed)
- `cd frontend && npm run typecheck` (`tsc --noEmit`): **PASS** (0 errors).
- `cd frontend && npm run build` (`tsc -b && vite build`): **PASS** (1722 modules, 15.39s).

### Live Browser Verification (Not Executed)
- No interactive browser tool or Playwright/Chromium E2E runner is installed in this environment (`frontend/node_modules/@playwright/test` and `playwright` are absent).
- **No browser click-through workflows are claimed as executed.**

### Code-Inspected Route & Readiness Matrix
| Route | Component | Phase Status | Notes |
|---|---|---|---|
| `/login` | `LoginPage` | Live | Staff login, links to Farmer OTP login & public registration |
| `/farmer-registration` | `PublicFarmerRegisterPage` | Live | Public farmer signup only (creates `Farmer`, never a `User`) |
| `/farmer/login` | `FarmerLoginPage` | Live | SMS OTP login flow |
| `/farmer/dashboard` | `FarmerDashboardPage` | Live | `FARMER`-only portal (profile, overview, procurements, milling, payments tabs; loading/empty/error states) |
| `/force-password-change` | `ForcePasswordChangePage` | Live | Redirect target from `ProtectedRoute` when `user.mustChangePassword === true` |
| `/dashboard` | `DashboardPage` | Live | Operational KPIs and recent activities |
| `/farmers`, `/farmers/:id` | `FarmersPage`, `FarmerDetailPage` | Live | Search, status filter, create/edit modal, deactivate/reactivate dialogs |
| `/users` | `UsersPage` | Live | `ADMIN`-only staff provisioning, role change, temp password reset, deactivate/reactivate |
| `/profile` | `ProfilePage` | Live | Account profile & password change |
| `/procurements`, `/milling`, `/inventory`, `/customers`, `/sales`, `/accounting`, `/reports` | `ModulePlaceholderPage` | **Planned (Placeholder)** | Navigation, route protection, and role guards are wired, but full CRUD/filter UIs are not yet built |

---

## 6. Discovered Limitations & Follow-Up Recommendations

1. **Milling charges are not posted to the General Ledger:** `MillingBatchServiceImpl` computes `totalMillingCharge`, `paidAmount`, `balanceAmount`, and `paymentStatus` on `milling_batches`, but does not inject `JournalEntryService` or create journal entries. Verified in `scenarioE_customMillingFarmerOwnedAndChargeAccountingTreatment`.
2. **Milling-to-inventory posting lacks ownership check:** `MillingInventoryServiceImpl.postMillingBatchOutput` posts outputs of any active batch to the first active item for each category without rejecting `CUSTOM_MILLING` (`FARMER_OWNED`) batches. Consider enforcing ownership separation before enabling custom milling posting in production UI.
3. **Inventory adjustment ledger lacks signed direction:** `InventoryServiceImpl.adjustStock` stores `difference.abs()` with `TransactionType.ADJUSTMENT` and no signed delta / direction field, so upward vs. downward adjustments must be inferred from notes or running balance.
4. **Silent customer balance skip on inactive customers:** In `SalesServiceImpl.recordPayment` and `cancelOrder`, `customerRepository.findByIdAndActiveTrueForUpdate(...).orElse(null)` silently skips updating `outstandingBalance` if a customer is deactivated while holding confirmed orders.
5. **Pre-existing Postman collection bugs fixed:** Double-escaped `\\n` JSON bodies and missing `noauth` overrides in `Access Policy` were corrected in this audit. Note that the `Auth` folder logs out mid-collection, so running the entire collection sequentially without `--folder` will invalidate `accessToken` before later folders unless those folders re-authenticate (the new `Workflow Audit (E2E)` folder starts with its own `Audit Login (ADMIN)` request).
6. **Frontend Phase 2 modules:** Procurement, Milling, Inventory, Customers, Sales, Accounting, and Reports screens are still placeholders in the React app and will need live UI verification once implemented.
7. **Live Newman & browser E2E pending environment setup:** Provide `DB_PASSWORD` / `RICEMILL_*` credentials for `ricemill_test` to run Newman live, and add Playwright if automated browser E2E coverage is desired.
