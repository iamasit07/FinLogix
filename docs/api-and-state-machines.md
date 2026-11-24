# FinLogix — Order State Machines & REST API Contracts (Single-Warehouse Sports Shop)

## 1. Role-Based Access Control Matrix (Single Shop)

| Role (`role_code`)       | Level | Permitted Sidebar Modules                                                       | Key Permissions                                                                                          |
| :----------------------- | :---: | :------------------------------------------------------------------------------ | :------------------------------------------------------------------------------------------------------- |
| `ROLE_SHOP_OWNER`        |  L1   | Dashboard, Analytics, Finance, Inventory, Procurement, Sales, Approvals, Access | Full authority: edits `shop_policies`, approves POs/Discounts/Risky Vendors, manages staff               |
| `ROLE_ACCOUNTANT`        |  L2   | Dashboard, Analytics, Finance, Approvals                                        | Reviews margins, stress-test simulator, discount leakage, vendor losses, approves within Maker ≠ Checker |
| `ROLE_STOREKEEPER`       |  L3   | Inventory, Procurement (GRN Receipt Only)                                       | Tracks stock shortfalls, compares vendors, logs Goods Receipts & damaged units                           |
| `ROLE_PROCUREMENT_CLERK` |  L3   | Procurement, Inventory (Read-Only)                                              | Manages vendor catalog quotes, raises/cancels POs                                                        |
| `ROLE_SALES_OFFICER`     |  L3   | Sales, Inventory (Stock Qty Only)                                               | Registers B2B/Walk-In customers, sets delivery charges, creates quotes & completes sales                 |

_Confidentiality Rule:_ `ROLE_SALES_OFFICER` receives `landed_cost: null` and `unit_margin_pct: null` from inventory endpoints.

---

## 2. Core State Machines

### A. Purchase Order (PO) & Goods Receipt Lifecycle

```text
[Select Vendor Catalog Items / Click Shortfall Vendor -> Raise PO]
   ├── Passes ALL checks:
   │      total_amount <= shop_policies.po_approval_limit
   │      AND price variance <= shop_policies.price_spike_alert_pct
   │      AND vendor.reliability_status != 'HIGH_RISK'
   │      └──> APPROVED
   └── Triggers ANY guardrail (PO_LIMIT_EXCEEDED | PRICE_SPIKE | RISKY_VENDOR)
          └──> PENDING_APPROVAL (creates approval_requests row)
                 ├── Owner/Accountant Approves (reviewer != creator) ──> APPROVED
                 └── Owner/Accountant Rejects  ────────────────────────> REJECTED

APPROVED ──(Cancel Modal + Mandatory cancel_reason)──> CANCELLED
APPROVED ──(Receive Goods Modal + GRN Doc + Damage/Date Audit)──> RECEIVED
             ├─> Calculates delay_days = actual_received_date - expected_delivery_date
             ├─> Increments products.available_qty strictly by usable_qty (received_qty - damaged_qty)
             ├─> Refreshes v_vendor_reliability scorecard automatically
             └─> Raises VENDOR_QUALITY_ALERT if damaged_qty > 0 or vendor drops to HIGH_RISK
```

### B. Sales Order Lifecycle (With Sales-Entered Delivery Charges)

```text
[Select Customer (B2B or Walk-In) -> Choose Sports Items -> Enter Discount % + Delivery Mode/Charge]
   ├── B2B Credit Check (customer_type == 'B2B'):
   │      If existing_open_exposure + net_payable > credit_limit ──> BLOCKED (HTTP 422)
   ├── Discount Policy Check (reads shop_policies.max_discount_pct):
   │      If discount_pct <= max_discount_pct ──> AUTO_APPROVED
   │      If discount_pct >  max_discount_pct ──> PENDING_APPROVAL (DISCOUNT_CAP_EXCEEDED)
   │             ├── Owner/Accountant Approves (reviewer != creator) ──> APPROVED
   │             └── Owner/Accountant Rejects  ────────────────────────> REJECTED
   └── Finalization:
          AUTO_APPROVED / APPROVED ──(Complete Sale / Handover)──> COMPLETED
             └─> Atomically deducts ordered quantity from products.available_qty (pessimistic lock)
```

---

## 3. REST API Contracts (UUID Route Parameters)

### Finance & Shop-Wide Policy

- `GET /api/v1/policy` (`L1`, `L2`, `L3` read-only for UI caps) — Returns singleton `shop_policies`.
- `PUT /api/v1/policy` (`ROLE_SHOP_OWNER`) — Updates `poApprovalLimit`, `maxDiscountPct`, `priceSpikeAlertPct`, `maxVendorDefectPct`, `minVendorOntimePct`.
- `GET /api/v1/finance/alerts` (`ROLE_SHOP_OWNER`, `ROLE_ACCOUNTANT`) — Lists active `PRICE_SPIKE_ALERT`, `LOW_STOCK_ALERT`, `VENDOR_QUALITY_ALERT`, `MARGIN_EROSION_ALERT`.
- `POST /api/v1/finance/alerts/{alertId}/resolve` (`ROLE_SHOP_OWNER`, `ROLE_ACCOUNTANT`) — Reprices product or acknowledges alert.

### Inventory & Shortfall Vendor Comparison

