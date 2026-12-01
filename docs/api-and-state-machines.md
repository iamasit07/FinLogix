# FinLogix — Order State Machines, RBAC Reference & Future REST API Contracts

> **Phase Note:** REST controllers and Spring Security RBAC enforcement are deferred until the Spring migration phase. The state machines below govern the current plain-JDBC Service layer, while the RBAC matrix and REST contracts serve as the target specification for the frontend prototype and future Spring controllers.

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

## 2. Single-Shop RBAC Matrix (Reference for Frontend & Future Spring Security)

| Role (`role_code`) | Level | Permitted Modules | Key Permissions |
| :--- | :---: | :--- | :--- |
| `ROLE_SHOP_OWNER` | L1 | Dashboard, Analytics, Finance, Inventory, Procurement, Sales, Approvals, Access | Full authority: edits `shop_policies`, approves POs/Discounts/Risky Vendors, manages staff |
| `ROLE_ACCOUNTANT` | L2 | Dashboard, Analytics, Finance, Approvals | Reviews margins, shock simulator, alerts, vendor losses, approves within Maker != Checker |
| `ROLE_STOREKEEPER` | L3 | Inventory, Procurement (GRN Receipt) | Monitors shortfalls, compares vendors, logs Goods Receipts & damages |
| `ROLE_PROCUREMENT_CLERK` | L3 | Procurement, Inventory (Read-Only) | Manages vendor quotes, raises/cancels POs |
| `ROLE_SALES_OFFICER` | L3 | Sales, Inventory (Stock Qty Only) | Manages B2B/Walk-In customers, sets delivery charges, creates/completes sales (`landed_cost` masked) |

---

## 3. Target REST API Contracts (UUID Route Parameters — Future Spring Controllers)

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
