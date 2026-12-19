# Rice Mill Management System

A production-style backend foundation for a Rice Mill Management System, built as a learning project with Java 21 and Spring Boot 3. The project currently covers **project initialization**, the **Farmer Management module**, the **Procurement module** (direct paddy purchases from farmers), the **Milling module** (converting paddy into rice and by-products), the **Inventory module** (stock of paddy, rice products, by-products and packing material, fed automatically by milling output), the **Sales module** (draft → confirm → complete/cancel order lifecycle with stock deduction/restoration and payment recording), and the **Reports & Dashboard module** (operational, inventory, sales, procurement, milling and financial reports).

## Features

- Register, retrieve, update and deactivate farmers.
- Soft deletion: deactivated farmers stay in the database and are excluded by the active list.
- Auto-generated, human-readable farmer codes (`FRM000001`, `FRM000002`, ...).
- Duplicate phone number protection at both the service and database level.
- Bean Validation on all incoming requests.
- Consistent success/error response envelope.
- Centralized exception handling with no internal details leaked to clients.
- Automatic `createdAt` / `updatedAt` timestamps via JPA lifecycle callbacks.
- Record paddy procurements against a farmer with automatic net weight, total amount, balance and payment status calculation using `BigDecimal`.
- Auto-generated, year-scoped procurement codes (`PROC-2026-0001`, `PROC-2026-0002`, ...).
- Procurement queries by farmer, date range and farmer name, plus an aggregated farmer summary (count, net weight, total amount, paid and outstanding balance).
- Record milling batches in two modes: **direct procurement** (mill-owned paddy) and **custom milling** (farmer-owned paddy, mill charges a fee).
- Automatic total output, processing loss, milling charge, balance and payment status calculation.
- Ownership separation (`MILL_OWNED` vs `FARMER_OWNED`) and a hard limit that prevents processing more paddy than a procurement delivered.
- Auto-generated, year-scoped batch codes (`MILL-2026-0001`, ...).
- Milling queries by farmer, procurement, date range and farmer name, plus an aggregated farmer milling summary.
- Inventory item master data (code, name, category, unit, stock levels, valuation) with auto-generated `ITM000001` codes and duplicate-code protection.
- Stock-in, stock-out and count-adjustment operations that always write a movement to an immutable `inventory_transactions` ledger, so stock and history can never disagree.
- Negative stock, zero/negative quantities and stock-outs beyond availability are rejected; low stock items are reported against their reorder point.
- Idempotent milling → inventory posting: a batch's head rice, broken rice, bran and husk are added to their category items exactly once, even if the call is retried.
- Comprehensive automated tests (unit, MVC slice, JPA repository, mapper and integration) running against an isolated in-memory H2 database.
- Sales order lifecycle (draft → confirm → complete/cancel) with stock deduction on confirmation and stock restoration exactly once on cancellation.
- Order numbers auto-generated as `SO000001`, `SO000002`, ...; payments recorded with auto-updated payment status (`UNPAID` / `PARTIALLY_PAID` / `PAID`).
- **Reports & Dashboard module** (new): operational, inventory, sales, procurement, milling and financial reports with 25+ REST endpoints under `/api/v1/reports`.

## Technology Stack

| Technology | Version / Purpose |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.16 |
| Maven | 3.10.x (via Maven Wrapper) |
| Spring Web | REST controllers |
| Spring Data JPA + Hibernate | Persistence |
| MySQL | 8.x development database |
| H2 | In-memory database for repository/integration tests only |
| Jakarta Validation | Request validation |
| Lombok | Boilerplate reduction |
| ModelMapper | DTO ↔ entity mapping |
| JUnit 5 / Mockito / MockMvc | Automated tests |
| Spring Boot DevTools | Automatic restart during development |

## Security

JWT-based authentication and authorization is included:

- Roles: `ADMIN`, `MANAGER`, `ACCOUNTANT`, `OPERATOR` (many-to-many via `user_roles`).
- Auth endpoints: `POST /api/v1/auth/login`, `/refresh`, `/logout`; `GET /api/v1/auth/me`; `POST /api/v1/auth/change-password`.
- User management (ADMIN-only): `POST/GET/GET{id}/PUT/PATCH deactivate/PATCH role/PATCH reset-password` under `/api/v1/users`.
- BCrypt password hashing; 15-min access tokens; 7-day refresh tokens (stored as SHA-256 hashes).
- Refresh token rotation with reuse detection; logout revokes; password change revokes all refresh tokens.
- HttpOnly, Secure, SameSite cookies for browser refresh tokens; CSRF protection on refresh/logout.
- Method-level `@PreAuthorize` on every controller per the authorization matrix.
- 37 security integration tests (H2, real filters).

