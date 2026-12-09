# FinLogix — Order State Machines, RBAC Reference & Future REST API Contracts

> **Segment 2 Architecture Note:** These state machines, RBAC rules, and `/api/v1/**` contracts govern the 6 Spring Boot 3 microservices (`8021`–`8026`). Authentication uses custom stateless JWT (`jjwt`) via `JwtAuthInterceptor` and `ActorContext` in `backend/common` (**no `spring-boot-starter-security`**), and inter-service workflows call `/internal/v1/**` over Spring `RestClient` protected by `X-Internal-Service-Key`.

---

## 1. Core Order State Machines

### A. Purchase Order (PO) & Goods Receipt Lifecycle
```text
[Create PO via ProcurementService]
   |-- Zero guardrails tripped
   |      (total_amount <= po_approval_limit
   |       AND all items within price_spike_alert_pct
   |       AND vendor.reliability_status != HIGH_RISK)
   |      --> APPROVED (approved_by = NULL)
   |
   |-- One or more guardrails tripped
   |      (Precedence: RISKY_VENDOR > PRICE_SPIKE > PO_LIMIT_EXCEEDED)
   |      --> PENDING_APPROVAL (+ 1 approval_requests row; + PRICE_SPIKE_ALERT if spiked)
   |             |-- Reviewer != Creator Approves --> APPROVED (approved_by = reviewer)
   |             |-- Reviewer != Creator Rejects  --> REJECTED
   |             |-- Cancel (mandatory reason)    --> CANCELLED (pending approval -> REJECTED)

APPROVED
   |-- Cancel (mandatory reason)                  --> CANCELLED
   |-- Receive Goods / GRN (transactional)        --> RECEIVED
         |- delay_days = MAX(0, actual_received_date - expected_delivery_date)
         |- products.available_qty += usable_qty (received_qty - damaged_qty)
         |- v_vendor_reliability refreshes dynamically
         |- Raises VENDOR_QUALITY_ALERT iff damaged > 0 OR (delay_days > 0 AND HIGH_RISK)
```

### B. Sales Order Lifecycle
```text
[Create Sales Order via SalesService]
   |-- B2B Customer: check open_exposure + net_payable <= credit_limit (else CreditLimitExceededException)
   |-- WALK_IN Customer: force delivery_mode = SHOP_PICKUP, delivery_charge = 0.00, skip credit check
   |
   |-- discount_pct <= shop_policies.max_discount_pct --> AUTO_APPROVED
   |-- discount_pct >  shop_policies.max_discount_pct --> PENDING_APPROVAL (+ DISCOUNT_CAP_EXCEEDED approval)
          |-- Reviewer != Creator Approves            --> APPROVED (approved_by = reviewer)
          |-- Reviewer != Creator Rejects             --> REJECTED

AUTO_APPROVED / APPROVED
   |-- Complete Sale (transactional + SELECT ... FOR UPDATE) --> COMPLETED
         |- Deducts quantity from products.available_qty
         |- Raises LOW_STOCK_ALERT if available_qty < reorder_point (and none open)
```

---

## 2. Single-Shop RBAC Matrix (Enforced via Custom JWT & `ActorContext`)

| Role (`role_code`) | Level | Permitted Modules | Key Permissions |
| :--- | :---: | :--- | :--- |
| `ROLE_SHOP_OWNER` | L1 | Dashboard, Analytics, Finance, Inventory, Procurement, Sales, Approvals, Access | Full authority: edits `shop_policies`, approves POs/Discounts/Risky Vendors, manages staff |
| `ROLE_ACCOUNTANT` | L2 | Dashboard, Analytics, Finance, Approvals | Reviews margins, shock simulator, alerts, vendor losses, approves within Maker != Checker |
| `ROLE_STOREKEEPER` | L3 | Inventory, Procurement (GRN Receipt) | Monitors shortfalls, compares vendors, logs Goods Receipts & damages |
| `ROLE_PROCUREMENT_CLERK` | L3 | Procurement, Inventory (Read-Only) | Manages vendor quotes, raises/cancels POs |
| `ROLE_SALES_OFFICER` | L3 | Sales, Inventory (Stock Qty Only) | Manages B2B/Walk-In customers, sets delivery charges, creates/completes sales (`landed_cost` masked) |

---

