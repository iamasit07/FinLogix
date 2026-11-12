# PostgreSQL Database Schema Specification

## 1. Enums & Reference Values
- **Role Names (`role_code`):**
  - `ROLE_SOFTWARE_ADMIN` (Level 0)
  - `ROLE_BUSINESS_OWNER` (Level 1)
  - `ROLE_SENIOR_MANAGER`, `ROLE_ACCOUNTANT` (Level 2)
  - `ROLE_PROCUREMENT_OFFICER`, `ROLE_INVENTORY_MANAGER`, `ROLE_LOGISTICS_MANAGER`, `ROLE_SALES_OFFICER` (Level 3)

## 2. Core Multi-Tenant & RBAC Tables
```sql
CREATE TABLE businesses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(150) NOT NULL,
    tenant_status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, SUSPENDED, REVOKED
    allocated_budget NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE business_settings (
    business_id UUID PRIMARY KEY REFERENCES businesses(id) ON DELETE CASCADE,
    po_approval_threshold NUMERIC(12,2) NOT NULL DEFAULT 50000.00,
    raw_material_spike_threshold_pct NUMERIC(5,2) NOT NULL DEFAULT 10.00,
    max_sales_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 5.00,
    min_acceptable_margin_pct NUMERIC(5,2) NOT NULL DEFAULT 15.00,
    delegate_user_creation_to_sr_mgr BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by UUID,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID REFERENCES businesses(id), -- NULL only for ROLE_SOFTWARE_ADMIN
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(150) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_code VARCHAR(50) NOT NULL,
    PRIMARY KEY (user_id, role_code)
);
```

## 3. Warehouses, Products & Inventory Tables
```sql
CREATE TABLE warehouses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id),
    name VARCHAR(100) NOT NULL,
    city VARCHAR(100) NOT NULL,
    distance_zone_km INTEGER NOT NULL DEFAULT 50,
    max_capacity_units INTEGER NOT NULL,
    manpower_count INTEGER NOT NULL DEFAULT 10,
    needs_capex_investment BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id),
    sku VARCHAR(60) NOT NULL,
    name VARCHAR(150) NOT NULL,
    product_type VARCHAR(30) NOT NULL, -- RAW_MATERIAL, FINISHED_GOOD
    baseline_unit_cost NUMERIC(12,2) NOT NULL,
    base_selling_price NUMERIC(12,2) NOT NULL,
    target_margin_pct NUMERIC(5,2) NOT NULL,
    UNIQUE (business_id, sku)
);

CREATE TABLE warehouse_inventory (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id),
    warehouse_id UUID NOT NULL REFERENCES warehouses(id),
    product_id UUID NOT NULL REFERENCES products(id),
    quantity_available INTEGER NOT NULL DEFAULT 0 CHECK (quantity_available >= 0),
    quantity_reserved INTEGER NOT NULL DEFAULT 0 CHECK (quantity_reserved >= 0),
    reorder_point INTEGER NOT NULL DEFAULT 50,
    safety_stock INTEGER NOT NULL DEFAULT 20,
    historical_avg_unit_cost NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (warehouse_id, product_id)
);
```

## 4. Procurement, Vendors & Purchase Orders
```sql
CREATE TABLE vendors (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id),
    name VARCHAR(150) NOT NULL,
    contact_email VARCHAR(150),
    avg_lead_time_days INTEGER NOT NULL DEFAULT 5
);

CREATE TABLE vendor_quotations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id),
    vendor_id UUID NOT NULL REFERENCES vendors(id),
    product_id UUID NOT NULL REFERENCES products(id),
    quoted_unit_price NUMERIC(12,2) NOT NULL,
    estimated_inbound_freight NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    lead_time_days INTEGER NOT NULL,
    triggered_spike_alert BOOLEAN NOT NULL DEFAULT FALSE,
    logged_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE purchase_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id),
    target_warehouse_id UUID NOT NULL REFERENCES warehouses(id),
    vendor_id UUID REFERENCES vendors(id),
    product_id UUID NOT NULL REFERENCES products(id),
    quantity_ordered INTEGER NOT NULL CHECK (quantity_ordered > 0),
    unit_price NUMERIC(12,2) NOT NULL,
    total_amount NUMERIC(12,2) NOT NULL,
    status VARCHAR(40) NOT NULL, -- DRAFT_AUTO, PENDING_APPROVAL, ESCALATED_TO_OWNER, ISSUED_TO_PROCUREMENT, ORDERED_FROM_VENDOR, IN_TRANSIT_3PL, RECEIVED, REJECTED
    vendor_invoice_number VARCHAR(100),
    third_party_tracking_ref VARCHAR(120),
    created_by UUID REFERENCES users(id), -- NULL if system auto-generated DRAFT_AUTO
    issued_by UUID REFERENCES users(id),
    approved_by UUID REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_po_maker_checker CHECK (issued_by IS NULL OR approved_by IS NULL OR issued_by <> approved_by)
);
```

## 5. Sales Quotes, Shortfall Fulfillment & Logistics Orders
```sql
CREATE TABLE sales_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id),
    primary_warehouse_id UUID NOT NULL REFERENCES warehouses(id),
    customer_name VARCHAR(150) NOT NULL,
    customer_city VARCHAR(100) NOT NULL,
    distance_km INTEGER NOT NULL,
    product_id UUID NOT NULL REFERENCES products(id),
    quantity_requested INTEGER NOT NULL CHECK (quantity_requested > 0),
    unit_selling_price NUMERIC(12,2) NOT NULL,
    discount_pct NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    final_bill_amount NUMERIC(12,2) NOT NULL,
    required_delivery_date DATE NOT NULL,
    status VARCHAR(40) NOT NULL, -- QUOTE_CREATED, PENDING_DISCOUNT_APPROVAL, CONFIRMED, AWAITING_SHORTFALL_DECISION, PENDING_MARGIN_APPROVAL, READY_FOR_DISPATCH, DISPATCHED, DELIVERED
    created_by UUID NOT NULL REFERENCES users(id),
    discount_approved_by UUID REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sales_maker_checker CHECK (discount_approved_by IS NULL OR created_by <> discount_approved_by)
);

CREATE TABLE transportation_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id),
    order_type VARCHAR(30) NOT NULL, -- INTER_WAREHOUSE_TRANSFER, CUSTOMER_SHIPPING, DIRECT_SPLIT_SHIPPING
    source_warehouse_id UUID NOT NULL REFERENCES warehouses(id), -- Rule 3: Mandatory non-null source warehouse
    destination_warehouse_id UUID REFERENCES warehouses(id),
    linked_sales_order_id UUID REFERENCES sales_orders(id),
    product_id UUID NOT NULL REFERENCES products(id),
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    distance_km INTEGER NOT NULL,
    quoted_freight_charge NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(30) NOT NULL, -- REQUESTED, FREIGHT_QUOTED, IN_TRANSIT, DELIVERED
    created_by UUID NOT NULL REFERENCES users(id),
    logistics_handled_by UUID REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE financial_alerts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id),
    alert_type VARCHAR(40) NOT NULL, -- PRICE_SPIKE_ALERT, MARGIN_EROSION_ALERT
    product_id UUID NOT NULL REFERENCES products(id),
    reference_id UUID NOT NULL, -- vendor_quotation_id or sales_order_id
    old_value NUMERIC(12,2) NOT NULL,
    new_value NUMERIC(12,2) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN', -- OPEN, PRICE_REVISED, ACKNOWLEDGED
    resolved_by UUID REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

