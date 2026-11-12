---
trigger: always_on
description: "Non-negotiable domain invariants and business rules for the SGB platform."
---

# Core Business Invariants (Must Never Be Violated)

1. **Tenant Configurable Thresholds:**
   - Never hardcode approval limits, price spike percentages, or discount caps.
   - Always fetch `po_approval_threshold`, `raw_material_spike_threshold_pct`, and `max_sales_discount_pct` from the tenant's `business_settings` table.

2. **Purchase Order & Discount Approval Gates:**
   - If a Purchase Order's `total_amount > po_approval_threshold`, its status must be set to `PENDING_APPROVAL` (never directly to `ISSUED`).
   - If a Sales Quote's `discount_pct > max_sales_discount_pct`, its status must be set to `PENDING_APPROVAL` (never directly to `APPROVED`).

3. **Mandatory Source Warehouse on Transfers:**
   - Every Transportation Order (TO) for inter-warehouse or cross-warehouse fulfillment must explicitly require a non-null `source_warehouse_id` and destination (`destination_warehouse_id` or `customer_shipping_address`).

4. **Multi-Role Union Permissions:**
   - Users can hold multiple roles simultaneously (`user_roles` join table).
   - Effective permissions are calculated as the union (`OR`) of all roles assigned to the authenticated user.

5. **Maker-Checker Segregation (`created_by != approved_by`):**
   - A user can NEVER approve a Purchase Order, Transportation Order, or Sales Discount that they created themselves (`request.getCreatedBy().equals(currentUser.getId())` must throw `SelfApprovalForbiddenException`), even if they hold a Level 2 role.
   - **Auto-Escalation:** If the creator is the only Level 2 user (`SENIOR_MANAGER` / `ACCOUNTANT`) in that business, automatically escalate the approval target to Level 1 (`BUSINESS_OWNER`).

6. **Non-Negative Inventory Guarantee:**
   - Warehouse inventory (`quantity_available`) can never become negative.
   - Enforce `CHECK (quantity_available >= 0)` in PostgreSQL and acquire a pessimistic write lock (`SELECT ... FOR UPDATE` / `LockModeType.PESSIMISTIC_WRITE`) before deducting or reserving stock.

7. **Restricted Manager Provisioning:**
   - Only `BUSINESS_OWNER` (Level 1) can create or assign Level 2 roles (`SENIOR_MANAGER`, `ACCOUNTANT`).
   - A `SENIOR_MANAGER` (if delegated user-creation access) can only create or assign Level 3 roles (`PROCUREMENT_OFFICER`, `INVENTORY_MANAGER`, `LOGISTICS_MANAGER`, `SALES_OFFICER`).