## 3. Target REST API Contracts (UUID Route Parameters — `/api/v1/**`)

### Shop Policy & Alerts
- `GET /api/v1/policy` — Returns singleton `shop_policies`.
- `PUT /api/v1/policy` (`ROLE_SHOP_OWNER`, `ROLE_ACCOUNTANT`) — Updates store-wide guardrail thresholds.
- `GET /api/v1/finance/alerts` (`ROLE_SHOP_OWNER`, `ROLE_ACCOUNTANT`) — Lists open `financial_alerts`.
- `POST /api/v1/finance/alerts/{alertId}/resolve` — Marks an alert resolved.
- `POST /api/v1/finance/products/{productId}/reprice` — Updates `selling_price` and resolves open `PRICE_SPIKE_ALERT`s.
- `POST /api/v1/finance/shock-simulation` — Runs supplier inflation & vendor defect shock stress test.

### Inventory & Shortfall Vendor Comparison
- `GET /api/v1/products` — Returns shop stock ledger (masks `landedCost` for `ROLE_SALES_OFFICER`).
- `GET /api/v1/products/shortfalls` — Returns active SKUs where `available_qty < reorder_point`.
- `GET /api/v1/products/{productId}/vendor-comparison` — Returns vendors ranked by `effectiveUnitCost ASC, onTimeRatePct DESC`.

### Vendors, Procurement & GRN
- `GET /api/v1/vendors` / `POST /api/v1/vendors` — Lists active vendors (with reliability scorecards) or registers a supplier.
- `PUT /api/v1/vendors/{vendorId}/quotes` — Upserts `(vendor_id, product_id)` quote.
- `GET /api/v1/purchase-orders` / `POST /api/v1/purchase-orders` — Lists or creates POs with guardrail evaluation.
- `POST /api/v1/purchase-orders/{poId}/cancel` — Cancels `PENDING_APPROVAL` / `APPROVED` PO with mandatory `cancelReason`.
- `POST /api/v1/purchase-orders/{poId}/receive` — Logs GRN receipt, calculates `delayDays`, adds `usableQty`, updates reliability.

### Customers & Sales Orders
- `GET /api/v1/customers` / `POST /api/v1/customers` — Manages `B2B` and `WALK_IN` customers.
- `GET /api/v1/sales-orders` / `POST /api/v1/sales-orders` — Lists or creates sales orders with B2B credit check and delivery charge.
- `POST /api/v1/sales-orders/{orderId}/complete` — Atomically deducts stock (`FOR UPDATE`) and marks order `COMPLETED`.

### Approvals, Users & Analytics
- `GET /api/v1/approvals?status=PENDING` — Lists pending approval queue.
- `POST /api/v1/approvals/{approvalId}/decision` — Processes `APPROVED` / `REJECTED` with strict Maker != Checker enforcement.
- `GET /api/v1/users` / `POST /api/v1/users` / `PUT /api/v1/users/{userId}` — Single-shop staff CRUD.
- `GET /api/v1/analytics/summary` — Portfolio valuation, category breakdown, discount leakage, vendor spend & damage loss, customer credit audit.
- `GET /api/v1/analytics/products/{productId}/traceability` — Linked POs, GRN damage items, and Sales Orders for a SKU.
- `GET /api/v1/analytics/export/csv` — Downloads RFC-4180 SKU unit economics CSV.

---

## 4. Microservice Ownership & Port Routing (`8021`–`8026`)

> **Reserved Ports:** `8020` and `8027`–`8029` are reserved and MUST NOT be assigned to any service below.

| Service | Port | Owned Tables / Views | Public `/api/v1/**` Ownership |
| :--- | :---: | :--- | :--- |
| `auth-policy-service` | `8021` | `roles`, `users`, `user_roles`, `shop_policies` | `/api/v1/auth/**` (`POST /login`, `GET /me`), `/api/v1/users/**`, `/api/v1/policy/**` |
| `inventory-service` | `8022` | `products` | `/api/v1/products`, `/api/v1/products/shortfalls`, `/api/v1/products/{productId}`, `/api/v1/products/{productId}/stock` |
| `procurement-service` | `8023` | `vendors`, `vendor_product_quotes`, `purchase_orders`, `purchase_order_items`, `goods_receipts`, `goods_receipt_items`, `v_vendor_reliability` | `/api/v1/vendors/**`, `/api/v1/purchase-orders/**`, `/api/v1/products/{productId}/vendor-comparison` |
| `sales-service` | `8024` | `customers`, `sales_orders`, `sales_order_items` | `/api/v1/customers/**`, `/api/v1/sales-orders/**` |
| `governance-service` | `8025` | `approval_requests`, `financial_alerts` | `/api/v1/approvals/**`, `/api/v1/finance/**` |
| `analytics-service` | `8026` | Read-only native SQL queries across shared schema | `/api/v1/analytics/**` |

