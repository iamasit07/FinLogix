# FinLogix — Agent Operating Rules & Architecture Context

## 1. Project Identity & Strict Architectural Boundaries

**FinLogix** is a single-shop **Financial Resilience & Operations Platform** built for **Victory Sports Emporium** — a newly started small sports-goods retail business operating out of **one shop and attached backroom godown** with a Shop Owner and small staff (3–5 employees).

### Hard Boundaries (NEVER Reintroduce)

- **Single Warehouse / Single Shop Only:** Zero multi-warehouse switchers, zero `warehouse_id` or `facility_id` columns, zero inter-warehouse transfers.
- **No Logistics Module:** Zero `logistics` package, zero 3PL carrier trackers, zero freight calculators. Customer delivery is handled solely via `sales_orders.delivery_mode` (`SHOP_PICKUP` | `LOCAL_DELIVERY`) and `sales_orders.delivery_charge`.
- **No Multi-Tenancy / No Level 0 Admin:** Zero `businesses` or `tenants` tables, zero `business_id` / `tenant_id` columns, zero `ROLE_SOFTWARE_ADMIN` or `ROLE_BUSINESS_OWNER`.
- **Sports Retail Domain Only:** All products, quotes, orders, vendors, and customers belong to **Victory Sports Emporium** (Cricket, Football, Badminton, Fitness gear).

---

## 2. Canonical Documentation & Source-of-Truth Priority

Read the relevant specification before writing or modifying any code. If a conflict ever arises, resolve it in this exact order:

1. `AGENTS.md` — Global boundaries, active Segment 2 microservices stack, security, persistence, and coding standards (this file).
2. `backend/sql/setup.sql` — Executable PostgreSQL 13+ DDL, indexes, and `v_vendor_reliability` view (shared across all microservices).
3. `docs/database-schema.md` — Synced schema reference, generated columns, and PostgreSQL type mappings.
4. `docs/business-logic.md` — Exact formulas, rounding rules, guardrail precedence, transactions, locking, and exception mappings.
5. `docs/api-and-state-machines.md` — Order state machines, 5-role RBAC matrix, public `/api/v1/**` REST contracts, service ownership & port routing (`8021`–`8026`), and `/internal/v1/**` inter-service HTTP contracts.
6. `task.md` — Completed Segment 1 record (Foundation, Phase 0, Modules 1–8) and active Segment 2 microservices checklist (`MS-Phase 0` through `MS-Phase 4`).
7. `docs/backend-jdbc-guide.md` — **ARCHIVED / SEGMENT 1 REFERENCE ONLY.** Do NOT apply plain-JDBC `BaseDao` or `TransactionManager` patterns to Segment 2 Spring Data JPA services.

---

## 3. Current Phase & Tech Stack

### Active Phase: Segment 2 — Spring Boot 3 Microservices (`backend/`)

