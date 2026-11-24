# FinLogix — Agent Operating Rules & Architecture Context

## 1. Product Identity & Scope (Strict Constraints)
FinLogix is a **Financial Resilience & Operations Platform** under the Strategic Business Growth (SGB) domain, built specifically for a **newly started, single-warehouse sports shop** (**Victory Sports Emporium**) managed by a **Shop Owner** and a small hired staff (3–5 employees).

### Hard Architectural Boundaries (DO NOT REINTRODUCE)
- **Single Warehouse Only:** There is exactly ONE shop/godown. Never generate multi-warehouse switchers, "+ Add New Warehouse" modals, `facility_id` / `warehouse_id` foreign keys, or per-branch threshold tables.
- **No Logistics Module:** Do NOT create or link `frontend/logistics/`, 3PL carrier trackers, freight calculators, or inter-warehouse stock transfers. Delivery is handled strictly via `delivery_mode` (`SHOP_PICKUP` | `LOCAL_DELIVERY`) and a flat `delivery_charge` entered by the Sales Officer on a Sales Order.
- **No Multi-Tenant / Level 0 Admin:** Do NOT include Platform Administrator (`ROLE_SOFTWARE_ADMIN` / L0), `businesses` / `tenants` tables, or `business_id` columns. Access control is strictly for one shop (Shop Owner + hired staff).
- **Single Business Vertical (Sports Goods):** All SKUs, units, vendors, and customers belong to **Victory Sports Emporium** (Cricket, Football, Badminton, Fitness gear).

---

## 2. Tech Stack & Conventions
- **Prototype Frontend:** Semantic HTML5, CSS3 (`frontend/assets/css/style.css` green finance theme, `.modal-overlay`, `.clickable-row`, `.bar-chart`), and Vanilla ES6+ JavaScript backed by `window.FinLogixDB` (`localStorage` + `frontend/data/seed_data.json`).
- **Target Production Stack:**
  - **Backend:** Java 17, Spring Boot 3.x, Spring Security 6 (JWT + Method-Level `@PreAuthorize` RBAC).
  - **Persistence Hybrid Strategy:**
    - **Spring Data JPA:** Transactional CRUD, entity lifecycle, audit logs, and `@Lock(LockModeType.PESSIMISTIC_WRITE)` during stock deductions.
    - **Spring JDBC (`NamedParameterJdbcTemplate`):** Read-heavy analytics dashboards, vendor reliability scorecards, and Shortfall Vendor Comparison queries.
  - **Database:** PostgreSQL with native **`UUID`** primary/foreign keys (`UUID PRIMARY KEY DEFAULT gen_random_uuid()` mapped to `java.util.UUID` / `@GeneratedValue(strategy = GenerationType.UUID)`).
  - **Frontend (Production):** Angular (Standalone Components, Reactive Forms, Signals/RxJS) styled with Tailwind CSS.

### Global Coding Standards
- **Currency Precision:** Never use `Double` or `Float` for money, prices, margins, or delivery charges in Java; always use `java.math.BigDecimal` mapped to `NUMERIC(12,2)` or `NUMERIC(14,2)` in PostgreSQL. In JS, always compute with numeric values and format via `db.formatINR()`.
- **Human-Readable Codes vs. UUIDs:** Use `UUID` for all PKs, FKs, joins, and REST route parameters, while displaying clean unique codes (`SPT-BAT-KW01`, `PO-2026-001`, `SO-2026-101`) in UI tables and invoices.
- **XSS Safety:** Always sanitize dynamic strings in Vanilla JS templates using `window.escapeHTML()`.
- **Single Source of Shared UI:** Shared sidebar navigation, RBAC filtering, and topbar badges (`Active Alerts` + `Pending Approvals`) live exclusively in `frontend/assets/js/common.js`.

---

## 3. Canonical Documentation Pointers
Before modifying schemas, APIs, seed data, or UI workflows, read:
- **Execution Plan & Checklist:** `task.md`
- **PostgreSQL Tables, UUID Keys & Views:** `docs/database-schema.md`
- **Order State Machines & REST API Contracts:** `docs/api-and-state-machines.md`

---

## 4. Core Business Guardrails (Must Enforce Everywhere)
1. **Maker ≠ Checker:** No user may approve a Purchase Order or Sales Order they created. Enforce at both UI (`db.canApprove()`), Spring Service, and PostgreSQL (`CHECK (created_by <> approved_by)`) levels.
2. **Usable Stock Math (Goods Receipt / GRN):** Receiving a PO requires logging `received_qty`, `damaged_qty`, `actual_received_date`, `issue_tag`, GRN reference number, and receipt document upload. Only `usable_qty = received_qty - damaged_qty` increments shop inventory.
3. **Vendor Reliability & Effective Unit Cost:** Calculate rolling `on_time_rate_pct`, `defect_rate_pct`, `avg_late_days`, and `total_damage_loss_inr` per vendor directly from `goods_receipts` + `goods_receipt_items` via `v_vendor_reliability`. Always expose:
   ```
   effective_unit_cost = quoted_unit_price / (1 - (defect_rate_pct / 100))
   ```
4. **High-Risk Vendor Approval Gate:** A vendor whose `defect_rate_pct > shop_policies.max_vendor_defect_pct` OR `on_time_rate_pct < shop_policies.min_vendor_ontime_pct` is automatically flagged `HIGH_RISK`. Ordering from a `HIGH_RISK` vendor displays a prominent warning banner and automatically routes the PO to Shop Owner Approval (`RISKY_VENDOR`).
5. **Singleton Store-Wide Policy Sync:** Finance manages a single `shop_policies` row (`is_singleton = TRUE`). Sales quotations, Procurement price-spike checks, and Vendor Risk flags must dynamically read from this single policy record.
6. **Customer Types & Credit Protection:**
   - **Registered B2B Customers** (schools, sports academies, gyms) have GSTIN and an approved `credit_limit`; block new quotes if `existing_exposure + net_payable > credit_limit`.
   - **Walk-In / Cash Customers** (`customer_type = 'WALK_IN'`) require no GSTIN or credit check and default to `SHOP_PICKUP` (`₹0` delivery charge).
7. **Sales Cost Confidentiality:** Level 3 Sales Officers may view `available_qty` and `selling_price`, but `landed_cost` and unit margin % must remain masked (Level 1 / Level 2 only).

---

## 5. Mandatory UI/UX Patterns
- **Clickable Table Drill-Downs:** Stock Shortfalls, Approvals Queue, and Analytics SKU Matrix must hide detail views on initial load and render **only the single clicked row's detail card** below the table.
- **Compact Headers + Popup Modals:** Creation and edit workflows (`+ New Customer`, `+ Create User`, `Edit User Access`, `Cancel PO Reason`, `Receive Goods & Log Damages`) must open in `.modal-overlay` popups and auto-close (`window.location.hash = ""`) after successful submission.
- **Vendor Quote Selection & Redirect:** Vendor catalog tables must provide row checkboxes so staff select only needed items, adjust quantities, and auto-redirect to `procurement/orders.html` upon PO generation.
- **Topbar Quick Navigation:** Every page topbar displays live `Active Alerts` and `Pending Approvals` badges refreshed via `window.refreshTopbarBadges()`.
