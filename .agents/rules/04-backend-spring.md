---
trigger: glob
globs: "**/*.java, **/pom.xml, **/*.sql, **/*.yml, **/*.properties"
description: "Java 17, Spring Boot 3, Spring Security 6, hybrid JPA/JDBC persistence, and Maker-Checker backend standards."
---

# Backend Engineering Standards (Java 17 + Spring Boot 3)

## 1. Package & Layer Structure
Organize code by domain module under `com.sgb.resilience`:
- `security/` — JWT filters, `CustomUserPrincipal` (stores `userId`, `businessId`, and `Set<Role>`), `@PreAuthorize` helpers.
- `common/` — Global exception handler (`ProblemDetail` RFC 7807), Maker-Checker validator, audit base entities.
- `tenant/` — Level 0 (`SOFTWARE_ADMIN`) tenant provisioning & Level 1 (`BUSINESS_OWNER`) settings/user management.
- `procurement/` — Vendors, quotations, PO execution, 3rd-party inbound tracking, vendor invoices.
- `inventory/` — Warehouse stock, Reorder Point (ROP) auto-drafter, Buy-vs-Direct-Transfer JDBC calculator.
- `logistics/` — Freight rate calculator, Transportation Orders (TO), Shipping Orders (SO).
- `sales/` — Customer quotes, discount band validation, billing.
- `finance/` — Accountant alerts (`PRICE_SPIKE_ALERT`), margin configuration, cash-flow & capex analytics.

## 2. Hybrid Persistence Rules (Spring Data JPA vs. Spring JDBC)
- **When to use Spring Data JPA:**
  - All state-changing commands (`POST`, `PUT`, `PATCH`), entity lifecycle transitions, and audit logging.
  - **Mandatory Stock Locking:** Always use `@Lock(LockModeType.PESSIMISTIC_WRITE)` on `WarehouseInventoryRepository.findByWarehouseIdAndProductIdForUpdate(...)` before deducting or reserving stock to satisfy Rule 6 (Non-Negative Inventory).
- **When to use Spring JDBC (`NamedParameterJdbcTemplate`):**
  - The **Buy vs. Direct Split Transfer Calculator** (aggregates surplus stock across candidate warehouses, historical unit costs, latest vendor quotes, and distance-based freight in a single read query).
  - The **Accountant & Senior Manager Dashboards** (cash locked in inventory, margin erosion simulations, warehouse capex metrics).

## 3. Financial Precision (`BigDecimal` Only)
- Never use `double` or `float` for currency, tax, discount percentages, or freight rates.
- Use `java.math.BigDecimal` with scale `2` and `RoundingMode.HALF_UP` for currency, and scale `4` for intermediate percentage calculations.

## 4. Maker-Checker & Auto-Escalation Implementation Pattern
Every approval service method (`approvePurchaseOrder`, `approveSalesDiscount`, `approveMarginException`) must call `MakerCheckerGuard.validateApprover(createdByUserId, currentPrincipal)`:
1. If `createdByUserId.equals(currentPrincipal.getUserId())`, throw `SelfApprovalForbiddenException` (HTTP 403).
2. When a request enters `PENDING_APPROVAL`, check if the tenant has any active Level 2 user (`ROLE_SENIOR_MANAGER` or `ROLE_ACCOUNTANT`) whose `userId != createdByUserId`.
3. If count is `0`, set `assigned_approver_role = 'ROLE_BUSINESS_OWNER'` (automatic upward escalation to Level 1).

## 5. Multi-Tenant Data Isolation
- Every query and command for Levels 1–3 MUST filter by `currentPrincipal.getBusinessId()`.
- Never accept `businessId` from a client request body for Level 1–3 endpoints; always extract it from the authenticated JWT security context.