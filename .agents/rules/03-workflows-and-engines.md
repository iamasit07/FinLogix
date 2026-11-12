---
trigger: model_decision
description: "Load when implementing core domain workflows: Reorder Point (ROP) auto-drafting, Buy-vs-Direct-Transfer cost calculator, Procurement price spike alerts, Logistics freight quoting, or Sales discount approvals."
---

# Core Supply Chain & Finance Resilience Engines

## 1. Hybrid Stock Replenishment Engine (ROP Auto-Draft + Human Approval)
- **Trigger:** Whenever available stock (`quantity_available`) for a product in a warehouse drops at or below its `reorder_point` (ROP) after a sale or transfer.
- **System Action:** Automatically insert a Purchase Order in `DRAFT_AUTO` status (if an active draft/open PO does not already exist for that warehouse + product) with recommended quantity based on historical velocity.
- **Human-in-the-Loop:** The `INVENTORY_MANAGER` reviews `DRAFT_AUTO` POs on their dashboard, adjusts quantities if needed, and clicks **Issue PO**:
  - If `estimated_total <= po_approval_threshold`, status transitions to `ISSUED_TO_PROCUREMENT`.
  - If `estimated_total > po_approval_threshold`, status transitions to `PENDING_APPROVAL` (routed to `SENIOR_MANAGER` / `ACCOUNTANT` via Maker-Checker rules).

## 2. Large Order Shortfall: "Buy vs. Direct Transfer" Decision Engine
- **Trigger:** A confirmed Sales Order requires `Q_total` units at `Warehouse_A`, where `Warehouse_A.available < Q_total` (Shortfall `Q_short = Q_total - Warehouse_A.available`).
- **System Calculation (via Spring JDBC):** Present two calculated fulfillment options for `Q_short` to the `INVENTORY_MANAGER`:
  1. **Option 1 — Direct Split Transfer from Source Warehouse (`Warehouse_B`):**
     - Only include candidate warehouses where `surplus_stock = (quantity_available - safety_stock) >= Q_short`.
     - `Estimated_Cost = (Historical_Unit_Cost_at_B * Q_short) + Estimated_Freight(Warehouse_B -> Customer_Location)`.
     - Ships `Warehouse_A.available` directly from A to Customer, and `Q_short` directly from B to Customer (never ship B -> A -> Customer).
  2. **Option 2 — Fresh Vendor Procurement:**
     - `Estimated_Cost = (Latest_Vendor_Quote_Unit_Price * Q_short) + Estimated_Inbound_Freight + Estimated_Outbound_Freight(Warehouse_A -> Customer_Location)`.
     - Includes estimated vendor lead time in days.
- **Margin Guardrail:** If the option selected by the `INVENTORY_MANAGER` reduces the order's net profit margin below the minimum threshold set by the `ACCOUNTANT`, place the fulfillment decision into `PENDING_MARGIN_APPROVAL` for the `ACCOUNTANT` / `SENIOR_MANAGER`.

## 3. Raw Material Price Spike & Margin Protection Loop
- **Trigger:** `PROCUREMENT_OFFICER` enters a new Vendor Quotation for a raw material/good.
- **Condition:** If `new_quote_price > baseline_price * (1 + raw_material_spike_threshold_pct / 100)`:
  - Create a high-priority `PRICE_SPIKE_ALERT` notification routed to `ROLE_ACCOUNTANT`.
  - Provide the `ACCOUNTANT` with a one-click simulation showing the impact on final product margins and an action to update the final product's `base_selling_price`.

## 4. Sales Quoting, Discount Band & Shipping Order Loop
- `SALES_OFFICER` creates a Customer Quote.
- If `requested_discount_pct <= max_sales_discount_pct` (from `business_settings`), the quote can be finalized immediately into an Invoice and a **Shipping Order (SO)** is generated for the `LOGISTICS_MANAGER`.
- If `requested_discount_pct > max_sales_discount_pct`, the quote locks into `PENDING_DISCOUNT_APPROVAL` and routes to `SENIOR_MANAGER` (or `BUSINESS_OWNER` if Maker-Checker applies).