# FinLogix — Backend Business Logic & Service-Layer Specification

> **Purpose:** Authoritative service-layer rules for the Victory Sports Emporium backend (`com.finlogix.service.impl`). All formulas use plain text inside code blocks for universal readability across IDEs and code generators.

---

## 1. Global Precision, Validation & Formatting Rules

- **Numeric Precision:**
  - All currency amounts, unit prices, discounts, delivery charges, and percentages use `java.math.BigDecimal`.
  - Final stored/returned scale: `2` decimal places with `RoundingMode.HALF_UP`.
  - Intermediate division scale: `6` decimal places with `RoundingMode.HALF_UP`, then rounded to scale `2`.
  - Zero-value thresholds (e.g., `max_discount_pct = 0.00`, `po_approval_limit = 0.00`) are valid and MUST NOT be replaced by defaults.
- **Format Validators:**
  - **Indian Mobile Phone:** `^[6-9]\d{9}$` (10 digits starting with 6, 7, 8, or 9).
  - **Indian GSTIN:** `^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$` (15 uppercase alphanumeric chars).
  - **Blank Checks:** Required strings (`legal_name`, `sku_code`, `cancel_reason`, `receipt_ref_number`) must be non-null and non-blank after `.trim()`.

---

## 2. Master Data & Singleton Policy Rules

### A. Shop Policy (`ShopPolicyService`)

- Reads and updates the single row in `shop_policies` (`is_singleton = TRUE`).
- Validation bounds:
  - `po_approval_limit >= 0.00`
  - `max_discount_pct` in `[0.00, 100.00]`
  - `price_spike_alert_pct >= 0.00`
  - `min_acceptable_margin_pct` in `[0.00, 100.00]`
  - `max_vendor_defect_pct` in `[0.00, 100.00]`
  - `min_vendor_ontime_pct` in `[0.00, 100.00]`
- Records `updated_by = actingUserId` and `updated_at = OffsetDateTime.now()`.

### B. Customers (`CustomerService`)

- **`B2B` Customers:** Require valid `company_name`, valid 15-char `gstin` (unique), valid `phone` (if provided), and `credit_limit >= 0.00`.
- **`WALK_IN` Customers:** Automatically normalize `gstin = null` and `credit_limit = BigDecimal.ZERO.setScale(2)`.

### C. Products (`ProductService`)

- `sku_code` must be unique; `available_qty >= 0`, `safety_buffer >= 0`, `reorder_point >= 0`, `landed_cost >= 0`, `selling_price >= 0`.
- Active shortfall definition: `is_active == true AND available_qty < reorder_point`.
- `adjustStock(productId, delta)`: Rejects any change that would result in `available_qty + delta < 0` (`InsufficientStockException`).

---

## 3. Vendor Reliability & Effective Unit Cost (`InventoryShortfallService`)

### A. Reliability Scorecard (computed by `v_vendor_reliability`)

```text
delivered_orders     = COUNT(goods_receipts for vendor)
on_time_orders       = COUNT(goods_receipts WHERE delay_days <= 0)
avg_late_days        = AVG(GREATEST(delay_days, 0)) rounded to 1 decimal

on_time_rate_pct     = 100.00                                          if delivered_orders == 0
                     = (on_time_orders / delivered_orders) * 100       otherwise

defect_rate_pct      = 0.00                                            if total_received_units == 0
                     = (total_damaged_units / total_received_units) * 100  otherwise

total_damage_loss    = SUM(damaged_qty * po_item.unit_price)
```

### B. Reliability Classification

```text
if delivered_orders == 0:
    reliability_status = NEW_VENDOR
else if defect_rate_pct > shop_policies.max_vendor_defect_pct
     OR on_time_rate_pct < shop_policies.min_vendor_ontime_pct:
    reliability_status = HIGH_RISK
else:
    reliability_status = RELIABLE
```

### C. Effective Unit Cost & Shortfall Ranking

```text
divisor = 1 - (defect_rate_pct / 100)

if divisor <= 0:
    // Guard against divide-by-zero when defect_rate_pct == 100%
    effective_unit_cost = null (or unrankable / placed last, requiresOwnerApproval = true)
else:
    effective_unit_cost = ROUND(quoted_unit_price / divisor, 2, HALF_UP)
```

