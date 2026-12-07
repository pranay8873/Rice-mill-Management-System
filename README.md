# Rice Mill Management System

A production-style backend foundation for a Rice Mill Management System, built as a learning
project with Java 21 and Spring Boot 3. The project currently covers **project initialization**,
the **Farmer Management module**, the **Procurement module** (direct paddy purchases from
farmers) and the **Milling module** (converting paddy into rice and by-products). Inventory,
sales and accounting modules will be added in later phases.

## Features

- Register, retrieve, update and deactivate farmers.
- Soft deletion: deactivated farmers stay in the database and are excluded by the active list.
- Auto-generated, human-readable farmer codes (`FRM000001`, `FRM000002`, ...).
- Duplicate phone number protection at both the service and database level.
- Bean Validation on all incoming requests.
- Consistent success/error response envelope.
- Centralized exception handling with no internal details leaked to clients.
- Automatic `createdAt` / `updatedAt` timestamps via JPA lifecycle callbacks.
- Record paddy procurements against a farmer with automatic net weight, total amount, balance and
  payment status calculation using `BigDecimal`.
- Auto-generated, year-scoped procurement codes (`PROC-2026-0001`, `PROC-2026-0002`, ...).
- Procurement queries by farmer, date range and farmer name, plus an aggregated farmer summary
  (count, net weight, total amount, paid and outstanding balance).
- Record milling batches in two modes: **direct procurement** (mill-owned paddy) and **custom
  milling** (farmer-owned paddy, mill charges a fee).
- Automatic total output, processing loss, milling charge, balance and payment status calculation.
- Ownership separation (`MILL_OWNED` vs `FARMER_OWNED`) and a hard limit that prevents processing
  more paddy than a procurement delivered.
- Auto-generated, year-scoped batch codes (`MILL-2026-0001`, ...).
- Milling queries by farmer, procurement, date range and farmer name, plus an aggregated farmer
  milling summary.
- Comprehensive automated tests (unit, MVC slice, JPA repository, mapper and integration) running
  against an isolated in-memory H2 database.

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

Spring Security / JWT is intentionally **not** included yet.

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
│   └── milling/
│       ├── controller/MillingBatchController.java
│       ├── service/MillingBatchService.java
│       ├── service/impl/MillingBatchServiceImpl.java
│       ├── repository/MillingBatchRepository.java
│       ├── entity/MillingBatch.java
│       ├── enums/MillingType.java
│       ├── enums/OwnershipType.java
│       ├── dto/request/MillingBatchRequestDTO.java
│       ├── dto/response/MillingBatchResponseDTO.java
│       ├── dto/response/FarmerMillingSummaryDTO.java
│       └── mapper/MillingBatchMapper.java
├── src/main/resources/application.yml
├── src/test/java/com/ricemill/management/
│   ├── farmer/{controller,service,repository,mapper}/
│   ├── procurement/{controller,service,repository,mapper}/
│   ├── milling/{controller,service,repository,mapper}/
│   └── integration/{Farmer,Procurement,Milling}IntegrationTest.java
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

Why `FarmerRequestDTO` has no `id`, `farmerCode`, `active` or timestamps: those are
server-owned. Since they are absent from the request type, a client cannot change them even if
it sends extra JSON fields.

Important Java/Spring concepts demonstrated:

- **Constructor injection** via Lombok `@RequiredArgsConstructor` — dependencies are `final`
  and the class is easy to test without reflection.
- **Interfaces for services** — the controller depends on behavior, not implementation.
- **`@Transactional`** — write methods run in one transaction; class-level
  `readOnly = true` is overridden on write methods. This keeps reads efficient and writes atomic.
- **JPA lifecycle callbacks** (`@PrePersist`, `@PreUpdate`) — timestamps are set once at insert
  and refreshed on every update.
- **Bean Validation** — `@NotBlank`, `@Pattern`, `@Size` are declarative rules evaluated before
  the controller body runs.
- **`@RestControllerAdvice`** — one exception handler for all controllers.
- **Derived query methods** — Spring Data derives SQL from method names such as
  `existsByPhoneNumberAndIdNot`.
- **`Optional`** — explicit handling of "maybe absent" instead of returning `null`.
- **Streams and records-friendly DTOs** — `stream().map(...).toList()` for clean collection
  conversion.
