# Order State Machines & REST API Contracts

## 1. Core State Machines

### A. Purchase Order (PO) Lifecycle
1. `DRAFT_AUTO` (System creates when `quantity_available <= reorder_point`)
2. Inventory Manager clicks **Issue PO** (`issued_by = currentUser.id`):
   - If `total_amount <= po_approval_threshold` -> `ISSUED_TO_PROCUREMENT`
   - If `total_amount > po_approval_threshold` -> `PENDING_APPROVAL` (or `ESCALATED_TO_OWNER` if no peer Level 2 user exists)
3. Senior Manager / Owner approves (`approved_by != issued_by`) -> `ISSUED_TO_PROCUREMENT`
4. Procurement Officer selects vendor & logs vendor invoice -> `ORDERED_FROM_VENDOR`
5. Procurement Officer enters 3PL tracking details -> `IN_TRANSIT_3PL`
6. Inventory Manager confirms arrival -> `RECEIVED` (atomically increments `warehouse_inventory.quantity_available`)

### B. Sales Order & Shortfall Fulfillment Lifecycle
1. Sales Officer submits quote -> `QUOTE_CREATED`
2. Discount Check:
   - If `discount_pct > max_sales_discount_pct` -> `PENDING_DISCOUNT_APPROVAL` (requires Level 2/1 approval where `approved_by != created_by`)
   - Once approved (or if within limit) -> `CONFIRMED`
3. Stock Availability Check at `primary_warehouse_id`:
   - **Full Stock Available:** Reserves stock (`quantity_available -= Q`, `quantity_reserved += Q`), transitions to `READY_FOR_DISPATCH`, and generates a `CUSTOMER_SHIPPING` Transportation Order.
   - **Stock Shortfall (`available < Q`):** Transitions to `AWAITING_SHORTFALL_DECISION` and unlocks the **Buy vs. Direct Split Transfer Calculator** for the Inventory Manager.

---

## 2. REST API Endpoints by Role

### Level 0 & Level 1: Platform & Tenant Administration
- `POST /api/v1/admin/tenants` (`ROLE_SOFTWARE_ADMIN`) — Onboard new business tenant + Level 1 Owner.
- `PATCH /api/v1/admin/tenants/{id}/status` (`ROLE_SOFTWARE_ADMIN`) — Suspend or revoke tenant access.
- `POST /api/v1/users` (`ROLE_BUSINESS_OWNER`, `ROLE_SENIOR_MANAGER`) — Enforces Rule 7: throws `403 Forbidden` if `ROLE_SENIOR_MANAGER` attempts to assign `ROLE_SENIOR_MANAGER` or `ROLE_ACCOUNTANT`.
- `PUT /api/v1/settings/thresholds` (`ROLE_BUSINESS_OWNER`, `ROLE_ACCOUNTANT`) — Update approval thresholds, discount bands, and price spike limits.

### Procurement & Price Spike Loop
- `POST /api/v1/procurement/quotations` (`ROLE_PROCUREMENT_OFFICER`) — Logs vendor quote; auto-creates `PRICE_SPIKE_ALERT` if price jump exceeds `raw_material_spike_threshold_pct`.
- `PATCH /api/v1/procurement/purchase-orders/{id}/vendor-dispatch` (`ROLE_PROCUREMENT_OFFICER`) — Attaches vendor invoice and 3rd-party tracking code.

### Inventory & Shortfall Decision Engine
- `GET /api/v1/inventory/stock` (`ROLE_INVENTORY_MANAGER`, `ROLE_SALES_OFFICER`, `ROLE_SENIOR_MANAGER`, `ROLE_BUSINESS_OWNER`) — Shared stock view (sanitizes cost fields if caller is only `ROLE_SALES_OFFICER`).
- `POST /api/v1/inventory/purchase-orders/{id}/issue` (`ROLE_INVENTORY_MANAGER`) — Converts `DRAFT_AUTO` or manual draft into an issued or pending-approval PO.
- `GET /api/v1/inventory/sales-orders/{id}/fulfillment-options` (`ROLE_INVENTORY_MANAGER`) — Executes the **Spring JDBC Shortfall Calculator** and returns:
```json
{
  "salesOrderId": "uuid",
  "totalRequested": 1000,
  "primaryWarehouseAvailable": 600,
  "shortfallQuantity": 400,
  "directSplitTransferOptions": [
    {
      "sourceWarehouseId": "uuid-wh-b",
      "sourceWarehouseName": "Warehouse B",
      "surplusAvailable": 550,
      "historicalUnitCost": 120.00,
      "estimatedDirectFreight": 4500.00,
      "totalShortfallCost": 52500.00,
      "estimatedDeliveryDays": 2,
      "projectedOrderMarginPct": 18.40,
      "requiresMarginApproval": false
    }
  ],
  "freshProcurementOption": {
    "vendorId": "uuid-vendor-1",
    "vendorName": "Apex Raw Materials",
    "latestQuotedUnitPrice": 115.00,
    "estimatedInboundPlusOutboundFreight": 6200.00,
    "totalShortfallCost": 52200.00,
    "estimatedLeadTimeDays": 6,
    "projectedOrderMarginPct": 18.65,
    "requiresMarginApproval": false
  }
}
```

- `POST /api/v1/inventory/sales-orders/{id}/resolve-shortfall` (`ROLE_INVENTORY_MANAGER`) — Executes either the Direct Split Transfer (`creates two transportation_orders with explicit source_warehouse_ids`) or Fresh Procurement (`creates a linked purchase_order`).

### Logistics & Freight Quoting

- `PATCH /api/v1/logistics/transportation-orders/{id}/quote-freight` (`ROLE_LOGISTICS_MANAGER`) — Calculates and locks freight cost based on distance and weight factors.
- `PATCH /api/v1/logistics/transportation-orders/{id}/status` (`ROLE_LOGISTICS_MANAGER`) — Marks IN_TRANSIT or DELIVERED.

### Finance & Approvals

- `GET /api/v1/finance/alerts` (`ROLE_ACCOUNTANT`, `ROLE_BUSINESS_OWNER`) — Lists active `PRICE_SPIKE_ALERT` and `MARGIN_EROSION_ALERT` records.
- `POST /api/v1/finance/alerts/{id}/revise-price` (`ROLE_ACCOUNTANT`) — Updates product `base_selling_price` and closes the alert.
- `POST /api/v1/approvals/{type}/{id}/approve` (`ROLE_SENIOR_MANAGER`, `ROLE_ACCOUNTANT`, `ROLE_BUSINESS_OWNER`) — Enforces Maker-Checker (`created_by != current_user`).