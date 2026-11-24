# FinLogix — Business Logic & Backend Service Specification

This document defines the core business logic, validation rules, financial precision standards, transaction boundaries, and exception mappings for the single-warehouse **Victory Sports Emporium** backend application.

---

## 1. Global Standards & Precision Rules

### 1.1 Financial & Quantitative Precision

- **Currency:** Indian Rupee (INR / $\text{₹}$).
- **Monetary Values (`BigDecimal`):** Scaled to 2 decimal places using `RoundingMode.HALF_UP`.
- **Percentages (`BigDecimal`):** Scaled to 2 decimal places. $0.00\%$ to $100.00\%$.
- **Quantities (`Integer`):** Non-negative strictly integral units (e.g., bats, balls, rackets).
- **Safe Division Rule:** Any division operation with a potential zero denominator must explicitly evaluate to a safe default before executing.

---

## 2. Procurement & Vendor Reliability Engine (`ProcurementService`, `VendorService`)

### 2.1 Effective Unit Cost Formula

When evaluating vendor quotes for low-stock inventory shortfalls, the effective cost per usable unit factors in expected vendor defect rates.

For a quoted unit price $P_{\text{quoted}}$ and historical vendor defect rate percentage $D$:

$$ \text{Effective Unit Cost} = \frac{P\_{\text{quoted}}}{1 - \frac{D}{100}} $$

#### Boundary Conditions & Java Guard:

If $D \ge 100\%$, set $D = 99.99\%$ to prevent division by zero (`ArithmeticException`).

```java
public BigDecimal calculateEffectiveUnitCost(BigDecimal quotedPrice, BigDecimal defectRatePct) {
    if (defectRatePct == null || defectRatePct.compareTo(BigDecimal.ZERO) <= 0) {
        return quotedPrice.setScale(2, RoundingMode.HALF_UP);
    }
    BigDecimal safeDefectRate = defectRatePct.min(new BigDecimal("99.99"));
    BigDecimal yieldFactor = BigDecimal.ONE.subtract(safeDefectRate.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP));
    return quotedPrice.divide(yieldFactor, 2, RoundingMode.HALF_UP);
}
```

### 2.2 Dynamic Vendor Reliability Scorecard

Vendor reliability metrics are computed live from aggregated historical Goods Receipt Notes (`goods_receipts`):

1. **Total Orders Received ($N$):** Count of completed GRNs associated with vendor $V$.
2. **On-Time Delivery Rate ($R_{\text{ontime}}$):**
   $$ R\_{\text{ontime}} = \left( \frac{\text{Count of GRNs where } \text{actual_received_date} \le \text{expected_delivery_date}}{N} \right) \times 100 $$
3. **Defect Rate ($R_{\text{defect}}$):**
   $$ R\_{\text{defect}} = \left( \frac{\sum \text{damaged_qty}}{\sum \text{received_qty}} \right) \times 100 $$
4. **Reliability Status Classifier:**
   - **`NEW_VENDOR`:** If $N < 3$.
   - **`HIGH_RISK`:** If $N \ge 3$ AND ($R_{\text{defect}} > \text{shop\_policy.max\_vendor\_defect\_pct}$ OR $R_{\text{ontime}} < \text{shop\_policy.min\_vendor\_ontime\_pct}$).
   - **`RELIABLE`:** If $N \ge 3$ AND $R_{\text{defect}} \le \text{shop\_policy.max\_vendor\_defect\_pct}$ AND $R_{\text{ontime}} \ge \text{shop\_policy.min\_vendor\_ontime\_pct}$.

---

## 3. Purchase Order (PO) & Approval Trigger Logic

### 3.1 Approval Trigger Hierarchy

When a Purchase Order is submitted via `ProcurementService.createPO()`, the backend checks for guardrail violations. A single PO can trigger multiple reasons, which are evaluated in the following priority order:

| Priority | Trigger Reason Code | Condition                                                                                                                       |
| :------- | :------------------ | :------------------------------------------------------------------------------------------------------------------------------ |
| **P1**   | `RISKY_VENDOR`      | Vendor `reliability_status == 'HIGH_RISK'`                                                                                      |
| **P2**   | `PRICE_SPIKE`       | $\frac{P_{\text{quoted}} - P_{\text{last\_po}}}{P_{\text{last\_po}}} \times 100 > \text{shop\_policy.price\_spike\_alert\_pct}$ |
| **P3**   | `PO_LIMIT_EXCEEDED` | Total PO Amount $> \text{shop\_policy.po\_approval\_limit}$                                                                     |

If any trigger condition is met:

1. `po.status` is set to `'PENDING_APPROVAL'`.
2. An `approval_requests` entry is generated containing all applicable trigger reasons.
3. No stock adjustments or financial commitments are committed until approval is granted.

If no trigger condition is met:

1. `po.status` is set to `'APPROVED'`.

---

## 4. Goods Receipt & Inventory Stock Ledger (`ReceiptService`, `InventoryService`)

### 4.1 Stock Addition & Defect Quarantine Rules

When processing a Goods Receipt (`receivePO`):