## Project Structure

```text
rice-mill-management/
├── src/main/java/com/ricemill/management/
│   ├── RiceMillManagementApplication.java
│   ├── config/
│   │   └── ModelMapperConfig.java
│   ├── common/
│   │   ├── exception/
│   │   │   ├── ResourceNotFoundException.java
│   │   │   ├── DuplicatePhoneNumberException.java
│   │   │   └── GlobalExceptionHandler.java
│   │   └── response/
│   │       └── ApiResponse.java
│   ├── farmer/
│   │   ├── controller/FarmerController.java
│   │   ├── service/FarmerService.java
│   │   ├── service/FarmerServiceImpl.java
│   │   ├── repository/FarmerRepository.java
│   │   ├── entity/Farmer.java
│   │   ├── dto/request/FarmerRequestDTO.java
│   │   ├── dto/response/FarmerResponseDTO.java
│   │   └── mapper/FarmerMapper.java
│   ├── procurement/
│   │   ├── controller/ProcurementController.java
│   │   ├── service/ProcurementService.java
│   │   ├── service/impl/ProcurementServiceImpl.java
│   │   ├── repository/ProcurementRepository.java
│   │   ├── entity/Procurement.java
│   │   ├── enums/PaymentStatus.java
│   │   ├── dto/request/ProcurementRequestDTO.java
│   │   ├── dto/response/ProcurementResponseDTO.java
│   │   ├── dto/response/FarmerProcurementSummaryDTO.java
│   │   └── mapper/ProcurementMapper.java
│   ├── milling/
│   │   ├── controller/MillingBatchController.java
│   │   ├── service/MillingBatchService.java
│   │   ├── service/impl/MillingBatchServiceImpl.java
│   │   ├── repository/MillingBatchRepository.java
│   │   ├── entity/MillingBatch.java
│   │   ├── enums/MillingType.java
│   │   ├── enums/OwnershipType.java
│   │   ├── dto/request/MillingBatchRequestDTO.java
│   │   ├── dto/response/MillingBatchResponseDTO.java
│   │   ├── dto/response/FarmerMillingSummaryDTO.java
│   │   └── mapper/MillingBatchMapper.java
│   ├── inventory/
│   │   ├── controller/InventoryController.java
│   │   ├── controller/MillingInventoryController.java
│   │   ├── service/InventoryService.java
│   │   ├── service/MillingInventoryService.java
│   │   ├── service/impl/InventoryServiceImpl.java
│   │   ├── service/impl/MillingInventoryServiceImpl.java
│   │   ├── repository/InventoryItemRepository.java
│   │   ├── repository/InventoryTransactionRepository.java
│   │   ├── entity/InventoryItem.java
│   │   ├── entity/InventoryTransaction.java
│   │   ├── enums/InventoryCategory.java
│   │   ├── enums/UnitOfMeasurement.java
│   │   ├── enums/TransactionType.java
│   │   ├── enums/ReferenceType.java
│   │   ├── dto/request/InventoryItemRequestDTO.java
│   │   ├── dto/request/StockOperationRequestDTO.java
│   │   ├── dto/request/StockAdjustmentRequestDTO.java
│   │   ├── dto/response/InventoryItemResponseDTO.java
│   │   ├── dto/response/InventoryTransactionResponseDTO.java
│   │   ├── dto/response/StockUpdateResponseDTO.java
│   │   ├── dto/response/MillingBatchInventoryResponseDTO.java
│   │   ├── mapper/InventoryItemMapper.java
│   │   └── mapper/InventoryTransactionMapper.java
│   ├── sales/
│   │   ├── controller/SalesController.java
│   │   ├── service/SalesService.java
│   │   ├── service/impl/SalesServiceImpl.java
│   │   ├── repository/SalesOrderRepository.java
│   │   ├── repository/SalesOrderItemRepository.java
│   │   ├── entity/SalesOrder.java
│   │   ├── entity/SalesOrderItem.java
│   │   ├── enums/SalesOrderStatus.java
│   │   ├── enums/PaymentStatus.java
│   │   ├── dto/request/SalesOrderRequestDTO.java
│   │   ├── dto/request/SalesOrderItemRequestDTO.java
│   │   ├── dto/request/SalesOrderUpdateDTO.java
│   │   ├── dto/request/SalesPaymentRequestDTO.java
│   │   ├── dto/response/SalesOrderResponseDTO.java
│   │   ├── dto/response/SalesOrderItemResponseDTO.java
│   │   ├── dto/response/SalesOrderSummaryDTO.java
│   │   ├── mapper/SalesOrderMapper.java
│   │   └── mapper/SalesOrderItemMapper.java
│   ├── reports/          <-- NEW: Reports & Dashboard module
│   │   ├── controller/AccountingReportController.java
│   │   ├── controller/FarmerProcurementReportController.java
│   │   ├── controller/InventoryReportController.java
│   │   ├── controller/ReportsController.java
│   │   ├── controller/SalesReportController.java
│   │   ├── service/report/AccountingReportService.java
│   │   ├── service/report/FarmerProcurementReportService.java
│   │   ├── service/report/InventoryReportService.java
│   │   ├── service/report/MillingBatchReportService.java
│   │   ├── service/report/SalesReportService.java
│   │   ├── dto/report/AccountingReportDTOs.java
│   │   ├── dto/report/FarmerProcurementReportDTO.java
│   │   ├── dto/report/InventoryReportDTOs.java
│   │   ├── dto/report/SalesReportDTOs.java
│   │   ├── service/report/impl/AccountingReportServiceImpl.java
│   │   ├── service/report/impl/FarmerProcurementReportServiceImpl.java
│   │   ├── service/report/impl/InventoryReportServiceImpl.java
│   │   ├── service/report/impl/MillingBatchReportServiceImpl.java
│   │   ├── service/report/impl/SalesReportServiceImpl.java
│   │   └── repository/SalesOrderRepository.java  (added query methods)
│   └── ...
├── src/main/resources/application.yml
├── src/test/java/com/ricemill/management/
│   ├── farmer/{controller,service,repository,mapper}/
│   ├── procurement/{controller,service,repository,mapper}/
│   ├── milling/{controller,service,repository,mapper}/
│   ├── inventory/{controller,service,repository,mapper}/
│   ├── sales/{controller,service,repository,mapper}/
│   ├── reports/          <-- NEW: Report service/tests
│   └── integration/{Farmer,Procurement,Milling,Inventory,Sales}IntegrationTest.java
├── src/test/resources/application-test.yml
├── pom.xml
├── mvnw / mvnw.cmd
├── .gitignore
└── README.md
```

