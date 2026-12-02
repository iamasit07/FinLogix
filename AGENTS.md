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

1. `AGENTS.md` — Global boundaries, active stack, and coding standards (this file).
2. `backend/src/main/resources/sql/setup.sql` — Executable PostgreSQL 13+ DDL, indexes, and `v_vendor_reliability` view.
3. `docs/database-schema.md` — Synced schema reference, generated columns, and PostgreSQL-to-JDBC type mappings.
4. `docs/business-logic.md` — Exact formulas, rounding rules, guardrail precedence, transactions, locking, and exception mappings.
5. `docs/backend-jdbc-guide.md` — Maven project layout, `BaseDao` & `TransactionManager` patterns, pure JUnit 5 testing rules, and Spring migration readiness.
6. `docs/api-and-state-machines.md` — Order state machines, deferred 5-role RBAC matrix, and future REST API contracts.
7. `task.md` — Phased backend execution checklist (Phase 0 + 8 modules).

---

## 3. Current Phase & Tech Stack

### Active Phase: Plain Java + JDBC + JUnit 5 Backend (`backend/`)

- **Language & Build:** Java 17+, Maven (`pom.xml`), base package `com.finlogix`.
- **Allowed Dependencies ONLY:**
  - `org.postgresql:postgresql` (PostgreSQL JDBC driver)
  - `org.junit.jupiter:junit-jupiter` (JUnit 5 — **NO Mockito**, **NO Spring**, **NO Hibernate/JPA**)
- **Architecture:** Monolithic package-by-layer (`config`, `exceptions`, `enums`, `beans`, `dto`, `dao`, `dao.impl`, `service`, `service.impl`).
- **Scope:** Implement `BaseDao`, `DatabaseConfig`, `TransactionManager`, custom exceptions, enums, beans, DTOs, DAO interfaces + plain JDBC implementations, Service interfaces + constructor-injected implementations, and comprehensive JUnit 5 tests (positive, negative, and edge cases for every DAO and Service).
- **Deferred Scope (Spring Phase):** Authentication, JWT, REST controllers, and role-based permission checks (RBAC) are intentionally deferred. However, every write service method MUST accept `UUID actingUserId` so PostgreSQL `NOT NULL` audit columns (`created_by`, `received_by`, `requested_by`, `reviewed_by`, `updated_by`) and `CHECK (created_by <> approved_by)` Maker-Checker constraints are enforced right now.

### Completed Prototype (`frontend/`)

- Semantic HTML5, CSS3 (`frontend/assets/css/style.css`), and Vanilla ES6+ JS backed by `frontend/assets/js/db.js` and `frontend/data/seed_data.json` (v2.0.0 UUID schema). Keep frontend untouched while building the Java backend unless explicitly asked.

---

## 4. Non-Negotiable Engineering Standards

- **Monetary Precision:** Never use `double` or `float` for money, unit prices, discounts, delivery charges, margins, or percentages. Always use `java.math.BigDecimal` (scale `2`, `RoundingMode.HALF_UP` for persisted/returned values; scale `6` for intermediate division) mapped to PostgreSQL `NUMERIC`.
- **Native UUIDs:** Every primary and foreign key uses `java.util.UUID` bound via `PreparedStatement.setObject(idx, uuid)` and read via `ResultSet.getObject("col", UUID.class)`. Human-readable display codes (`SPT-BAT-KW01`, `PO-2026-001`, `SO-2026-101`) remain separate `UNIQUE VARCHAR` columns.
- **SQL Safety:** Use `PreparedStatement` exclusively. Never concatenate user input into SQL strings. Never include PostgreSQL `GENERATED ALWAYS AS (...) STORED` columns (`line_total`, `usable_qty`, `net_payable`) in `INSERT` or `UPDATE` statements.
- **Spring Migration Readiness:** Services MUST depend exclusively on DAO interfaces via constructor injection. Never instantiate `new Jdbc*Dao()` inside any service implementation.
- **Core Business Invariants:**
  1. **Maker != Checker:** No user may approve OR reject a Purchase Order or Sales Order they initiated (`created_by != approved_by` and `requested_by != reviewed_by`).
  2. **Usable Stock Math (GRN):** Only `usable_qty = received_qty - damaged_qty` increments `products.available_qty`. Reject `damaged_qty > received_qty`.
  3. **Non-Negative Stock:** `products.available_qty` can never drop below `0`; lock product rows with `SELECT ... FOR UPDATE` (ordered by `product_id ASC`) before deducting stock on sale completion.
  4. **Singleton Policy Sync:** All approval limits, discount caps, price-spike tolerances, and vendor risk thresholds are read dynamically from the single `shop_policies` row (`is_singleton = TRUE`), allowing exact `0.00` values.
  5. **Single Approval per PO:** When multiple PO guardrails trip simultaneously, create exactly ONE `approval_requests` row using precedence `RISKY_VENDOR > PRICE_SPIKE > PO_LIMIT_EXCEEDED` with combined `threshold_text`.
