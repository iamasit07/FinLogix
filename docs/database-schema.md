# FinLogix — Single-Warehouse PostgreSQL Database Schema (UUID Edition)

## 1. Design Principles

- **Native UUID Primary & Foreign Keys:** Every table uses `UUID PRIMARY KEY DEFAULT gen_random_uuid()` (PostgreSQL 13+ built-in `pgcrypto` not required; maps cleanly to `java.util.UUID` in Spring Boot 3). Human-readable codes (`sku_code`, `po_number`, `order_number`) remain separate `UNIQUE VARCHAR` columns for UI and invoices.
- **Single-Shop Architecture:** Zero `business_id`, `tenant_id`, or `warehouse_id` columns. Store-wide limits live in a singleton `shop_policies` table enforced by `is_singleton BOOLEAN NOT NULL DEFAULT TRUE UNIQUE CHECK (is_singleton = TRUE)`.
- **Domain Tailored to Victory Sports Emporium:** `products` includes `brand`, `sport_category`, `size_spec`, and `unit_of_measure`.
- **Tamper-Proof Financial & Stock Integrity:**
  - `goods_receipt_items.usable_qty` is a stored generated column (`received_qty - damaged_qty`) so broken items never inflate sellable inventory.
  - `sales_order_items.unit_cost_snapshot` freezes unit landed cost at sale time for accurate historical profit analytics.
  - Maker ≠ Checker is enforced directly via SQL `CHECK` constraints.

---

## 2. Role Reference Values (`roles.role_code`)

- **Level 1 (Owner):** `ROLE_SHOP_OWNER`
- **Level 2 (Finance / Managerial):** `ROLE_ACCOUNTANT`
- **Level 3 (Operations):** `ROLE_STOREKEEPER`, `ROLE_PROCUREMENT_CLERK`, `ROLE_SALES_OFFICER`

---

## 3. Complete PostgreSQL DDL