- `GET /api/v1/products` (`All Authenticated`) — Returns shop stock ledger (masks `landedCost` for `ROLE_SALES_OFFICER`).
- `GET /api/v1/products/shortfalls` (`ROLE_SHOP_OWNER`, `ROLE_STOREKEEPER`, `ROLE_PROCUREMENT_CLERK`) — Returns SKUs where `available_qty < reorder_point`.
- `GET /api/v1/products/{productId}/vendor-comparison` (`ROLE_SHOP_OWNER`, `ROLE_STOREKEEPER`, `ROLE_PROCUREMENT_CLERK`) — Returns ranked vendors with **Effective Unit Cost**:

```json
{
  "productId": "8f14e45f-ea2a-4b11-9c01-100000000001",
  "skuCode": "SPT-BAT-KW01",
  "productName": "Grade-A Kashmir Willow Cricket Bat",
  "availableQty": 12,
  "reorderPoint": 30,
  "recommendedReorderQty": 40,
  "vendorOptions": [
    {
      "vendorId": "a1b2c3d4-0001-4000-8000-000000000001",
      "legalName": "Apex Sporting Goods Co.",
      "quotedUnitPrice": 1450.0,
      "leadTimeDays": 3,
      "onTimeRatePct": 96.0,
      "defectRatePct": 1.0,
      "effectiveUnitCost": 1464.65,
      "reliabilityStatus": "RELIABLE",
      "requiresOwnerApproval": false,
      "isRecommended": true
    },
    {
      "vendorId": "a1b2c3d4-0001-4000-8000-000000000002",
      "legalName": "Metro Cheap Sports Traders",
      "quotedUnitPrice": 1320.0,
      "leadTimeDays": 5,
      "onTimeRatePct": 60.0,
      "defectRatePct": 14.0,
      "effectiveUnitCost": 1534.88,
      "reliabilityStatus": "HIGH_RISK",
      "requiresOwnerApproval": true,
      "isRecommended": false
    }
  ]
}
```

### Vendors & Procurement

- `GET /api/v1/vendors` — Returns active vendors joined with `v_vendor_reliability` metrics.
- `POST /api/v1/vendors` (`ROLE_SHOP_OWNER`, `ROLE_PROCUREMENT_CLERK`) — Registers a new supplier (15-char GSTIN & 10-digit Indian phone validation).
- `GET /api/v1/purchase-orders` — Lists POs with status, `isRiskyVendorOrder`, `cancelReason`, and GRN receipt reference.
- `POST /api/v1/purchase-orders` (`ROLE_SHOP_OWNER`, `ROLE_PROCUREMENT_CLERK`, `ROLE_STOREKEEPER`) — Creates PO(s) from selected catalog items; automatically logs `approval_requests` if `PO_LIMIT_EXCEEDED`, `PRICE_SPIKE`, or `RISKY_VENDOR`.
- `POST /api/v1/purchase-orders/{poId}/cancel` — Payload: `{ "cancelReason": "..." }`.
- `POST /api/v1/purchase-orders/{poId}/receive` — Payload:

```json
{
  "receiptRefNumber": "GRN-2026-1042",
  "documentUrl": "uploads/grn/GRN-2026-1042.pdf",
  "actualReceivedDate": "2026-11-22",
  "remarks": "4 bats arrived with cracked toes",
  "items": [
    {
      "poItemId": "c2d3e4f5-0001-4000-8000-000000000011",
      "receivedQty": 40,
      "damagedQty": 4,
      "issueTag": "BROKEN_IN_TRANSIT"
    }
  ]
}
```

### Sales & Customers

- `GET /api/v1/customers` / `POST /api/v1/customers` (`ROLE_SHOP_OWNER`, `ROLE_SALES_OFFICER`) — Manages B2B accounts and Walk-In cash buyer profile.
- `GET /api/v1/sales-orders` — Lists quotations and completed sales orders.
- `POST /api/v1/sales-orders` (`ROLE_SHOP_OWNER`, `ROLE_SALES_OFFICER`) — Accepts line items, `discountPct`, `deliveryMode` (`SHOP_PICKUP` | `LOCAL_DELIVERY`), and `deliveryCharge`; validates B2B credit limit and `shop_policies.max_discount_pct`.
- `POST /api/v1/sales-orders/{orderId}/complete` — Deducts stock and marks order `COMPLETED`.

### Approvals, Staff Access & Analytics

- `GET /api/v1/approvals?status=PENDING` (`ROLE_SHOP_OWNER`, `ROLE_ACCOUNTANT`) — Feeds Approvals table and topbar badge counter.
- `POST /api/v1/approvals/{approvalId}/decision` — `{ "decision": "APPROVED" | "REJECTED", "remarks": "..." }`; returns `403 Forbidden` if `currentUser.id == requestedBy`.
- `GET /api/v1/users` / `POST /api/v1/users` / `PUT /api/v1/users/{userId}` (`ROLE_SHOP_OWNER`) — Single-shop staff onboarding and role edits.
- `GET /api/v1/analytics/summary` (`ROLE_SHOP_OWNER`, `ROLE_ACCOUNTANT`) — Returns portfolio stock valuation, gross margin %, discount leakage, SKU cross-module traces, customer credit utilization, and Vendor Reliability & Damage Loss leaderboard.