- **`BigDecimal`** is the intended type for all monetary values in later modules; never `double`.

## Procurement Module

Each procurement record is one paddy purchase from a farmer. All amounts and weights use
`BigDecimal`; nothing is computed on the client.

### Entity relationship

```text
Farmer (1) ──── (0..*) Procurement
   id                 farmer_id  (FK, no cascade — deactivating a farmer never deletes purchases)
```

`Procurement` stores the raw inputs (`grossWeight`, `tareWeight`, `pricePerKg`, `paidAmount`) and
the server-derived columns (`netWeight`, `totalAmount`, `balanceAmount`, `paymentStatus`).
Indexes exist on `farmer_id` and `procurement_date`, and `procurement_code` is unique.

### API endpoints

Base URL: `http://localhost:8080/api/v1/procurements`

| Method | Path | Description | Success |
|---|---|---|---|
| POST | `/api/v1/procurements` | Record a procurement | `201 Created` |
| GET | `/api/v1/procurements/{id}` | Get one active procurement | `200 OK` |
| GET | `/api/v1/procurements` | Get all active procurements | `200 OK` |
| PUT | `/api/v1/procurements/{id}` | Update and recalculate | `200 OK` |
| PATCH | `/api/v1/procurements/{id}/deactivate` | Soft-delete a procurement | `200 OK` |
| GET | `/api/v1/procurements/farmer/{farmerId}` | Active procurements of a farmer | `200 OK` |
| GET | `/api/v1/procurements/date-range?startDate=2026-01-01&endDate=2026-01-31` | Procurements in a date range (inclusive) | `200 OK` |
| GET | `/api/v1/procurements/search?farmerName=Ravi` | Search by farmer name (case-insensitive, partial) | `200 OK` |
| GET | `/api/v1/procurements/farmer/{farmerId}/summary` | Aggregated farmer summary | `200 OK` |

Error responses reuse the same `ApiResponse` envelope as the Farmer module:
`400` for validation/business rule failures, `404` when a farmer or procurement does not exist
(or the farmer is inactive), `409` for database conflicts.

### Example POST request

```json
{
  "farmerId": 1,
  "procurementDate": "2026-01-15",
  "paddyVariety": "BPT 5204",
  "grossWeight": 1000.000,
  "tareWeight": 200.000,
  "pricePerKg": 25.50,
  "paidAmount": 5000.00,
  "vehicleNumber": "AP 16 AB 1234",
  "notes": "First lot of the season"
}
```

The client must **not** send `procurementCode`, `netWeight`, `totalAmount`, `balanceAmount`,
`paymentStatus`, `createdAt` or `updatedAt` — those are generated or calculated by the backend.
`paidAmount` is optional and defaults to `0`.

### Example response

```json
{
  "timestamp": "2026-01-15T10:15:00.482",
  "status": 201,
  "message": "Procurement recorded successfully",
  "data": {
    "id": 1,
    "procurementCode": "PROC-2026-0001",
    "farmerId": 1,
    "farmerName": "Ravi Kumar",
    "farmerPhoneNumber": "9876543210",
    "procurementDate": "2026-01-15",
    "paddyVariety": "BPT 5204",
    "grossWeight": 1000.000,
    "tareWeight": 200.000,
    "netWeight": 800.000,
    "pricePerKg": 25.50,
    "totalAmount": 20400.00,
    "paidAmount": 5000.00,
    "balanceAmount": 15400.00,
    "paymentStatus": "PARTIALLY_PAID",
    "vehicleNumber": "AP 16 AB 1234",
    "notes": "First lot of the season",
    "createdAt": "2026-01-15T10:15:00.470",
    "updatedAt": "2026-01-15T10:15:00.470"
  },
  "errors": null
}
```

### Farmer summary response (`data`)

```json
{
  "farmerId": 1,
  "farmerName": "Ravi Kumar",
  "totalProcurementCount": 3,
  "totalNetWeight": 2400.000,
  "totalProcurementAmount": 60000.00,
  "totalPaidAmount": 25000.00,
  "totalBalanceAmount": 35000.00
}
```

### Business calculation rules