---

## 5. Internal Inter-Service HTTP Contracts (`/internal/v1/**`)

All cross-service calls use Spring `RestClient` and MUST include the `X-Internal-Service-Key` header verified by `InternalServiceAuthInterceptor` (`backend/common`). Public callers must never reach `/internal/v1/**` without a valid service key.

| Target Service (`Port`) | Endpoint | Caller(s) | Responsibility |
| :--- | :--- | :--- | :--- |
| `auth-policy-service` (`8021`) | `GET /internal/v1/policy` | `procurement-service`, `sales-service`, `governance-service` | Returns singleton `shop_policies` thresholds (`poApprovalLimit`, `maxDiscountPct`, `priceSpikeAlertPct`, `minAcceptableMarginPct`, `maxVendorDefectPct`, `minVendorOntimePct`) |
| `auth-policy-service` (`8021`) | `GET /internal/v1/users/{userId}` | `procurement-service`, `sales-service`, `governance-service` | Validates active user existence / retrieves actor display metadata |
| `inventory-service` (`8022`) | `GET /internal/v1/products/{productId}` | `procurement-service`, `sales-service`, `governance-service` | Returns single product snapshot (`landedCost`, `sellingPrice`, `availableQty`, `reorderPoint`, `isActive`) |
| `inventory-service` (`8022`) | `POST /internal/v1/products/batch` | `procurement-service`, `sales-service` | Batch lookup of product snapshots for PO/SO line validation |
| `inventory-service` (`8022`) | `GET /internal/v1/products/shortfalls` | `procurement-service` | Lists active shortfall SKUs (`is_active = TRUE AND available_qty < reorder_point`) for vendor comparison |
| `inventory-service` (`8022`) | `POST /internal/v1/products/receive-stock` | `procurement-service` | Locks product rows (`PESSIMISTIC_WRITE`, `product_id ASC`) and increments `available_qty += usableQty`, bumping `@Version` |
| `inventory-service` (`8022`) | `POST /internal/v1/products/deduct-stock` | `sales-service` | Locks product rows (`PESSIMISTIC_WRITE`, `product_id ASC`), verifies `available_qty >= qty`, deducts stock, bumps `@Version`, and returns updated `availableQty`/`reorderPoint` |
| `inventory-service` (`8022`) | `PATCH /internal/v1/products/{productId}/selling-price` | `governance-service` | Updates `products.selling_price` (`> 0`) during price-spike resolution |
| `procurement-service` (`8023`) | `POST /internal/v1/purchase-orders/{poId}/decision` | `governance-service` | Cascades approval `APPROVED` / `REJECTED` + `approved_by` onto `purchase_orders` (enforcing `created_by != approved_by`) |
| `sales-service` (`8024`) | `POST /internal/v1/sales-orders/{orderId}/decision` | `governance-service` | Cascades approval `APPROVED` / `REJECTED` + `approved_by` onto `sales_orders` (enforcing `created_by != approved_by`) |
| `governance-service` (`8025`) | `POST /internal/v1/approvals` | `procurement-service`, `sales-service` | Creates single `approval_requests` row (`PURCHASE_ORDER` or `SALES_ORDER`) with trigger precedence and `thresholdText` |
| `governance-service` (`8025`) | `POST /internal/v1/approvals/cancel-by-entity` | `procurement-service` | Cascades linked `PENDING` approvals to `REJECTED` when a PO is cancelled (`"PO Cancelled: " + cancelReason`) |
| `governance-service` (`8025`) | `POST /internal/v1/alerts` | `procurement-service`, `sales-service` | Persists `PRICE_SPIKE_ALERT`, `VENDOR_QUALITY_ALERT`, or deduplicated `LOW_STOCK_ALERT` |
