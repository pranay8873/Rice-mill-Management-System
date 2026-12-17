# Rice Mill Management System

A production-style backend foundation for a Rice Mill Management System, built as a learning
project with Java 21 and Spring Boot 3. The project currently covers **project initialization**,
the **Farmer Management module**, the **Procurement module** (direct paddy purchases from
farmers), the **Milling module** (converting paddy into rice and by-products) and the **Inventory module** (stock of paddy, rice products, by-products and packing material, fed
automatically by milling output) and the **Sales module** (draft → confirm → complete/cancel
order lifecycle with stock deduction/restoration and payment recording). An accounting module
will be added in a later phase.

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
- Inventory item master data (code, category, unit, stock levels, valuation) with auto-generated
  `ITM000001` codes and duplicate-code protection.
- Stock-in, stock-out and count-adjustment operations that always write a movement to an
  immutable `inventory_transactions` ledger, so stock and history can never disagree.
- Negative stock, zero/negative quantities and stock-outs beyond availability are rejected; low
  stock items are reported against their reorder point.
- Idempotent milling → inventory posting: a batch's head rice, broken rice, bran and husk are
  added to their category items exactly once, even if the call is retried.
- Comprehensive automated tests (unit, MVC slice, JPA repository, mapper and integration) running
  against an isolated in-memory H2 database.
- Sales order lifecycle (draft → confirm → complete/cancel) with stock deduction on confirmation
  and stock restoration exactly once on cancellation.
- Order numbers auto-generated as `SO000001`, `SO000002`, ...; payments recorded with auto-updated
  payment status (`UNPAID` / `PARTIALLY_PAID` / `PAID`).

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
│   └── inventory/
│       ├── controller/InventoryController.java
│       ├── controller/MillingInventoryController.java
│       ├── service/InventoryService.java
│       ├── service/MillingInventoryService.java
│       ├── service/impl/InventoryServiceImpl.java
│       ├── service/impl/MillingInventoryServiceImpl.java
│       ├── repository/InventoryItemRepository.java
│       ├── repository/InventoryTransactionRepository.java
│       ├── entity/InventoryItem.java
│       ├── entity/InventoryTransaction.java
│       ├── enums/InventoryCategory.java
│       ├── enums/UnitOfMeasurement.java
│       ├── enums/TransactionType.java
│       ├── enums/ReferenceType.java
│       ├── dto/request/InventoryItemRequestDTO.java
│       ├── dto/request/StockOperationRequestDTO.java
│       ├── dto/request/StockAdjustmentRequestDTO.java
│       ├── dto/response/InventoryItemResponseDTO.java
│       ├── dto/response/InventoryTransactionResponseDTO.java
│       ├── dto/response/StockUpdateResponseDTO.java
│       ├── dto/response/MillingBatchInventoryResponseDTO.java
│       ├── mapper/InventoryItemMapper.java
│       └── mapper/InventoryTransactionMapper.java
│   └── sales/
│       ├── controller/SalesController.java
│       ├── service/SalesService.java
│       ├── service/impl/SalesServiceImpl.java
│       ├── repository/SalesOrderRepository.java
│       ├── repository/SalesOrderItemRepository.java
│       ├── entity/SalesOrder.java
│       ├── entity/SalesOrderItem.java
│       ├── enums/SalesOrderStatus.java
│       ├── enums/PaymentStatus.java
│       ├── dto/request/SalesOrderRequestDTO.java
│       ├── dto/request/SalesOrderItemRequestDTO.java
│       ├── dto/request/SalesOrderUpdateDTO.java
│       ├── dto/request/SalesPaymentRequestDTO.java
│       ├── dto/response/SalesOrderResponseDTO.java
│       ├── dto/response/SalesOrderItemResponseDTO.java
│       ├── dto/response/SalesOrderSummaryDTO.java
│       ├── mapper/SalesOrderMapper.java
│       └── mapper/SalesOrderItemMapper.java
├── src/main/resources/application.yml
├── src/test/java/com/ricemill/management/
│   ├── farmer/{controller,service,repository,mapper}/
│   ├── procurement/{controller,service,repository,mapper}/
│   ├── milling/{controller,service,repository,mapper}/
│   ├── inventory/{controller,service,repository,mapper}/
│   ├── sales/{controller,service,repository,mapper}/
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