| Rule | Formula / condition |
|---|---|
| Net weight | `netWeight = grossWeight - tareWeight` |
| Total amount | `totalAmount = netWeight × pricePerKg` (scale 2, `HALF_UP`) |
| Balance | `balanceAmount = totalAmount - paidAmount` |
| `UNPAID` | `paidAmount = 0` |
| `PARTIALLY_PAID` | `0 < paidAmount < totalAmount` |
| `PAID` | `paidAmount = totalAmount` |

Validation: gross weight > 0, tare weight ≥ 0 and ≤ gross weight, price per kg > 0,
paid amount ≥ 0 and ≤ total amount, procurement date required, paddy variety not blank, farmer
must exist and be active. All comparisons use `BigDecimal.compareTo`. Updates recalculate every
derived value atomically inside one transaction.

### Procurement cURL examples

```bash
curl -i -X POST http://localhost:8080/api/v1/procurements \
  -H "Content-Type: application/json" \
  -d '{
        "farmerId": 1,
        "procurementDate": "2026-01-15",
        "paddyVariety": "BPT 5204",
        "grossWeight": 1000.000,
        "tareWeight": 200.000,
        "pricePerKg": 25.50,
        "paidAmount": 5000.00,
        "vehicleNumber": "AP 16 AB 1234"
      }'

curl http://localhost:8080/api/v1/procurements
curl http://localhost:8080/api/v1/procurements/1
curl http://localhost:8080/api/v1/procurements/farmer/1
curl "http://localhost:8080/api/v1/procurements/date-range?startDate=2026-01-01&endDate=2026-01-31"
curl "http://localhost:8080/api/v1/procurements/search?farmerName=Ravi"
curl http://localhost:8080/api/v1/procurements/farmer/1/summary
curl -X PATCH http://localhost:8080/api/v1/procurements/1/deactivate
```

## Milling Module

A milling batch records the conversion of paddy into head rice, broken rice, bran and husk. The
module supports two business models, and the difference is a hard requirement:

| | `DIRECT_PROCUREMENT` | `CUSTOM_MILLING` |
|---|---|---|
| Paddy owner | Mill (bought via Procurement) | Farmer |
| Output owner (`ownershipType`) | `MILL_OWNED` | `FARMER_OWNED` |
| `procurementId` | **Required**, must be active and belong to the same farmer | **Must be null** |
| Mill revenue | None (paddy already paid for) | Milling fee = `inputPaddyWeight × millingChargePerKg` |
| Stock treatment | Mill inventory | Returned to the farmer, never mill stock |

