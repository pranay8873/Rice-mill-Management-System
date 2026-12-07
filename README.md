# Rice Mill Management System

A production-style backend foundation for a Rice Mill Management System, built as a learning
project with Java 21 and Spring Boot 3. This first phase covers **project initialization** and
the **Farmer Management module**. Procurement, milling, inventory, sales and accounting modules
will be added in later phases.

## Features

- Register, retrieve, update and deactivate farmers.
- Soft deletion: deactivated farmers stay in the database and are excluded by the active list.
- Auto-generated, human-readable farmer codes (`FRM000001`, `FRM000002`, ...).
- Duplicate phone number protection at both the service and database level.
- Bean Validation on all incoming requests.
- Consistent success/error response envelope.
- Centralized exception handling with no internal details leaked to clients.
- Automatic `createdAt` / `updatedAt` timestamps via JPA lifecycle callbacks.

## Technology Stack

| Technology | Version / Purpose |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.16 |
| Maven | 3.10.x (via Maven Wrapper) |
| Spring Web | REST controllers |
| Spring Data JPA + Hibernate | Persistence |
| MySQL | 8.x database |
| Jakarta Validation | Request validation |
| Lombok | Boilerplate reduction |
| ModelMapper | DTO ↔ entity mapping |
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
│   └── farmer/
│       ├── controller/FarmerController.java
│       ├── service/FarmerService.java
│       ├── service/FarmerServiceImpl.java
│       ├── repository/FarmerRepository.java
│       ├── entity/Farmer.java
│       ├── dto/request/FarmerRequestDTO.java
│       ├── dto/response/FarmerResponseDTO.java
│       └── mapper/FarmerMapper.java
├── src/main/resources/application.yml
├── src/test/java/com/ricemill/management/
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
- Procurement (paddy purchases from farmers) with `BigDecimal` amounts.
- Milling, inventory and sales modules.
- Pagination and sorting for list endpoints.
- Flyway database migrations.
- Integration tests with Testcontainers.

## License

This project is for learning and internal development purposes.