## Architecture: What Each Layer Does

The code follows a classic layered architecture. Each layer has one reason to change:

| Layer | Responsibility | Why it exists |
|---|---|---|
| **Controller** | Maps HTTP verbs/paths to service calls, applies `@Valid`, chooses status codes | Keeps HTTP details out of business logic. Controllers should stay thin. |
| **Service** | Business rules: duplicate phone checks, code generation, soft deletion, transactions | The heart of the application. Independent of HTTP and easily unit-testable. |
| **Repository** | Database access through Spring Data JPA derived queries | Removes boilerplate SQL/DAO code while keeping persistence behind an interface. |
| **Entity** | Persistent database model with JPA annotations and table constraints | Describes storage, not the public API. |
| **DTO (request/response)** | Explicit API input/output contracts | Prevents over-posting, hides internal fields, and lets the API evolve independently. |
| **Mapper** | Converts entity ↔ DTO using ModelMapper plus normalization | One place for mapping decisions; the service never hand-writes field copying. |
| **Common** | `ApiResponse`, custom exceptions, `GlobalExceptionHandler` | Guarantees consistent responses and error handling across all modules. |
| **Config** | Shared beans such as `ModelMapper` | Centralizes framework configuration. |

Important Java/Spring concepts demonstrated:

- **Constructor injection** via Lombok `@RequiredArgsConstructor` — dependencies are `final` and the class is easy to test without reflection.
- **Interfaces for services** — the controller depends on behavior, not implementation.
- **`@Transactional`** — write methods run in one transaction; class-level `readOnly = true` is overridden on write methods. This keeps reads efficient and writes atomic.
- **JPA lifecycle callbacks** (`@PrePersist`, `@PreUpdate`) — timestamps are set once at insert and refreshed on every update.
- **Bean Validation** — `@NotBlank`, `@Pattern`, `@Size` are declarative rules evaluated before the controller body runs.
- **`@RestControllerAdvice`** — one exception handler for all controllers.
- **Derived query methods** — Spring Data derives SQL from method names such as `existsByPhoneNumberAndIdNot`.
- **`Optional`** — explicit handling of "maybe absent" instead of returning `null`.
- **Streams and records-friendly DTOs** — `stream().map(...).toList()` for clean collection conversion.
- **`BigDecimal`** is the intended type for all monetary values in later modules; never `double`.