### API endpoints

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/milling-batches` | Record a milling batch |
| GET | `/api/v1/milling-batches` | List active batches |
| GET | `/api/v1/milling-batches/{id}` | Get one active batch |
| PUT | `/api/v1/milling-batches/{id}` | Replace an active batch (recalculates everything) |
| PATCH | `/api/v1/milling-batches/{id}/deactivate` | Soft delete |
| GET | `/api/v1/milling-batches/farmer/{farmerId}` | Batches for a farmer |
| GET | `/api/v1/milling-batches/procurement/{procurementId}` | Batches for a procurement |
| GET | `/api/v1/milling-batches/date-range?startDate=YYYY-MM-DD&endDate=YYYY-MM-DD` | Batches in a date range |
| GET | `/api/v1/milling-batches/search?farmerName=name` | Case-insensitive farmer name search |
| GET | `/api/v1/milling-batches/farmer/{farmerId}/summary` | Aggregated farmer milling figures |

### Example POST request (direct procurement)

```json
{
  "farmerId": 1,
  "procurementId": 1,
  "millingType": "DIRECT_PROCUREMENT",
  "millingDate": "2026-02-10",
  "paddyVariety": "BPT 5204",
  "inputPaddyWeight": 500.000,
  "headRiceWeight": 300.000,
  "brokenRiceWeight": 75.000,
  "branWeight": 50.000,
  "huskWeight": 50.000,
  "millingChargePerKg": 2.00,
  "paidAmount": 200.00,
  "notes": "Morning shift"
}
```

Custom milling uses the same body with `"millingType": "CUSTOM_MILLING"`, no
`procurementId`, and a non-negative `millingChargePerKg`.

### Example response (`data`)

```json
{
  "id": 1,
  "batchCode": "MILL-2026-0001",
  "millingType": "DIRECT_PROCUREMENT",
  "farmerId": 1,
  "farmerName": "Ravi Kumar",
  "farmerPhoneNumber": "9876543210",
  "procurementId": 1,
  "procurementCode": "PROC-2026-0001",
  "millingDate": "2026-02-10",
  "paddyVariety": "BPT 5204",
  "inputPaddyWeight": 500.000,
  "headRiceWeight": 300.000,
  "brokenRiceWeight": 75.000,
  "branWeight": 50.000,
  "huskWeight": 50.000,
  "totalOutputWeight": 475.000,
  "processingLossWeight": 25.000,
  "millingChargePerKg": 2.00,
  "totalMillingCharge": 1000.00,
  "paidAmount": 200.00,
  "balanceAmount": 800.00,
  "paymentStatus": "PARTIALLY_PAID",
  "ownershipType": "MILL_OWNED",
  "notes": "Morning shift",
  "createdAt": "2026-02-10T09:15:00",
  "updatedAt": "2026-02-10T09:15:00"
}
```

### Business calculation rules

1. `totalOutputWeight = headRiceWeight + brokenRiceWeight + branWeight + huskWeight`.
2. `processingLossWeight = inputPaddyWeight − totalOutputWeight`; it must never be negative, so
   total output can never exceed the paddy input.
3. `totalMillingCharge = inputPaddyWeight × millingChargePerKg` (rounded to 2 decimals).
4. `balanceAmount = totalMillingCharge − paidAmount`.
5. Payment status: zero charge → `PAID`; `paidAmount = 0` → `UNPAID`; `0 < paid < charge` →
   `PARTIALLY_PAID`; `paid = charge` → `PAID`. Paid can never exceed the charge.
6. Ownership: `DIRECT_PROCUREMENT` → `MILL_OWNED`, `CUSTOM_MILLING` → `FARMER_OWNED`.
7. `batchCode` is generated per year (`MILL-2026-0001`) and never changes on update.
8. For direct procurement, `inputPaddyWeight ≤ procurement.netWeight − Σ input weights of the
   procurement's active batches`. The check runs inside a transaction that locks the procurement
   row, so two concurrent batches cannot both consume the same remaining weight.
9. The client cannot supply `batchCode`, `totalOutputWeight`, `processingLossWeight`,
   `totalMillingCharge`, `balanceAmount`, `paymentStatus`, `ownershipType` or timestamps.
10. Deactivation is a soft delete; inactive batches are excluded from lists, searches and the
    summary, and the procurement weight they used becomes available again.

### Milling cURL examples

```bash
curl -X POST http://localhost:8080/api/v1/milling-batches \
  -H "Content-Type: application/json" \
  -d '{
    "farmerId": 1,
    "procurementId": 1,
    "millingType": "DIRECT_PROCUREMENT",
    "millingDate": "2026-02-10",
    "paddyVariety": "BPT 5204",
    "inputPaddyWeight": 500.000,
    "headRiceWeight": 300.000,
    "brokenRiceWeight": 75.000,
    "branWeight": 50.000,
    "huskWeight": 50.000,
    "millingChargePerKg": 2.00,
    "paidAmount": 200.00
  }'

curl http://localhost:8080/api/v1/milling-batches
curl http://localhost:8080/api/v1/milling-batches/1
curl http://localhost:8080/api/v1/milling-batches/farmer/1
curl http://localhost:8080/api/v1/milling-batches/procurement/1
curl "http://localhost:8080/api/v1/milling-batches/date-range?startDate=2026-02-01&endDate=2026-02-28"
curl "http://localhost:8080/api/v1/milling-batches/search?farmerName=Ravi"
curl http://localhost:8080/api/v1/milling-batches/farmer/1/summary
curl -X PATCH http://localhost:8080/api/v1/milling-batches/1/deactivate
```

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
└── integration/
    ├── FarmerIntegrationTest.java
    ├── ProcurementIntegrationTest.java
    └── MillingIntegrationTest.java
