# FinLogix — Plain Java, JDBC & JUnit 5 Backend Implementation Guide

> [!WARNING]
> **ARCHIVED / SEGMENT 1 REFERENCE ONLY**
> This document describes the completed **Segment 1** plain-Java + JDBC monolith (preserved read-only at `backend/_legacy_jdbc_ref/` until MS-Phase 4).
> **Do NOT apply** plain-JDBC patterns from this file (`BaseDao`, `DatabaseConfig`, `TransactionManager` with `ThreadLocal<Connection>`, `Jdbc*Dao`, or `NoOpTransactionManager`) to **Segment 2** Spring Boot 3 / Spring Data JPA microservices.
> For active Segment 2 rules, read `AGENTS.md`, `task.md`, and `docs/api-and-state-machines.md`.

> **Historical Scope:** Authoritative engineering blueprint used for Segment 1 (`backend/`) before migrating to Spring Boot 3 microservices.

---

## 1. Maven Configuration & Dependency Boundaries

- **Java Version:** 17+ (`maven.compiler.source` / `target` = `17`).
- **Base Package:** `com.finlogix`.
- **Strict Dependency List (`pom.xml`):**
  1. `org.postgresql:postgresql` (runtime/compile JDBC driver)
  2. `org.junit.jupiter:junit-jupiter` (`test` scope)
- **Forbidden in This Phase:** Do NOT add Spring Boot, Spring JDBC, Spring Security, Hibernate/JPA, Lombok, or Mockito. Keep the codebase 100% pure Java + JDBC + JUnit 5.

---

## 2. Monolithic Package-by-Layer Directory Structure

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/finlogix/
    │   │   ├── config/          # DatabaseConfig, TransactionManager
    |   |   ├── util/            # MoneyUtils, ValidationUtils, PasswordHashUtils, CodeGenerator
    │   │   ├── exceptions/      # FinLogixException & domain subclasses
    │   │   ├── enums/           # 14 domain enums matching PostgreSQL CHECK constraints
    │   │   ├── beans/           # Table-mapped POJOs (UUID, BigDecimal, OffsetDateTime)
    │   │   ├── dto/             # Request, Response, Scorecard & Analytics DTOs
    │   │   ├── dao/             # BaseDao + DAO interfaces
    │   │   ├── dao/impl/        # Plain JDBC implementations (Jdbc*Dao)
    │   │   ├── service/         # Service interfaces
    │   │   └── service/impl/    # Constructor-injected business logic (*ServiceImpl)
    │   └── resources/
    │       └── db.properties
    └── test/
        ├── java/com/finlogix/
        │   ├── support/         # TestDbSupport (rolled-back PostgreSQL transaction harness)
        │   ├── stub/            # Manual in-memory fake DAOs + NoOpTransactionManager
        |   ├── util/            # MoneyUtils, ValidationUtils, PasswordHashUtils, CodeGenerator
        │   ├── dao/             # PostgreSQL DAO integration tests (*DaoTest)
        │   ├── service/         # Fast pure-Java Service unit tests (*ServiceTest)
        │   └── integration/     # FinLogixEndToEndTest (full lifecycle flows)
        └── resources/
            └── db-test.properties