```sql
-- ============================================================================
-- 1. ACCESS & STAFF MANAGEMENT (Single Shop, No Multi-Tenant / No Branches)
-- ============================================================================

CREATE TABLE roles (
    role_id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    role_code       VARCHAR(50) NOT NULL UNIQUE, -- 'ROLE_SHOP_OWNER', 'ROLE_ACCOUNTANT', 'ROLE_STOREKEEPER', 'ROLE_PROCUREMENT_CLERK', 'ROLE_SALES_OFFICER'
    display_name    VARCHAR(80) NOT NULL,
    authority_level SMALLINT NOT NULL CHECK (authority_level BETWEEN 1 AND 3)
);

CREATE TABLE users (
    user_id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name       VARCHAR(120) NOT NULL,
    email           VARCHAR(150) NOT NULL UNIQUE,
    phone           VARCHAR(15) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                    CHECK (status IN ('ACTIVE', 'SUSPENDED', 'REVOKED')),
    created_by      UUID REFERENCES users(user_id),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE user_roles (
    user_id         UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    role_id         UUID NOT NULL REFERENCES roles(role_id) ON DELETE RESTRICT,
    PRIMARY KEY (user_id, role_id)
);

-- ============================================================================
-- 2. SINGLE-SHOP FINANCE & GUARDRAIL POLICIES (Singleton UUID Table)
-- ============================================================================

CREATE TABLE shop_policies (
    policy_id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    is_singleton                BOOLEAN NOT NULL DEFAULT TRUE UNIQUE CHECK (is_singleton = TRUE),
    shop_name                   VARCHAR(150) NOT NULL DEFAULT 'Victory Sports Emporium',
    shop_gstin                  VARCHAR(15) NOT NULL,
    shop_address                TEXT,
    po_approval_limit           NUMERIC(12, 2) NOT NULL DEFAULT 50000.00 CHECK (po_approval_limit >= 0),
    max_discount_pct            NUMERIC(5, 2) NOT NULL DEFAULT 5.00 CHECK (max_discount_pct BETWEEN 0 AND 100),
    price_spike_alert_pct       NUMERIC(5, 2) NOT NULL DEFAULT 10.00 CHECK (price_spike_alert_pct >= 0),
    min_acceptable_margin_pct   NUMERIC(5, 2) NOT NULL DEFAULT 15.00 CHECK (min_acceptable_margin_pct BETWEEN 0 AND 100),
    max_vendor_defect_pct       NUMERIC(5, 2) NOT NULL DEFAULT 5.00 CHECK (max_vendor_defect_pct BETWEEN 0 AND 100),
    min_vendor_ontime_pct       NUMERIC(5, 2) NOT NULL DEFAULT 80.00 CHECK (min_vendor_ontime_pct BETWEEN 0 AND 100),
    updated_by                  UUID REFERENCES users(user_id),
    updated_at                  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================================
-- 3. SPORTS PRODUCTS & SINGLE-WAREHOUSE STOCK LEDGER
-- ============================================================================

CREATE TABLE products (
    product_id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sku_code        VARCHAR(40) NOT NULL UNIQUE,        -- e.g. 'SPT-BAT-KW01'
    product_name    VARCHAR(150) NOT NULL,              -- e.g. 'Grade-A Kashmir Willow Cricket Bat'
    brand           VARCHAR(60) NOT NULL,               -- e.g. 'SG', 'Yonex', 'Nivia', 'Cosco'
    sport_category  VARCHAR(50) NOT NULL,               -- 'Cricket', 'Football', 'Badminton', 'Fitness'
    size_spec       VARCHAR(40),                        -- 'Short Handle', 'Size 5', '4U-G4', '10kg Pair'
    unit_of_measure VARCHAR(20) NOT NULL DEFAULT 'PCS', -- 'PCS', 'TUBE', 'PAIR', 'SET', 'BOX'
    available_qty   INTEGER NOT NULL DEFAULT 0 CHECK (available_qty >= 0),
    safety_buffer   INTEGER NOT NULL DEFAULT 15 CHECK (safety_buffer >= 0),
    reorder_point   INTEGER NOT NULL DEFAULT 30 CHECK (reorder_point >= 0),
    landed_cost     NUMERIC(12, 2) NOT NULL CHECK (landed_cost >= 0),
    selling_price   NUMERIC(12, 2) NOT NULL CHECK (selling_price >= 0),
    version         BIGINT NOT NULL DEFAULT 0,          -- Optimistic locking for JPA
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================================
-- 4. VENDORS & PER-PRODUCT QUOTATIONS (Powers Shortfall Vendor Comparison)
-- ============================================================================

CREATE TABLE vendors (
    vendor_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    legal_name      VARCHAR(150) NOT NULL,
    gstin           VARCHAR(15) NOT NULL UNIQUE,
    contact_person  VARCHAR(100),
    phone           VARCHAR(15) NOT NULL,
    email           VARCHAR(120),
    payment_terms   VARCHAR(40) NOT NULL DEFAULT 'Net 15 Days',
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Composite UNIQUE(vendor_id, product_id):
-- Allows one vendor to quote many products AND one product to be quoted by many vendors,
-- while preventing duplicate conflicting active price rows for the exact same (vendor, product) pair.
CREATE TABLE vendor_product_quotes (
    quote_id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vendor_id           UUID NOT NULL REFERENCES vendors(vendor_id) ON DELETE CASCADE,
    product_id          UUID NOT NULL REFERENCES products(product_id) ON DELETE CASCADE,
    quoted_unit_price   NUMERIC(12, 2) NOT NULL CHECK (quoted_unit_price > 0),
    lead_time_days      INTEGER NOT NULL DEFAULT 3 CHECK (lead_time_days >= 0),
    updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (vendor_id, product_id)
);

-- ============================================================================
-- 5. PURCHASE ORDERS & GOODS RECEIPTS (Late Delivery & Breakage Tracking)
-- ============================================================================

CREATE TABLE purchase_orders (
    po_id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    po_number               VARCHAR(30) NOT NULL UNIQUE, -- e.g. 'PO-2026-001'
    vendor_id               UUID NOT NULL REFERENCES vendors(vendor_id),
    created_by              UUID NOT NULL REFERENCES users(user_id),
    approved_by             UUID REFERENCES users(user_id),
    status                  VARCHAR(30) NOT NULL DEFAULT 'PENDING_APPROVAL'
                            CHECK (status IN (
                                'PENDING_APPROVAL', 'APPROVED', 'RECEIVED', 'CANCELLED', 'REJECTED'
                            )),
    total_amount            NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (total_amount >= 0),
    expected_delivery_date  DATE NOT NULL,
    is_risky_vendor_order   BOOLEAN NOT NULL DEFAULT FALSE,
    cancel_reason           TEXT,
    created_at              TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_po_maker_checker CHECK (approved_by IS NULL OR created_by <> approved_by)
);

-- po_item_id is a unique row identifier for each line on a PO.
-- product_id is NOT unique here: the same sports item can be purchased across many different POs.
CREATE TABLE purchase_order_items (
    po_item_id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    po_id           UUID NOT NULL REFERENCES purchase_orders(po_id) ON DELETE CASCADE,
    product_id      UUID NOT NULL REFERENCES products(product_id),
    ordered_qty     INTEGER NOT NULL CHECK (ordered_qty > 0),
    unit_price      NUMERIC(12, 2) NOT NULL CHECK (unit_price > 0),
    baseline_price  NUMERIC(12, 2) NOT NULL CHECK (baseline_price >= 0),
    line_total      NUMERIC(14, 2) GENERATED ALWAYS AS (ordered_qty * unit_price) STORED
);

-- Logged when Storekeeper/Staff clicks "Receive Goods" and uploads the GRN / Challan
CREATE TABLE goods_receipts (
    receipt_id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    po_id                   UUID NOT NULL UNIQUE REFERENCES purchase_orders(po_id),
    received_by             UUID NOT NULL REFERENCES users(user_id),
    receipt_ref_number      VARCHAR(60) NOT NULL,
    document_url            VARCHAR(255) NOT NULL,
    actual_received_date    DATE NOT NULL,
    delay_days              INTEGER NOT NULL DEFAULT 0, -- > 0 indicates late delivery
    remarks                 TEXT,
    created_at              TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Separates usable stock from broken/defective units per PO line
CREATE TABLE goods_receipt_items (
    receipt_item_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    receipt_id      UUID NOT NULL REFERENCES goods_receipts(receipt_id) ON DELETE CASCADE,
    po_item_id      UUID NOT NULL REFERENCES purchase_order_items(po_item_id),
    received_qty    INTEGER NOT NULL CHECK (received_qty >= 0),
    damaged_qty     INTEGER NOT NULL DEFAULT 0 CHECK (damaged_qty >= 0 AND damaged_qty <= received_qty),
    usable_qty      INTEGER GENERATED ALWAYS AS (received_qty - damaged_qty) STORED,
    issue_tag       VARCHAR(30) NOT NULL DEFAULT 'NONE'
                    CHECK (issue_tag IN (
                        'NONE', 'BROKEN_IN_TRANSIT', 'DEFECTIVE', 'SHORT_SUPPLY', 'WRONG_SPEC'
                    ))
);

-- ============================================================================
-- 6. CUSTOMERS & SALES ORDERS (B2B + Walk-In, Sales-Entered Delivery Charge)
-- ============================================================================

CREATE TABLE customers (
    customer_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_type   VARCHAR(20) NOT NULL DEFAULT 'B2B'
                    CHECK (customer_type IN ('B2B', 'WALK_IN')),
    company_name    VARCHAR(150) NOT NULL, -- Or 'Walk-In Cash Customer'
    contact_person  VARCHAR(100),
    phone           VARCHAR(15),
    city            VARCHAR(80) NOT NULL DEFAULT 'Local',
    gstin           VARCHAR(15) UNIQUE,    -- NULL allowed for WALK_IN cash customers
    credit_limit    NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (credit_limit >= 0),
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                    CHECK (status IN ('ACTIVE', 'HOLD', 'INACTIVE')),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE sales_orders (
    order_id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_number        VARCHAR(30) NOT NULL UNIQUE, -- e.g. 'SO-2026-101'
    customer_id         UUID NOT NULL REFERENCES customers(customer_id),
    created_by          UUID NOT NULL REFERENCES users(user_id),
    approved_by         UUID REFERENCES users(user_id),
    material_subtotal   NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (material_subtotal >= 0),
    discount_pct        NUMERIC(5, 2) NOT NULL DEFAULT 0.00 CHECK (discount_pct BETWEEN 0 AND 100),
    discount_amount     NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (discount_amount >= 0),
    delivery_mode       VARCHAR(25) NOT NULL DEFAULT 'SHOP_PICKUP'
                        CHECK (delivery_mode IN ('SHOP_PICKUP', 'LOCAL_DELIVERY')),
    delivery_charge     NUMERIC(10, 2) NOT NULL DEFAULT 0.00 CHECK (delivery_charge >= 0),
    net_payable         NUMERIC(14, 2) GENERATED ALWAYS AS (
                            material_subtotal - discount_amount + delivery_charge
                        ) STORED,
    status              VARCHAR(30) NOT NULL DEFAULT 'PENDING_APPROVAL'
                        CHECK (status IN (
                            'PENDING_APPROVAL', 'AUTO_APPROVED', 'APPROVED', 'COMPLETED', 'REJECTED', 'CANCELLED'
                        )),
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sales_maker_checker CHECK (approved_by IS NULL OR created_by <> approved_by)
);

CREATE TABLE sales_order_items (
    order_item_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id            UUID NOT NULL REFERENCES sales_orders(order_id) ON DELETE CASCADE,
    product_id          UUID NOT NULL REFERENCES products(product_id),
    quantity            INTEGER NOT NULL CHECK (quantity > 0),
    unit_selling_price  NUMERIC(12, 2) NOT NULL CHECK (unit_selling_price > 0),
    unit_cost_snapshot  NUMERIC(12, 2) NOT NULL CHECK (unit_cost_snapshot >= 0),
    line_total          NUMERIC(14, 2) GENERATED ALWAYS AS (quantity * unit_selling_price) STORED
);

-- ============================================================================
-- 7. GOVERNANCE: APPROVAL QUEUE & FINANCIAL ALERTS
-- ============================================================================

CREATE TABLE approval_requests (
    approval_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_type     VARCHAR(20) NOT NULL CHECK (entity_type IN ('PURCHASE_ORDER', 'SALES_ORDER')),
    entity_id       UUID NOT NULL, -- References po_id or order_id based on entity_type
    trigger_reason  VARCHAR(40) NOT NULL
                    CHECK (trigger_reason IN (
                        'PO_LIMIT_EXCEEDED', 'PRICE_SPIKE', 'RISKY_VENDOR', 'DISCOUNT_CAP_EXCEEDED'
                    )),
    requested_by    UUID NOT NULL REFERENCES users(user_id),
    reviewed_by     UUID REFERENCES users(user_id),
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    remarks         TEXT,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at     TIMESTAMP,
    CONSTRAINT chk_approval_maker_checker CHECK (reviewed_by IS NULL OR requested_by <> reviewed_by)
);

CREATE TABLE financial_alerts (
    alert_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    alert_type      VARCHAR(40) NOT NULL
                    CHECK (alert_type IN (
                        'PRICE_SPIKE_ALERT', 'LOW_STOCK_ALERT', 'VENDOR_QUALITY_ALERT', 'MARGIN_EROSION_ALERT'
                    )),
    product_id      UUID REFERENCES products(product_id),
    vendor_id       UUID REFERENCES vendors(vendor_id),
    reference_id    UUID,
    message         TEXT NOT NULL,
    old_value       NUMERIC(12, 2),
    new_value       NUMERIC(12, 2),
    status          VARCHAR(25) NOT NULL DEFAULT 'OPEN'
                    CHECK (status IN ('OPEN', 'RESOLVED', 'ACKNOWLEDGED')),
    resolved_by     UUID REFERENCES users(user_id),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================================
-- 8. LIVE ANALYTICS VIEW: VENDOR RELIABILITY SCORECARD
-- ============================================================================

CREATE OR REPLACE VIEW v_vendor_reliability AS
WITH delivery_stats AS (
    SELECT
        po.vendor_id,
        COUNT(gr.receipt_id) AS delivered_orders,
        COUNT(gr.receipt_id) FILTER (WHERE gr.delay_days <= 0) AS on_time_orders,
        COALESCE(ROUND(AVG(GREATEST(gr.delay_days, 0)), 1), 0) AS avg_late_days
    FROM purchase_orders po
    JOIN goods_receipts gr ON gr.po_id = po.po_id
    GROUP BY po.vendor_id
),
quality_stats AS (
    SELECT
        po.vendor_id,
        COALESCE(SUM(gri.received_qty), 0) AS total_received_units,
        COALESCE(SUM(gri.damaged_qty), 0) AS total_damaged_units,
        COALESCE(SUM(gri.damaged_qty * poi.unit_price), 0) AS total_damage_loss_inr
    FROM purchase_orders po
    JOIN goods_receipts gr ON gr.po_id = po.po_id
    JOIN goods_receipt_items gri ON gri.receipt_id = gr.receipt_id
    JOIN purchase_order_items poi ON poi.po_item_id = gri.po_item_id
    GROUP BY po.vendor_id
)
SELECT
    v.vendor_id,
    v.legal_name,
    COALESCE(ds.delivered_orders, 0) AS delivered_orders,
    COALESCE(ds.avg_late_days, 0) AS avg_late_days,
    CASE
        WHEN COALESCE(ds.delivered_orders, 0) = 0 THEN 100.00
        ELSE ROUND((ds.on_time_orders::NUMERIC / ds.delivered_orders) * 100, 2)
    END AS on_time_rate_pct,
    CASE
        WHEN COALESCE(qs.total_received_units, 0) = 0 THEN 0.00
        ELSE ROUND((qs.total_damaged_units::NUMERIC / qs.total_received_units) * 100, 2)
    END AS defect_rate_pct,
    COALESCE(qs.total_damage_loss_inr, 0.00) AS total_damage_loss_inr,
    CASE
        WHEN COALESCE(ds.delivered_orders, 0) = 0 THEN 'NEW_VENDOR'
        WHEN (qs.total_damaged_units::NUMERIC / NULLIF(qs.total_received_units, 0)) * 100 > sp.max_vendor_defect_pct
             OR (ds.on_time_orders::NUMERIC / NULLIF(ds.delivered_orders, 0)) * 100 < sp.min_vendor_ontime_pct
        THEN 'HIGH_RISK'
        ELSE 'RELIABLE'
    END AS reliability_status
FROM vendors v
CROSS JOIN shop_policies sp
LEFT JOIN delivery_stats ds ON ds.vendor_id = v.vendor_id
LEFT JOIN quality_stats qs ON qs.vendor_id = v.vendor_id;
```

---

## 4. Stock Shortfall Vendor Comparison Query (Effective Unit Cost)

Powers the clickable shortfall drill-down to expose when a cheaper, high-damage vendor actually costs more per sellable unit:

```sql
SELECT
    p.product_id,
    p.sku_code,
    p.product_name,
    v.vendor_id,
    v.legal_name,
    vpq.quoted_unit_price,
    vpq.lead_time_days,
    vr.on_time_rate_pct,
    vr.defect_rate_pct,
    vr.avg_late_days,
    vr.reliability_status,
    ROUND(
        vpq.quoted_unit_price / NULLIF(1 - (vr.defect_rate_pct / 100.0), 0),
        2
    ) AS effective_unit_cost
FROM vendor_product_quotes vpq
JOIN products p ON p.product_id = vpq.product_id
JOIN vendors v ON v.vendor_id = vpq.vendor_id
JOIN v_vendor_reliability vr ON vr.vendor_id = v.vendor_id
WHERE vpq.product_id = :productId
  AND v.is_active = TRUE
ORDER BY effective_unit_cost ASC, vr.on_time_rate_pct DESC;
```