- **Language & Build:** Java 17, multi-module Maven (`backend/pom.xml`) with Spring Boot 3.x (`spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `spring-boot-starter-test`).
- **Multi-Module Layout (`backend/`):**
  - `common` — **Plain shared JAR** (`<packaging>jar</packaging>`, **NOT** a Spring Boot fat JAR; do NOT configure `spring-boot-maven-plugin` repackage on `common`). Holds shared domain enums, custom `FinLogixException` hierarchy, shared utilities (`MoneyUtils`, `ValidationUtils`, `PasswordHashUtils`, `CodeGenerator`, `CsvUtils`), custom stateless JWT (`jjwt`) utilities, `JwtAuthInterceptor`, `InternalServiceAuthInterceptor`, `ActorContext`, `GlobalExceptionHandler` (`@RestControllerAdvice`), shared CORS config, and internal cross-service DTOs.
  - **6 Spring Boot 3 Microservices (Reserved ports `8020` and `8027`–`8029` must NOT be used):**
    1. `auth-policy-service` — port `8021` (`roles`, `users`, `user_roles`, `shop_policies`; JWT login/me, staff CRUD, singleton shop policy)
    2. `inventory-service` — port `8022` (`products`; SKU catalog, single-shop stock ledger, active shortfalls, pessimistic stock adjustments/deductions)
    3. `procurement-service` — port `8023` (`vendors`, `vendor_product_quotes`, `purchase_orders`, `purchase_order_items`, `goods_receipts`, `goods_receipt_items`, `v_vendor_reliability`; vendor comparison, PO guardrails, PO cancellation, GRN receipt)
    4. `sales-service` — port `8024` (`customers`, `sales_orders`, `sales_order_items`; B2B/Walk-In customers, B2B credit exposure gate, discount policy gate, sale completion)
    5. `governance-service` — port `8025` (`approval_requests`, `financial_alerts`; approval queue, Maker != Checker decisions, alerts, price-spike repricing, supply chain shock simulator)
    6. `analytics-service` — port `8026` (read-only native SQL queries via its own JPA/DB connection across the shared schema; portfolio summary, SKU traceability, RFC-4180 CSV export)
- **Persistence & Database Access:**
  - Single shared PostgreSQL 13+ database schema defined in `backend/sql/setup.sql`.
  - Spring Data JPA (`spring-boot-starter-data-jpa`) + Hibernate + `org.postgresql:postgresql`.
  - Each of the 6 services runs its own HikariCP connection pool configured with `maximum-pool-size: 5`, `spring.jpa.open-in-view: false`, and `spring.jpa.hibernate.ddl-auto: validate` (or `none`).
  - `analytics-service` (`8026`) executes read-only native SQL queries via its own JPA/DB connection (`EntityManager` / `@Query(nativeQuery = true)`).
- **Inter-Service Communication:**
  - Cross-service workflows communicate over synchronous HTTP using Spring `RestClient` targeting `/internal/v1/**`.
  - Every `/internal/v1/**` endpoint MUST be protected by the `X-Internal-Service-Key` header validated by `InternalServiceAuthInterceptor` from `backend/common`.
- **Authentication & Authorization (NO Spring Security):**
  - Custom stateless JWT (`jjwt`) implemented in `backend/common` via `JwtAuthInterceptor` and `ActorContext`.
  - **Do NOT add or use `spring-boot-starter-security`** (no `SecurityFilterChain`, no `SecurityContextHolder`).
  - REST controllers MUST derive `actorId` (`UUID`) and roles from `ActorContext` (populated from the validated JWT) — **NEVER** trust user identity (`createdBy`, `actingUserId`, `reviewerUserId`, etc.) supplied in request JSON bodies.
- **Testing Conventions (Segment 2):**
  - JUnit 5 (`spring-boot-starter-test`) across `backend/common` and every microservice: unit tests for domain logic/utilities, `@WebMvcTest` / MockMvc tests for controllers, `JwtAuthInterceptor`, `InternalServiceAuthInterceptor`, and `GlobalExceptionHandler`, `RestClient` client tests (`MockRestServiceServer`), and PostgreSQL integration tests against `finlogix_test` pre-loaded with `backend/sql/setup.sql`.
  - Every module MUST include positive, negative, and edge-case tests. Never `@Disabled`, skip, or weaken PostgreSQL/integration tests to force a green build.
- **Legacy Reference (`backend/_legacy_jdbc_ref/`):**
  - During migration, the completed Segment 1 plain-JDBC codebase lives read-only under `backend/_legacy_jdbc_ref/` as a reference for domain rules and edge cases.
  - Never modify or import code from `backend/_legacy_jdbc_ref/`. It will be deleted in **MS-Phase 4**.

### Completed Prototype (`frontend/`)

- Semantic HTML5, CSS3 (`frontend/assets/css/style.css`), and Vanilla ES6+ JS backed by `frontend/assets/js/db.js` and `frontend/data/seed_data.json` (v2.0.0 UUID schema). Keep frontend untouched while migrating the Java backend unless explicitly asked.

---

## 4. Non-Negotiable Engineering Standards

- **Monetary Precision:** Never use `double` or `float` for money, unit prices, discounts, delivery charges, margins, or percentages. Always use `java.math.BigDecimal` (scale `2`, `RoundingMode.HALF_UP` for persisted/returned values; scale `6` for intermediate division) mapped to PostgreSQL `NUMERIC`.
- **Native UUIDs:** Every primary and foreign key uses `java.util.UUID`. Human-readable display codes (`SPT-BAT-KW01`, `PO-2026-001`, `SO-2026-101`) remain separate `UNIQUE VARCHAR` columns.
- **JPA & SQL Safety:**
  - Never concatenate user input into native SQL or JPQL strings; use bound parameters exclusively.
  - PostgreSQL `GENERATED ALWAYS AS (...) STORED` columns (`purchase_order_items.line_total`, `goods_receipt_items.usable_qty`, `sales_orders.net_payable`, `sales_order_items.line_total`) MUST be mapped with `insertable = false, updatable = false` on JPA entities and never written in `INSERT`/`UPDATE` statements.
- **Concurrency & Locking:**
  - Map `products.version` with JPA `@Version` for optimistic locking.
  - Acquire `LockModeType.PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`, ordered by `product_id ASC` to avoid deadlocks) inside `@Transactional` before deducting or incrementing `products.available_qty`.
- **Clean Dependency Boundaries:** Services MUST depend on Spring Data repositories and typed `RestClient` collaborators via constructor injection, with `ActorContext` resolved at the web boundary and passed explicitly into service methods.
- **Core Business Invariants:**
  1. **Maker != Checker:** No user may approve OR reject a Purchase Order or Sales Order they initiated (`created_by != approved_by` and `requested_by != reviewed_by`).
  2. **Usable Stock Math (GRN):** Only `usable_qty = received_qty - damaged_qty` increments `products.available_qty`. Reject `damaged_qty > received_qty`.
  3. **Non-Negative Stock:** `products.available_qty` can never drop below `0`; lock product rows with `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`, ordered by `product_id ASC`) before deducting stock on sale completion.
  4. **Singleton Policy Sync:** All approval limits, discount caps, price-spike tolerances, and vendor risk thresholds are read dynamically from the single `shop_policies` row (`is_singleton = TRUE`), allowing exact `0.00` values.
  5. **Single Approval per PO:** When multiple PO guardrails trip simultaneously, create exactly ONE `approval_requests` row using precedence `RISKY_VENDOR > PRICE_SPIKE > PO_LIMIT_EXCEEDED` with combined `threshold_text`.