## Inventory Module

The inventory module keeps the mill's stock: paddy, head rice, broken rice, rice bran, rice husk,
gunny bags, packaging material and anything else tracked under `OTHER`. It has two tables:

| Table | Purpose |
|---|---|
| `inventory_items` | Master data per item: code, name, category, unit, current/min/max stock, unit cost, active flag |
| `inventory_transactions` | Append-only ledger; one row per stock movement with quantity, cost, timestamp, reference and notes |

`currentStock` is never written by a client. It only changes through a stock operation, and every
operation writes its ledger row in the same transaction, so a crash between the two writes rolls
both back.

### Item categories and units

- Categories: `PADDY`, `HEAD_RICE`, `BROKEN_RICE`, `RICE_BRAN`, `RICE_HUSK`, `GUNNY_BAGS`,
  `PACKAGING_MATERIALS`, `OTHER`.
- Units: `KG`, `QUINTAL` (weight based), `BAG`, `PIECE` (counted).
- Transaction types: `STOCK_IN`, `STOCK_OUT`, `ADJUSTMENT`.
- Reference types: `MANUAL`, `MILLING`, `PURCHASE`, `SALE`, `ADJUSTMENT`.

### API endpoints

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/inventory/items` | Create an item (optional `openingStock`) |
| GET | `/api/v1/inventory/items` | List active items |
| GET | `/api/v1/inventory/items/{id}` | Get one active item |
| PUT | `/api/v1/inventory/items/{id}` | Update master data (stock is untouched) |
| PATCH | `/api/v1/inventory/items/{id}/deactivate` | Soft delete |
| POST | `/api/v1/inventory/items/{id}/stock-in` | Add stock |
| POST | `/api/v1/inventory/items/{id}/stock-out` | Reduce stock |
| POST | `/api/v1/inventory/items/{id}/adjust` | Set stock to a counted level (`ADJUSTMENT`) |
| GET | `/api/v1/inventory/items/{id}/stock` | Current stock and stock value |
| GET | `/api/v1/inventory/items/low-stock` | Items at or below their minimum level |
| GET | `/api/v1/inventory/items/search?name=rice` | Case-insensitive name search |
| GET | `/api/v1/inventory/items/category/{category}` | Items of one category |
| GET | `/api/v1/inventory/items/{id}/transactions` | Movement history, newest first |
| POST | `/api/v1/inventory/milling-batches/{batchId}/post` | Book a milling batch's output into stock |

### Example: create an item

```json
{
  "itemName": "Head Rice",
  "category": "HEAD_RICE",
  "unitOfMeasurement": "KG",
  "openingStock": 100.000,
  "minimumStockLevel": 50.000,
  "maximumStockLevel": 5000.000,
  "unitCost": 25.00
}
```

`itemCode` is optional; omit it to get `ITM000001`, `ITM000002`, ... A supplied code is trimmed and
upper-cased and must be unique.

### Example response (`data`)

```json
{
  "id": 1,
  "itemCode": "ITM000001",
  "itemName": "Head Rice",
  "category": "HEAD_RICE",
  "unitOfMeasurement": "KG",
  "currentStock": 100.000,
  "minimumStockLevel": 50.000,
  "maximumStockLevel": 5000.000,
  "unitCost": 25.00,
  "stockValue": 2500.00,
  "lowStock": false,
  "active": true,
  "createdAt": "2026-02-11T09:00:00",
  "updatedAt": "2026-02-11T09:00:00"
}
```

### Example: stock-in and stock-out

```json
{ "quantity": 50.000, "unitCost": 26.00, "referenceType": "MANUAL", "notes": "Goods received" }
```

`unitCost` and `referenceType` are optional (defaults: the item's unit cost and `MANUAL`). Both
operations answer with the item after the movement, the ledger row, and the previous stock:

```json
{
  "item": { "itemCode": "ITM000001", "currentStock": 150.000, "stockValue": 3750.00 },
  "transaction": {
    "id": 5,
    "inventoryItemId": 1,
    "transactionType": "STOCK_IN",
    "quantity": 50.000,
    "unitCost": 25.00,
    "totalCost": 1250.00,
    "transactionDate": "2026-02-11T09:10:00",
    "referenceType": "MANUAL",
    "referenceId": null,
    "notes": "Goods received"
  },
  "previousStock": 100.000
}
```

### Business rules

1. `currentStock` can never become negative: a stock-out larger than the available quantity is
   rejected with `409 Conflict`.
2. Stock-in and stock-out require `quantity > 0`; a count adjustment must differ from the stock on
   record and requires a `reason`.
3. Every movement writes an `inventory_transactions` row, and `totalCost = quantity × unitCost`.
4. An adjustment records the *difference* between the counted level and the stock on record, as
   `ADJUSTMENT`; a physical count is authoritative and may raise stock above the maximum level.
5. A manual stock-in may not push stock above `maximumStockLevel` (production-driven postings are
   exempt, see the milling integration below).
6. Item codes are unique at the service and database level; the message is a `409 Conflict`.
7. `maximumStockLevel` must be greater than zero and not below `minimumStockLevel`.
8. Deactivated items keep their history but reject new stock operations (`404`, because the active
   lookup hides them) and disappear from lists, searches and low-stock reports.
9. An item is low stock when `currentStock <= minimumStockLevel`; the report is ordered by the
   lowest stock first.
10. Stock operations lock the item row (`PESSIMISTIC_WRITE`), so two concurrent stock-outs cannot
    both pass the availability check.
11. Quantities use `BigDecimal` with scale 3 and amounts scale 2; rounding is `HALF_UP`.

### Integration with the milling module

`POST /api/v1/inventory/milling-batches/{batchId}/post` books a batch's four outputs:

| Batch field | Destination category |
|---|---|
| `headRiceWeight` | `HEAD_RICE` |
| `brokenRiceWeight` | `BROKEN_RICE` |
| `branWeight` | `RICE_BRAN` |
| `huskWeight` | `RICE_HUSK` |

- The destination is the first active item of that category, so create the four items before
  posting; a missing item returns `404` with an explicit message.
- Each output becomes one `STOCK_IN` row with `referenceType = MILLING` and `referenceId = batchId`.
- A unique constraint on (`reference_type`, `reference_id`, `inventory_item_id`) plus a pre-check
  make the call idempotent: repeating it returns `alreadyPosted: true` with no stock movement,
  even if two requests race.
- Outputs of zero create no movement, and a batch is never posted twice — including after it is
  edited, since the reference is the batch id.
- Weights are posted in the item's unit: `KG` as-is, `QUINTAL` divided by 100. Posting weight into
  a `BAG`/`PIECE` item is rejected as a configuration error.
- The whole posting runs in one transaction, so a failure on any item rolls every movement back
  (no half-posted batch).
- Milling itself is untouched: the milling API neither imports inventory nor changes behaviour, so
  existing milling clients keep working; posting is a separate, explicit call.

```bash
curl -X POST http://localhost:8080/api/v1/inventory/milling-batches/1/post
```

### Inventory cURL examples

```bash
curl -X POST http://localhost:8080/api/v1/inventory/items \
  -H "Content-Type: application/json" \
  -d '{
    "itemName": "Head Rice",
    "category": "HEAD_RICE",
    "unitOfMeasurement": "KG",
    "openingStock": 100.000,
    "minimumStockLevel": 50.000,
    "maximumStockLevel": 5000.000,
    "unitCost": 25.00
  }'