- **Ranking Order:** `effective_unit_cost ASC` (nulls last), tie-break `on_time_rate_pct DESC`.
- The first valid option is flagged `isRecommended = true`.
- Any option where `reliability_status == HIGH_RISK` sets `requiresOwnerApproval = true`.

---

## 4. Procurement & Goods Receipt Rules (`ProcurementService`)

### A. Create Purchase Order (`createPurchaseOrder`) — Transactional

1. Validate vendor exists and `is_active == true`; validate `items` non-empty; for each item validate product exists, `ordered_qty > 0`, `unit_price > 0`, and `baseline_price >= 0` (default to `product.landed_cost` if omitted).
2. Compute `total_amount = SUM(ordered_qty * unit_price)` (scale 2, `HALF_UP`).
3. Evaluate guardrails against `shop_policies` and `v_vendor_reliability`:
   - `RISKY_VENDOR`: `vendorScorecard.reliabilityStatus == HIGH_RISK`
   - `PRICE_SPIKE`: Any item where `baseline_price > 0` and:
     ```text
     spike_pct = ((unit_price - baseline_price) / baseline_price) * 100
     spike_pct > shop_policies.price_spike_alert_pct
     ```
   - `PO_LIMIT_EXCEEDED`: `total_amount > shop_policies.po_approval_limit`
4. Determine PO status & `approved_by`:
   - **Zero guardrails tripped:** `status = APPROVED`, `approved_by = null` (never set `approved_by = created_by` so `chk_po_maker_checker` is always satisfied).
   - **One or more guardrails tripped:** `status = PENDING_APPROVAL`, `approved_by = null`, `is_risky_vendor_order = (vendor is HIGH_RISK)`.
5. **Single Approval Request Precedence:** Create **exactly ONE** row in `approval_requests` for the PO:
   ```text
   Precedence: RISKY_VENDOR > PRICE_SPIKE > PO_LIMIT_EXCEEDED
   ```
   Combine all tripped trigger descriptions into `threshold_text` joined by `" & "` (e.g., `"HIGH_RISK Vendor (14.0% Defect, 60.0% On-Time) & > ₹50,000 Limit"`).
6. **Price Spike Alert Side Effect:** For each line item breaching `price_spike_alert_pct`, insert an `OPEN` `PRICE_SPIKE_ALERT` into `financial_alerts` (`old_value = baseline_price`, `new_value = unit_price`, `reference_id = po_id`).

### B. Cancel Purchase Order (`cancelPurchaseOrder`) — Transactional

- `cancelReason` must be non-null and non-blank (`ValidationException`).
- Allowed source states ONLY: `PENDING_APPROVAL` or `APPROVED`. Cancelling `RECEIVED`, `CANCELLED`, or `REJECTED` throws `InvalidStateTransitionException`.
- Updates `purchase_orders.status = CANCELLED` and `cancel_reason = cancelReason`.
- Cascades any linked `PENDING` rows in `approval_requests` to `REJECTED` with `"PO Cancelled: " + cancelReason`.

### C. Receive Purchase Order / GRN (`receivePurchaseOrder`) — Transactional

- Allowed source state ONLY: `APPROVED` (`InvalidStateTransitionException` otherwise).
- Validate `receiptRefNumber` non-blank, `actualReceivedDate` non-null, and every receipt line references a valid `po_item_id` belonging to this PO.
- Validate quantities per line:
  - `received_qty >= 0`
  - `damaged_qty >= 0`
  - `damaged_qty <= received_qty` (if `damaged_qty > received_qty`, throw `ValidationException`).
- Calculate:
  ```text
  delay_days = MAX(0, DAYS_BETWEEN(po.expected_delivery_date, actual_received_date))
  usable_qty = received_qty - damaged_qty
  ```
- Insert `goods_receipts` and `goods_receipt_items` (omitting generated `usable_qty`).
- Lock and increment `products.available_qty += usable_qty` (never add `damaged_qty`), bump `products.version += 1`.
- Update `purchase_orders.status = RECEIVED`.
- Re-query `v_vendor_reliability` for `po.vendor_id`. Insert a `VENDOR_QUALITY_ALERT` ONLY when:
  ```text
  total_damaged_in_receipt > 0
  OR (delay_days > 0 AND updated_scorecard.reliability_status == HIGH_RISK)
  ```
  _(Prevents false "delayed by 0 day(s)" alerts on on-time, undamaged deliveries from an already flagged vendor.)_