## Procurement Module

Each procurement record is one paddy purchase from a farmer. All amounts and weights use `BigDecimal`; nothing is computed on the client.

## Milling Module

## Inventory Module

## Sales Module

## Reports & Dashboard Module

The Reports & Dashboard module provides consolidated reports from all existing modules. It includes 25+ REST endpoints under `/api/v1/reports`:

### Dashboard Overview
- `GET /api/v1/reports/dashboard` - Overall dashboard metrics
- `GET /api/v1/reports/dashboard/summary` - Key metrics summary

### Farmer & Procurement Reports
- `GET /api/v1/reports/farmer-procurement/summary/{farmerId}` - Farmer procurement summary
- `GET /api/v1/reports/farmer-procurement/by-date-range` - Procurements by date range

### Milling Reports
- `GET /api/v1/reports/milling/summary/{batchId}` - Milling batch summary
- `GET /api/v1/reports/milling/production` - Milling production summary
- `GET /api/v1/reports/milling/batch-wise` - Batch-wise production report

### Inventory Reports
- `GET /api/v1/reports/inventory/summary` - Inventory summary
- `GET /api/v1/reports/inventory/low-stock` - Low stock items

### Sales & Customer Reports
- `GET /api/v1/reports/sales/summary` - Sales summary
- `GET /api/v1/reports/sales/outstanding` - Outstanding orders
- `GET /api/v1/reports/sales/payment-status` - Order payment status

### Accounting & Financial Reports
- `GET /api/v1/reports/accounting/profit-loss` - Profit & Loss statement
- `GET /api/v1/reports/accounting/cash-flow` - Cash flow summary
- `GET /api/v1/reports/accounting/trial-balance` - Trial Balance
- `GET /api/v1/reports/accounting/account-balance` - Account balance report
- `GET /api/v1/reports/accounting/journal-entry` - Journal Entry report
- `GET /api/v1/reports/accounting/receivables` - Accounts Receivable
- `GET /api/v1/reports/accounting/payables` - Accounts Payable

All endpoints use `BigDecimal` with `HALF_UP` rounding and follow the existing `ApiResponse` format.

## Automated Tests

Tests are split by layer so a failure points at one place:

```text
src/test/java/com/ricemill/management/
├── farmer/
│   ├── controller/FarmerControllerTest.java          (@WebMvcTest)
│   ├── service/FarmerServiceImplTest.java            (JUnit 5 + Mockito)
│   ├── repository/FarmerRepositoryTest.java          (@DataJpaTest)
│   └── mapper/FarmerMapperTest.java
├── procurement/
│   ├── controller/ProcurementControllerTest.java
│   ├── service/ProcurementServiceImplTest.java
│   ├── repository/ProcurementRepositoryTest.java
│   └── mapper/ProcurementMapperTest.java
├── milling/
│   ├── controller/MillingBatchControllerTest.java
│   ├── service/MillingBatchServiceImplTest.java
│   ├── repository/MillingBatchRepositoryTest.java
│   └── mapper/MillingBatchMapperTest.java
├── inventory/
│   ├── controller/InventoryControllerTest.java
│   ├── controller/MillingInventoryControllerTest.java
│   ├── service/InventoryServiceImplTest.java
│   ├── service/MillingInventoryServiceImplTest.java
│   ├── repository/InventoryItemRepositoryTest.java
│   └── mapper/InventoryItemMapperTest.java
├── reports/              <-- NEW: Report service/tests
│   ├── AccountingReportServiceTest.java
│   ├── FarmerProcurementReportServiceTest.java
│   ├── InventoryReportServiceTest.java
│   ├── MillingBatchReportServiceTest.java
│   └── SalesReportServiceTest.java
└── integration/
    ├── FarmerIntegrationTest.java
    ├── ProcurementIntegrationTest.java
    ├── MillingIntegrationTest.java
    └── InventoryIntegrationTest.java
```