curl http://localhost:8080/api/v1/inventory/items
curl http://localhost:8080/api/v1/inventory/items/1
curl http://localhost:8080/api/v1/inventory/items/1/stock
curl http://localhost:8080/api/v1/inventory/items/1/transactions
curl http://localhost:8080/api/v1/inventory/items/low-stock
curl "http://localhost:8080/api/v1/inventory/items/search?name=rice"
curl http://localhost:8080/api/v1/inventory/items/category/HEAD_RICE

curl -X POST http://localhost:8080/api/v1/inventory/items/1/stock-in \
  -H "Content-Type: application/json" -d '{"quantity": 50.000}'

curl -X POST http://localhost:8080/api/v1/inventory/items/1/stock-out \
  -H "Content-Type: application/json" -d '{"quantity": 20.000}'

curl -X POST http://localhost:8080/api/v1/inventory/items/1/adjust \
  -H "Content-Type: application/json" -d '{"newQuantity": 90.000, "reason": "Physical count"}'

curl -X POST http://localhost:8080/api/v1/inventory/milling-batches/1/post
curl -X PATCH http://localhost:8080/api/v1/inventory/items/1/deactivate
```

### Postman test cases

| # | Request | Expected |
|---|---|---|
| 1 | `POST /inventory/items` with a valid body | `201`, `itemCode = ITM000001`, `currentStock = openingStock`, one `STOCK_IN` transaction |
| 2 | Repeat case 1 with an explicit `itemCode` that already exists | `409`, `An inventory item with code '...' already exists` |
| 3 | `POST /inventory/items` with a blank name / missing category | `400`, `errors.itemName` and `errors.category` |
| 4 | `POST /inventory/items` with `maximumStockLevel < minimumStockLevel` | `400`, clear message |
| 5 | `GET /inventory/items` | `200`, active items only |
| 6 | `GET /inventory/items/999` | `404`, `InventoryItem not found with id: '999'` |
| 7 | `PUT /inventory/items/{id}` with a new unit cost | `200`, `currentStock` unchanged |
| 8 | `POST /inventory/items/{id}/stock-in` with `quantity: 50` | `200`, stock increased, `STOCK_IN` ledger row |
| 9 | `POST /inventory/items/{id}/stock-out` with more than available | `409`, `Insufficient stock for item ...` |
| 10 | `POST /inventory/items/{id}/adjust` to the current quantity | `400`, `... nothing to adjust` |
| 11 | `GET /inventory/items/{id}/stock` | `200`, current stock and `stockValue` |
| 12 | `GET /inventory/items/low-stock` | `200`, items at or below the minimum |
| 13 | `GET /inventory/items/search?name=rice` | `200`, partial, case-insensitive matches |
| 14 | `GET /inventory/items/category/HEAD_RICE` | `200`, only that category |
| 15 | `GET /inventory/items/{id}/transactions` | `200`, history newest first |
| 16 | `POST /inventory/milling-batches/{id}/post` after creating the four items | `200`, `itemsPosted = 4`, stock increased |
| 17 | Repeat case 16 | `200`, `alreadyPosted = true`, `itemsPosted = 0`, stock unchanged |
| 18 | Case 16 before creating a `HEAD_RICE` item | `404`, `No active inventory item is configured for category ...` |
| 19 | `PATCH /inventory/items/{id}/deactivate`, then stock-in | `200` then `404` |
| 20 | `POST /sales/orders` with valid body | `201`, order created, `orderNumber = SO000001` |
| 21 | `POST /sales/orders` with inactive customer | `404`, `Customer not found or inactive` |
| 22 | `POST /sales/orders` with farmer-owned item | `404`, `Item not owned by mill` |
| 23 | `PUT /sales/orders/{id}` on confirmed order | `409`, `Only DRAFT orders can be edited` |
| 24 | `PATCH /sales/orders/{id}/confirm` on already confirmed order | `409`, `Order already confirmed` |
| 25 | `PATCH /sales/orders/{id}/cancel` on already cancelled order | `409`, `Order already cancelled` |
| 26 | `POST /sales/orders/{id}/payments` with negative amount | `400`, `Payment amount must be positive` |
| 27 | `POST /sales/orders/{id}/payments` on cancelled order | `409`, `Cannot pay on cancelled order` |
| 28 | `POST /sales/orders/{id}/payments` with amount > balance | `400`, `Payment exceeds balance` |
| 29 | Repeat case 28 | `200`, payment applied, `alreadyApplied: true`, no new transaction |
| 30 | `GET /sales/orders/1/summary` | `200`, order summary with totals |
| 31 | `GET /sales/orders/status/DRAFT` | `200`, list of draft orders only |
| 32 | `POST /sales/orders/1/complete` on completed order | `409`, `Order already completed` |
| 33 | `PATCH /sales/orders/{id}/cancel` then stock-in repeat | `200`, stock restored, `alreadyRestored: true` |
| 34 | `PATCH /sales/orders/{id}/cancel` then cancel again | `409`, `Order already cancelled` |

## Sales Module

The sales module manages the full order lifecycle for selling mill-owned inventory to
active customers: draft order creation, editing (draft only), confirmation with stock
deduction, completion, cancellation with stock restoration, and payment recording.

Only inventory items with `ownershipType = MILL_OWNED` can be sold; farmer-owned
stock is never exposed for sale.

### Order lifecycle

```text
DRAFT  ──confirm──► CONFIRMED ──complete──► COMPLETED
  │                      │
  └──cancel──► CANCELLED ◄──cancel──┘