---

## 5. Sales Billing & Stock Deduction Rules (`SalesService`)

### A. Create Sales Order (`createSalesOrder`) — Transactional

1. Validate customer exists and `status == ACTIVE`; validate `items` non-empty; for each line validate product exists, `is_active == true`, `quantity > 0`, and `unit_selling_price > 0` (defaults to `product.selling_price`).
2. Freeze `unit_cost_snapshot = product.landed_cost` on every line item.
3. Validate `discount_pct` in `[0.00, 100.00]` and `delivery_charge >= 0.00`.
4. Normalize delivery by customer type:
   - If `customer.customer_type == WALK_IN`: force `delivery_mode = SHOP_PICKUP` and `delivery_charge = 0.00`.
   - If `delivery_mode == SHOP_PICKUP`: force `delivery_charge = 0.00`.
5. Calculate totals (scale 2, `HALF_UP`):
   ```text
   material_subtotal = SUM(quantity * unit_selling_price)
   discount_amount   = ROUND(material_subtotal * discount_pct / 100, 2, HALF_UP)
   net_payable       = material_subtotal - discount_amount + delivery_charge
   ```
6. **B2B Credit Protection:**
   - Skip for `WALK_IN` customers.
   - For `B2B` customers, compute `open_exposure = SUM(net_payable)` of existing sales orders for that customer where `status NOT IN ('COMPLETED', 'CANCELLED', 'REJECTED')`.
   - If `open_exposure + net_payable > customer.credit_limit` -> throw `CreditLimitExceededException`.
   - Exact boundary (`open_exposure + net_payable == customer.credit_limit`) is **allowed**.
7. **Discount Policy Gate:**
   - Read `shop_policies.max_discount_pct`.
   - If `discount_pct > max_discount_pct`: set `status = PENDING_APPROVAL` and insert ONE `approval_requests` row (`entity_type = SALES_ORDER`, `trigger_reason = DISCOUNT_CAP_EXCEEDED`).
   - If `discount_pct <= max_discount_pct`: set `status = AUTO_APPROVED` (exact boundary `==` is auto-approved).

### B. Complete Sales Order (`completeSalesOrder`) — Transactional

- Allowed source states ONLY: `AUTO_APPROVED` or `APPROVED` (`InvalidStateTransitionException` otherwise).
- **Deadlock-Free Pessimistic Locking:** Sort distinct `product_id`s from order items in ascending UUID order and lock each row via `SELECT ... FROM products WHERE product_id = ? FOR UPDATE`.
- Verify `available_qty >= quantity` for every item (`InsufficientStockException` if insufficient — rolls back entire transaction).
- Deduct `available_qty -= quantity` and bump `version += 1`.
- Update `sales_orders.status = COMPLETED`.
- **Low Stock Alert Side Effect:** For each affected product where `available_qty < reorder_point`, if no `OPEN` `LOW_STOCK_ALERT` already exists for that `product_id`, insert one into `financial_alerts`.

---

## 6. Approvals & Maker-Checker Governance (`ApprovalService`)

- `processDecision(approvalId, decision, remarks, reviewerUserId)` runs in ONE transaction.
- Only `PENDING` approval requests can be decided (`InvalidStateTransitionException` otherwise).
- `decision` must be `APPROVED` or `REJECTED` (`ValidationException` otherwise).
- **Strict Maker != Checker:** If `approval.requested_by.equals(reviewerUserId)` -> throw `SelfApprovalForbiddenException` on **BOTH** `APPROVED` and `REJECTED` attempts.
- Update `approval_requests` (`status`, `reviewed_by = reviewerUserId`, `reviewed_at = now`, `remarks`).
- Cascade to linked entity:
  - `PURCHASE_ORDER`: set `purchase_orders.status = APPROVED` (or `REJECTED`); if `APPROVED`, set `approved_by = reviewerUserId`.
  - `SALES_ORDER`: set `sales_orders.status = APPROVED` (or `REJECTED`); if `APPROVED`, set `approved_by = reviewerUserId`.

---