1. **Usable Quantity Calculation:**
   $$ \text{usable_qty} = \text{received_qty} - \text{damaged_qty} $$
   - Constraint: $\text{damaged\_qty} \le \text{received\_qty}$. If $\text{damaged\_qty} > \text{received\_qty}$, throw `InvalidReceiptQuantityException`.

2. **Inventory Stock Increment:**
   - Only $\text{usable\_qty}$ is credited to `products.available_qty`.
   - Damaged goods ($\text{damaged\_qty}$) are logged in `goods_receipt_items` with an `issue_tag` (`BROKEN_IN_TRANSIT`, `DEFECTIVE`, `SHORT_SUPPLY`, `WRONG_SPEC`) and flagged under vendor damage logs.

3. **Vendor Quality Alert Trigger:**
   - If $\text{damaged\_qty} > 0$, system automatically records a `VENDOR_QUALITY_ALERT` event.

4. **Pessimistic Locking Standard:**
   ```java
   @Transactional
   public void processGoodsReceipt(UUID poId, ReceiptDTO dto) {
       PurchaseOrder po = poRepository.findByIdForUpdate(poId); // Lock PO
       for (ReceiptItemDTO item : dto.getItems()) {
           Product product = productRepository.findByIdForUpdate(item.getProductId()); // Lock Product Row
           int usableQty = item.getReceivedQty() - item.getDamagedQty();
           product.setAvailableQty(product.getAvailableQty() + usableQty);
           productRepository.save(product);
       }
       po.setStatus(POStatus.RECEIVED);
   }
   ```

---

## 5. Sales Order & Billing Engine (`SalesOrderService`, `CustomerService`)

### 5.1 Pricing, Discount & Net Payable Calculation

For a Sales Order with items $i = 1 \dots k$:

1. **Gross Material Subtotal ($S_{\text{gross}}$):**
   $$ S*{\text{gross}} = \sum*{i=1}^{k} (\text{unit_price}\_i \times \text{quantity}\_i) $$

2. **Discount Amount ($D_{\text{amount}}$):**
   $$ D*{\text{amount}} = S*{\text{gross}} \times \left( \frac{\text{discount_pct}}{100} \right) $$
   - **Discount Guardrail:** If $\text{discount\_pct} > \text{shop\_policy.max\_discount\_pct}$, throw `DiscountCapExceededException` (or flag for Shop Owner approval if override allowed).

3. **Net Payable Amount ($N_{\text{payable}}$):**
   $$ N*{\text{payable}} = (S*{\text{gross}} - D\_{\text{amount}}) + \text{delivery_charge} $$

### 5.2 Customer Credit & Walk-In Buyer Logic

- **Walk-In Cash Customer (`WALK_IN`):**
  - GSTIN is optional / null.
  - Payment mode must be immediate cash/card/UPI (`payment_status = 'PAID'`).
  - Credit limit checks are bypassed.
- **B2B Account (`B2B`):**
  - GSTIN is required.
  - Credit Limit Check:
    $$ \text{current_outstanding} + N\_{\text{payable}} \le \text{customer.credit_limit} $$
  - If violated, throw `CreditLimitExceededException`.

---

## 6. Approval Governance Engine (`ApprovalService`)

### 6.1 Segregation of Duties (Maker-Checker Rule)

To prevent internal fraud, the user who created an approval-requiring entity cannot approve their own request:

$$ \text{approval.requested_by} \neq \text{current_user.id} $$

- If $\text{approval.requested\_by} == \text{current\_user.id}$, the API response returns `can_approve = false` and any approval attempt throws `SelfApprovalForbiddenException` ($403 \text{ Forbidden}$).

---

## 7. Business Exception Hierarchy & HTTP Mapping

| Exception Java Class              | Trigger Condition                                             | HTTP Status Code | HTTP Status Text     |
| :-------------------------------- | :------------------------------------------------------------ | :--------------- | :------------------- |
| `SelfApprovalForbiddenException`  | Creator attempts to approve own request                       | `403`            | Forbidden            |
| `CreditLimitExceededException`    | B2B order exceeds available customer credit line              | `422`            | Unprocessable Entity |
| `InsufficientStockException`      | Sales order qty exceeds `products.available_qty`              | `409`            | Conflict             |
| `DiscountCapExceededException`    | Discount % exceeds `shop_policy.max_discount_pct`             | `400`            | Bad Request          |
| `MandatoryReasonMissingException` | Cancellation or rejection without required text reason        | `400`            | Bad Request          |
| `InvalidReceiptQuantityException` | Damaged qty > Received qty or negative values                 | `400`            | Bad Request          |
| `VendorHighRiskBlockedException`  | Direct PO placement to HIGH_RISK vendor without approval path | `422`            | Unprocessable Entity |

---

## 8. Database Indexing & Query Optimizations

For backend Spring Data JPA repositories:

- `idx_goods_receipts_vendor_date`: Index on `(vendor_id, actual_received_date)` for fast scorecard calculation.
- `idx_approval_requests_status`: Index on `(status, requested_by)` for pending queue lookups.
- `idx_products_reorder`: Index on `(available_qty, reorder_point)` for fast stock shortfall detection.