```

- `DRAFT` — editable; no stock movement yet.
- `CONFIRMED` — stock deducted via `STOCK_OUT` with `referenceType = SALE`;
  payments may be recorded.
- `COMPLETED` — order fulfilled; no further edits or payments.
- `CANCELLED` — stock restored exactly once (`STOCK_IN`, `referenceType = SALE`);
  payments rejected.

### API endpoints

Base URL: `http://localhost:8080/api/v1/sales`

| Method | Path | Description | Success |
|---|---|---|---|
| POST | `/api/v1/sales/orders` | Create a draft order | `201 Created` |
| GET | `/api/v1/sales/orders` | List all orders | `200 OK` |
| GET | `/api/v1/sales/orders/{id}` | Get one order by id | `200 OK` |
| GET | `/api/v1/sales/orders/number/{orderNumber}` | Get one order by number | `200 OK` |
| PUT | `/api/v1/sales/orders/{id}` | Update a draft order | `200 OK` |
| PATCH | `/api/v1/sales/orders/{id}/confirm` | Confirm and deduct stock | `200 OK` |
| PATCH | `/api/v1/sales/orders/{id}/complete` | Mark order complete | `200 OK` |
| PATCH | `/api/v1/sales/orders/{id}/cancel` | Cancel and restore stock | `200 OK` |
| POST | `/api/v1/sales/orders/{id}/payments` | Record a payment | `200 OK` |
| GET | `/api/v1/sales/orders/customer/{customerId}` | Orders of a customer | `200 OK` |
| GET | `/api/v1/sales/orders/status/{status}` | Filter by order status | `200 OK` |
| GET | `/api/v1/sales/orders/payment-status/{status}` | Filter by payment status | `200 OK` |
| GET | `/api/v1/sales/orders/date-range?startDate=YYYY-MM-DD&endDate=YYYY-MM-DD` | Orders in a date range | `200 OK` |
| GET | `/api/v1/sales/orders/search?keyword=...` | Search orders | `200 OK` |
| GET | `/api/v1/sales/orders/{id}/summary` | Order summary | `200 OK` |