## 7. Financial Alerts & Supply Chain Shock Simulator (`FinancialAlertService`)

- `resolveAlert(alertId, actingUserId)`: Marks alert `RESOLVED` and records `resolved_by = actingUserId`.
- `resolvePriceSpikeAndReprice(productId, newSellingPrice, actingUserId)`: Transactional; validates `newSellingPrice > 0`, updates `products.selling_price`, and marks all `OPEN` `PRICE_SPIKE_ALERT` rows for `productId` as `RESOLVED`.
- **Recommended Margin-Preserving Reprice Formula:**
  ```text
  base_margin_ratio = (current_selling_price - base_cost) / current_selling_price   (fallback 0.25 if <= 0)
  target_price      = MAX(current_selling_price, ROUND(spike_cost / (1 - base_margin_ratio), 2, HALF_UP))
  ```
- **Supply Chain Shock Simulator (`simulateSupplyChainShock`):**
  ```text
  inflated_cost       = landed_cost * (1 + supplier_inflation_pct / 100)
  effective_unit_cost = inflated_cost / (1 - vendor_defect_pct / 100)     (requires vendor_defect_pct < 100)
  eroded_margin_pct   = ((selling_price - effective_unit_cost) / selling_price) * 100
  recommended_price   = effective_unit_cost / (1 - base_margin_ratio)
  ```

---

## 8. Analytics & CSV Export (`AnalyticsService`)

- **Portfolio Stock Valuation:**
  ```text
  total_landed_value   = SUM(available_qty * landed_cost)
  total_catalog_value  = SUM(available_qty * selling_price)
  embedded_profit      = MAX(0, total_catalog_value - total_landed_value)
  portfolio_margin_pct = 0.00 if total_catalog_value == 0
                       = ((total_catalog_value - total_landed_value) / total_catalog_value) * 100
  ```
- **Discount Leakage:** `SUM(discount_amount)` across `sales_orders` where `status NOT IN ('CANCELLED', 'REJECTED')`.
- **Vendor Spend:** Grouped by vendor across `purchase_orders` where `status NOT IN ('CANCELLED', 'REJECTED')`.
- **CSV Export Columns (RFC-4180):** `SKU,Product Description,Sport Category,Available Units,Landed Cost (INR),Catalog Price (INR),Unit Margin (%),Locked Capital (INR)`.

---

## 9. Custom Exception Hierarchy & Future HTTP Status Mapping

| Exception Class (`com.finlogix.exceptions`) | Trigger Condition                                                                                                           |    Future REST HTTP Code    |
| :------------------------------------------ | :-------------------------------------------------------------------------------------------------------------------------- | :-------------------------: |
| `FinLogixException`                         | Abstract/base unchecked runtime exception                                                                                   |            `500`            |
| `ValidationException`                       | Blank required input, invalid GSTIN/phone, negative qty, `damagedQty > receivedQty`, blank cancel reason                    |      `400 Bad Request`      |
| `SelfApprovalForbiddenException`            | Maker attempts to approve or reject their own request (`requestedBy == reviewerUserId`)                                     |       `403 Forbidden`       |
| `ResourceNotFoundException`                 | Missing UUID for product, vendor, customer, PO, SO, approval, alert, or user                                                |       `404 Not Found`       |
| `DuplicateResourceException`                | Unique constraint violation (SQLState `23505`: duplicate SKU, email, GSTIN, display code)                                   |       `409 Conflict`        |
| `InsufficientStockException`                | Sale completion or stock adjustment would cause `available_qty < 0`                                                         |       `409 Conflict`        |
| `InvalidStateTransitionException`           | Receiving non-`APPROVED` PO, cancelling `RECEIVED` PO, completing `PENDING_APPROVAL` SO, re-deciding non-`PENDING` approval |       `409 Conflict`        |
| `CreditLimitExceededException`              | B2B `openExposure + netPayable > customer.creditLimit`                                                                      | `422 Unprocessable Entity`  |
| `BusinessRuleException`                     | PostgreSQL `CHECK` violation (SQLState `23514`) or other domain invariant breach                                            | `422 Unprocessable Entity`  |
| `DataAccessException`                       | Unmapped JDBC / PostgreSQL connectivity or SQL failure                                                                      | `500 Internal Server Error` |