- **Service tests** mock repositories with `@Mock`/`@InjectMocks` and verify business rules and calculations.
- **Controller tests** use `@WebMvcTest` + MockMvc to verify status codes, validation errors, `ApiResponse` structure and exception mapping without a database.
- **Repository tests** use `@DataJpaTest` against real H2 tables to verify derived queries, aggregates and unique constraints.
- **Integration tests** run the whole stack (`@SpringBootTest` + MockMvc) through the real HTTP, service, mapping and persistence layers, with each test rolled back.

All database tests use the `test` profile (`src/test/resources/application-test.yml`), which points at an in-memory H2 database in MySQL compatibility mode (`create-drop`). The development MySQL database is never read or modified by a test run.

```bash
./mvnw clean compile   # main + test sources
./mvnw clean test      # 257+ tests
./mvnw clean verify    # build + all tests
```

## Prerequisites

- JDK 21 (`java -version`)
- MySQL 8 running locally on port 3306
- No global Maven required — the project includes the Maven Wrapper

## MySQL Database Setup

Create the database once (Hibernate creates/updates the tables):

```sql
CREATE DATABASE rice_mill_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

Optionally create a dedicated user instead of using `root`:

```sql
CREATE USER 'ricemill'@'localhost' IDENTIFIED BY 'change-me';
GRANT ALL PRIVILEGES ON rice_mill_db.* TO 'ricemill'@'localhost';
FLUSH PRIVILEGES;
```

The application reads credentials from environment variables:

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/rice_mill_db?...` | JDBC URL |
| `DB_USERNAME` | `root` | Database user |
| `DB_PASSWORD` | *(empty)* | Database password — never commit it |

Example (Git Bash / Linux / macOS):

```bash
export DB_URL='jdbc:mysql://localhost:3306/rice_mill_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
export DB_USERNAME='ricemill'
export DB_PASSWORD='change-me'
./mvnw spring-boot:run
```

Example (Windows CMD):

```bat
set DB_USERNAME=ricemill
set DB_PASSWORD=change-me
mvnw.cmd spring-boot:run
```

Or run the packaged JAR:

```bash
./mvnw clean package
java -jar target/rice-mill-management-0.0.1-SNAPSHOT.jar
```

The API starts at `http://localhost:8080`. `spring.jpa.hibernate.ddl-auto=update` is convenient for development; use a migration tool such as Flyway for production.

## API Endpoints

Base URL: `http://localhost:8080/api/v1/farmers`

| Method | Path | Description | Success |
|---|---|---|---|
| POST | `/api/v1/farmers` | Register a farmer | `201 Created` |
| GET | `/api/v1/farmers/{id}` | Get one farmer | `200 OK` |
| GET | `/api/v1/farmers` | Get all farmers | `200 OK` |
| PUT | `/api/v1/farmers/{id}` | Update editable details | `200 OK` |
| PATCH | `/api/v1/farmers/{id}/deactivate` | Soft-delete a farmer | `200 OK` |
| GET | `/api/v1/farmers/search?name=Ravi` | Search by name (case-insensitive, partial) | `200 OK` |
| GET | `/api/v1/farmers/active` | Get only active farmers | `200 OK` |

## Business Rules

1. `farmerCode` is generated by the server and is immutable.
2. Phone numbers are unique across farmers, including inactive ones.
3. A missing farmer always produces `404`, never a silent `null`.
4. `PATCH /{id}/deactivate` sets `active = false`; the row is preserved.
5. `PUT /{id}` cannot change `id`, `farmerCode`, `createdAt`, `active` or `updatedAt`.
6. Search is case-insensitive and matches any part of the name.
7. Deactivation is idempotent — calling it twice returns the inactive farmer.

## Roadmap

- Spring Security + JWT authentication and role-based authorization.
- Procurement payments ledger and partial payment history.
- Accounting module (already implemented in Reports & Dashboard).
- Stock valuation reports (FIFO/average cost) built on the transaction ledger.
- Pagination and sorting for list endpoints.
- Flyway database migrations.
- Integration tests with Testcontainers.

## License

This project is for learning and internal development purposes.