```

- **Service tests** mock repositories with `@Mock`/`@InjectMocks` and verify business rules and
  calculations.
- **Controller tests** use `@WebMvcTest` + MockMvc to verify status codes, validation errors,
  `ApiResponse` structure and exception mapping without a database.
- **Repository tests** use `@DataJpaTest` against real H2 tables to verify derived queries,
  aggregates and unique constraints.
- **Integration tests** run the whole stack (`@SpringBootTest` + MockMvc) through the real HTTP,
  service, mapping and persistence layers, with each test rolled back.

All database tests use the `test` profile (`src/test/resources/application-test.yml`), which
points at an in-memory H2 database in MySQL compatibility mode (`create-drop`). The development
MySQL database is never read or modified by a test run.

```bash
./mvnw clean compile   # main + test sources
./mvnw clean test      # 173 tests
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

The API starts at `http://localhost:8080`. `spring.jpa.hibernate.ddl-auto=update` is convenient
for development; use a migration tool such as Flyway for production.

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

### Request body

```json
{
  "fullName": "Ravi Kumar",
  "phoneNumber": "9876543210",
  "alternatePhoneNumber": "9123456789",
  "village": "Kondapalli",
  "mandal": "Ibrahimpatnam",
  "district": "Krishna",
  "state": "Andhra Pradesh",
  "pinCode": "521228"
}
```

Required: `fullName` (2–100 chars) and `phoneNumber` (10-digit Indian mobile, starting 6–9).
`alternatePhoneNumber` and `pinCode` are optional but validated when present.

### Success response

```json
{
  "timestamp": "2026-12-06T22:50:00.123",
  "status": 201,
  "message": "Farmer registered successfully",
  "data": {
    "id": 1,
    "farmerCode": "FRM000001",
    "fullName": "Ravi Kumar",
    "phoneNumber": "9876543210",
    "alternatePhoneNumber": "9123456789",
    "village": "Kondapalli",
    "mandal": "Ibrahimpatnam",
    "district": "Krishna",
    "state": "Andhra Pradesh",
    "pinCode": "521228",
    "createdAt": "2026-12-06T22:50:00.120",
    "updatedAt": "2026-12-06T22:50:00.120",
    "active": true
  },
  "errors": null
}
```

### Validation error response (`400 Bad Request`)

```json
{
  "timestamp": "2026-12-06T22:51:00.456",
  "status": 400,
  "message": "Validation failed for one or more fields",
  "data": null,
  "errors": {
    "phoneNumber": "Phone number must be a valid 10-digit Indian mobile number",
    "fullName": "Full name is required"
  }
}
```

### Other error statuses

- `404 Not Found` — farmer id does not exist.
- `409 Conflict` — duplicate phone number or database constraint violation.
- `500 Internal Server Error` — unexpected error; details are logged, never returned.

## Postman / cURL Examples

Register:

```bash
curl -i -X POST http://localhost:8080/api/v1/farmers \
  -H "Content-Type: application/json" \
  -d '{
        "fullName": "Ravi Kumar",
        "phoneNumber": "9876543210",
        "village": "Kondapalli",
        "mandal": "Ibrahimpatnam",
        "district": "Krishna",
        "state": "Andhra Pradesh",
        "pinCode": "521228"
      }'
```

Get by id:

```bash
curl http://localhost:8080/api/v1/farmers/1
```

Get all / active / search:

```bash
curl http://localhost:8080/api/v1/farmers
curl http://localhost:8080/api/v1/farmers/active
curl "http://localhost:8080/api/v1/farmers/search?name=Ravi"
```

Update (PUT replaces the editable fields):

```bash
curl -X PUT http://localhost:8080/api/v1/farmers/1 \
  -H "Content-Type: application/json" \
  -d '{
        "fullName": "Ravi Kumar Reddy",
        "phoneNumber": "9876543210",
        "village": "Kondapalli",
        "mandal": "Ibrahimpatnam",
        "district": "Krishna",
        "state": "Andhra Pradesh",
        "pinCode": "521228"
      }'
```

Deactivate (soft delete):

```bash
curl -X PATCH http://localhost:8080/api/v1/farmers/1/deactivate
```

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
- Inventory and sales modules.
- Pagination and sorting for list endpoints.
- Flyway database migrations.
- Integration tests with Testcontainers.

## License

This project is for learning and internal development purposes.