### Example POST request (create draft order)

```json
{
  "customerId": 1,
  "orderDate": "2026-02-12",
  "deliveryDate": "2026-02-15",
  "items": [
    { "inventoryItemId": 1, "quantity": 50.000, "unitPrice": 30.00 },
    { "inventoryItemId": 2, "quantity": 10.000, "unitPrice": 12.50 }
  ],
  "notes": "First sale of the season"
}
```

### Example response (`data`)

```json
{
  "id": 1,
  "orderNumber": "SO000001",
  "customerId": 1,
  "customerName": "Ravi Kumar",
  "customerPhoneNumber": "9876543210",
  "orderDate": "2026-02-12",
  "deliveryDate": "2026-02-15",
  "orderStatus": "DRAFT",
  "paymentStatus": "UNPAID",
  "totalAmount": 1625.00,
  "paidAmount": 0.00,
  "balanceAmount": 1625.00,
  "items": [
    { "id": 1, "inventoryItemId": 1, "itemCode": "ITM000001", "itemName": "Head Rice", "quantity": 50.000, "unitPrice": 30.00, "lineTotal": 1500.00 },
    { "id": 2, "inventoryItemId": 2, "itemCode": "ITM000002", "itemName": "Bran", "quantity": 10.000, "unitPrice": 12.50, "lineTotal": 125.00 }
  ],
  "notes": "First sale of the season",
  "createdAt": "2026-02-12T09:00:00",
  "updatedAt": "2026-02-12T09:00:00"
}
```