```

---

## 3. Core Infrastructure Patterns

### A. `DatabaseConfig`

- Loads `db.url`, `db.username`, `db.password` from properties file, allowing override via system properties (`-Dfinlogix.db.url=...`) or environment variables (`FINLOGIX_DB_URL`, `FINLOGIX_DB_USER`, `FINLOGIX_DB_PASSWORD`).
- Provides `Connection openConnection() throws SQLException`.

### B. `TransactionManager` (`ThreadLocal<Connection>`)

- Holds `private final ThreadLocal<Connection> txConnection = new ThreadLocal<>()`.
- Supports nested/re-entrant calls gracefully: if a transaction is already active on the current thread (such as inside `TestDbSupport`), reuse the active connection and let the outermost boundary control `commit()`/`rollback()`.
- Public API:
  - `<T> T executeInTransaction(Supplier<T> action)`
  - `void executeInTransactionVoid(Runnable action)`
  - `Connection getConnection() throws SQLException` (returns active `ThreadLocal` connection if present, otherwise opens a new auto-commit connection)
  - `boolean isTransactionActive()`

### C. `BaseDao` (Abstract Helper — NOT Generic `CrudDao<T, ID>`)

Do **not** force a rigid generic `CrudDao<T, ID>` interface across composite-key, singleton, view, and parent-child tables. Instead, make `BaseDao` an abstract helper superclass extended by every `Jdbc*Dao`:

- Inject `TransactionManager` via constructor.
- `protected <T> T withConnection(SqlFunction<Connection, T> callback)`:
  - Borrows connection from `transactionManager.getConnection()`.
  - Closes the connection in `finally` **ONLY** if `!transactionManager.isTransactionActive()`.
  - Catches `SQLException` and delegates to `translateSqlException(SQLException e)`:
    - SQLState `"23505"` -> `DuplicateResourceException`
    - SQLState `"23503"` -> `ValidationException` (invalid foreign key reference)
    - SQLState `"23514"` -> `BusinessRuleException` (CHECK constraint violation)
    - Anything else -> `DataAccessException`
- Provide null-safe JDBC helper methods:
  - `setUuid(PreparedStatement ps, int index, UUID value)` (`setObject` or `setNull(index, Types.OTHER)`)
  - `getUuid(ResultSet rs, String column)` (`rs.getObject(column, UUID.class)`)
  - `setOffsetDateTime(...)` / `getOffsetDateTime(...)`
  - `setLocalDate(...)` / `getLocalDate(...)`
  - `setBigDecimal(...)` / `getBigDecimal(...)`

---

## 4. PostgreSQL JDBC Idioms

- **Generated Keys & Computed Columns:** Use `RETURNING` on `INSERT` where helpful (e.g., `INSERT INTO sales_orders (...) VALUES (...) RETURNING order_id, net_payable, created_at`) so generated columns (`net_payable`, `line_total`, `usable_qty`) populate the returned bean cleanly.
- **Upsert Quotes:** Use PostgreSQL native upsert for `vendor_product_quotes`:
  ```sql
  INSERT INTO vendor_product_quotes (quote_id, vendor_id, product_id, quoted_unit_price, lead_time_days, updated_at)
  VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
  ON CONFLICT (vendor_id, product_id)
  DO UPDATE SET
      quoted_unit_price = EXCLUDED.quoted_unit_price,
      lead_time_days    = EXCLUDED.lead_time_days,
      updated_at        = CURRENT_TIMESTAMP
  RETURNING quote_id, vendor_id, product_id, quoted_unit_price, lead_time_days, updated_at;
  ```
- **Pessimistic Row Locking:** In `JdbcProductDao.findByIdForUpdate(UUID productId)`, execute:
  ```sql
  SELECT * FROM products WHERE product_id = ? FOR UPDATE;
  ```
  Always call this inside `TransactionManager.executeInTransaction(...)`.

---

## 5. Pure JUnit 5 Testing Strategy (No Mockito)

### A. DAO Tests (`src/test/java/com/finlogix/dao/`)

- Connect to a dedicated PostgreSQL test database (`finlogix_test` pre-loaded with `backend/src/main/resources/sql/setup.sql`).
- Use `TestDbSupport` (`@BeforeEach` opens a transaction on `TransactionManager` with `autoCommit = false`; `@AfterEach` unconditionally calls `rollback()` and closes the connection).
- Because `TransactionManager` is re-entrant, even transactional service/integration tests executed inside `TestDbSupport` cleanly roll back at the end of every test, keeping `finlogix_test` spotless.

### B. Service Unit Tests (`src/test/java/com/finlogix/service/`)

- Use manual in-memory fake DAO implementations in `src/test/java/com/finlogix/stub/` (backed by `HashMap` / `ArrayList`) plus a `NoOpTransactionManager` that executes lambdas directly without opening a database connection.
- Fast, deterministic, zero external dependencies, and zero mocking frameworks.

### C. Mandatory Test Coverage Per Module

Every DAO test class and every Service test class MUST include clearly grouped tests (`@Nested` or descriptive `@DisplayName`) for:

1. **Positive Cases:** Standard happy paths and expected side effects.
2. **Negative Cases:** Invalid inputs, missing UUIDs, duplicate keys, Maker == Checker violations, credit limit breaches, insufficient stock, invalid state transitions.
3. **Edge Cases:** Exact numeric boundaries (`0.00` policy limits, `discountPct == maxDiscountPct`, `openExposure + netPayable == creditLimit`, `availableQty == orderedQty`, `damagedQty == receivedQty`, `defectRatePct == 100%`, empty collections, on-time undamaged receipt from `HIGH_RISK` vendor).

---

## 6. Spring Boot 3 & Spring Security 6 Migration Contract

To guarantee effortless migration later, adhere strictly to these boundaries now:

| Current Plain-JDBC Component                       | Future Spring Boot / Spring Security Equivalent                                                                     |
| :------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------ |
| `DatabaseConfig` + `db.properties`                 | `DataSource` (HikariCP) + `application.yml`                                                                         |
| `TransactionManager.executeInTransaction(...)`     | `@Transactional` on `*ServiceImpl` methods                                                                          |
| `dao/impl/Jdbc*Dao` (implements `*Dao`)            | Annotate with `@Repository` (or swap to Spring Data JPA / `NamedParameterJdbcTemplate` without changing interfaces) |
| `service/impl/*ServiceImpl` (constructor-injected) | Annotate with `@Service` (constructor injection auto-wires automatically)                                           |
| `UUID actingUserId` parameter on Service methods   | Populated by REST Controllers from Spring Security `SecurityContextHolder` / JWT `CustomUserPrincipal`              |
| `exceptions/*`                                     | Mapped in a single `@RestControllerAdvice` global exception handler                                                 |
