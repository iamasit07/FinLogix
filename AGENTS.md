# SGB: Small Business Finance Resilience Platform - FinLogix

## Project Overview
A multi-tenant B2B web application designed under the Strategic Growth Business (SGB) domain to give small shipping, logistics, and supply chain businesses real-time control over procurement, inventory, logistics, sales, and working capital.

## Tech Stack & Architectural Boundaries
- **Backend:** Java 17, Spring Boot 3.x, Spring Security 6 (JWT + Method-Level RBAC)
- **Persistence Hybrid Strategy:**
  - **Spring Data JPA:** Use for all transactional CRUD operations, entity lifecycle management, audit logging, and pessimistic row locking (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) during stock deductions.
  - **Spring JDBC (`NamedParameterJdbcTemplate`):** Use for read-heavy financial dashboards, multi-warehouse stock aggregations, and the **Buy vs. Direct Transfer Fulfillment Calculator**.
- **Database:** PostgreSQL (strict foreign keys, `NUMERIC(12,2)` for all currency/prices, `CHECK (quantity_available >= 0)` constraints).
- **Frontend:** Angular (Standalone Components, Reactive Forms, Signals/RxJS, Functional Route Guards & HTTP Interceptors) styled with Tailwind CSS.

## Canonical Documentation Pointers
Before generating database migrations, entities, services, or controllers, read the relevant specification:
- PostgreSQL Tables, Enums & Constraints: @docs/database-schema.md
- Order State Machines & REST API Contracts: @docs/api-and-state-machines.md

## Global Coding Standards
- Never use `Double` or `Float` for money, prices, margins, or freight charges in Java; always use `java.math.BigDecimal` mapped to `NUMERIC(12,2)` in PostgreSQL.
- Every business table must be tenant-scoped via `business_id` (except Level 0 platform admin tables).
- Enforce RBAC both at the Spring Security API layer (`@PreAuthorize`) and Angular route/UI visibility layer.

# Project Instructions & Agent Rules
Before making any code changes, read and strictly follow the rules and architecture docs located in this repository:

* **Core Agent Rules:** Read all `.md` files inside `.agent/rules/` for coding standards, workflows, and constraints.
* **Project Documentation:** Read `docs/architecture.md` and `docs/conventions.md` for system design and API guidelines.