### Business rules

1. `orderNumber` is generated by the server as `SO000001`, `SO000002`, ... and is immutable.
2. The customer must exist and be active; otherwise the request is rejected (`404`).
3. Every line item must reference an active, `MILL_OWNED` inventory item; farmer-owned
   or inactive items are rejected (`404`).
4. Only `DRAFT` orders can be edited (`PUT`); confirmed orders are never modified.
5. Confirming an order deducts stock for each line item via `STOCK_OUT` with
   `referenceType = SALE` and `referenceId = orderId`. Stock must be sufficient.
6. Confirmation is idempotent against double-confirm: a second confirm on a confirmed
   order is rejected (`409`).
7. Cancellation restores stock exactly once (`STOCK_IN`, `referenceType = SALE`) and is
   rejected on already-cancelled orders (`409`).
8. Payments are rejected on cancelled orders, and amounts must be positive and may not
   exceed the outstanding balance. Payment status is auto-updated:
   `UNPAID` / `PARTIALLY_PAID` / `PAID`.
9. `COMPLETED` orders reject further payments.
10. `totalAmount = Σ (quantity × unitPrice)`; `balanceAmount = totalAmount − paidAmount`.
11. Quantities use `BigDecimal` scale 3; amounts scale 2; rounding is `HALF_UP`.
12. Deletion is a soft delete: cancelled orders remain in the database.

### Sales cURL examples

```bash
curl -X POST http://localhost:8080/api/v1/sales/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": 1,
    "orderDate": "2026-02-12",
    "items": [
      { "inventoryItemId": 1, "quantity": 50.000, "unitPrice": 30.00 }
    ]
  }'

curl http://localhost:8080/api/v1/sales/orders
curl http://localhost:8080/api/v1/sales/orders/1
curl http://localhost:8080/api/v1/sales/orders/number/SO000001
curl http://localhost:8080/api/v1/sales/orders/customer/1
curl http://localhost:8080/api/v1/sales/orders/status/DRAFT
curl http://localhost:8080/api/v1/sales/orders/payment-status/UNPAID
curl "http://localhost:8080/api/v1/sales/orders/date-range?startDate=2026-02-01&endDate=2026-02-28"
curl "http://localhost:8080/api/v1/sales/orders/search?keyword=SO000001"
curl http://localhost:8080/api/v1/sales/orders/1/summary

curl -X PATCH http://localhost:8080/api/v1/sales/orders/1/confirm
curl -X POST http://localhost:8080/api/v1/sales/orders/1/payments \
  -H "Content-Type: application/json" -d '{"amount": 500.00}'
curl -X PATCH http://localhost:8080/api/v1/sales/orders/1/complete
curl -X PATCH http://localhost:8080/api/v1/sales/orders/1/cancel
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
├── inventory/
│   ├── controller/InventoryControllerTest.java
│   ├── controller/MillingInventoryControllerTest.java
│   ├── service/InventoryServiceImplTest.java
│   ├── service/MillingInventoryServiceImplTest.java
│   ├── repository/InventoryItemRepositoryTest.java
│   └── mapper/InventoryItemMapperTest.java
└── integration/
    ├── FarmerIntegrationTest.java
    ├── ProcurementIntegrationTest.java
    ├── MillingIntegrationTest.java
    └── InventoryIntegrationTest.java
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
./mvnw clean test      # 257 tests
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
- Accounting module.
- Stock valuation reports (FIFO/average cost) built on the transaction ledger.
- Pagination and sorting for list endpoints.
- Flyway database migrations.
- Integration tests with Testcontainers.

## License

This project is for learning and internal development purposes.
