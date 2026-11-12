---
trigger: model_decision
description: "Load when implementing Spring Security authentication, RBAC permissions, user provisioning, or Angular role-based UI visibility and route guards."
---

# 4-Tier Hierarchy & Role-Based Access Control (RBAC) Matrix

## Role Enum Definitions
- **Level 0 (Platform):** `ROLE_SOFTWARE_ADMIN`
- **Level 1 (Tenant Admin):** `ROLE_BUSINESS_OWNER`
- **Level 2 (Management & Finance):** `ROLE_SENIOR_MANAGER`, `ROLE_ACCOUNTANT`
- **Level 3 (Operations):** `ROLE_PROCUREMENT_OFFICER`, `ROLE_INVENTORY_MANAGER`, `ROLE_LOGISTICS_MANAGER`, `ROLE_SALES_OFFICER`

## Module & Data Visibility Rules

### Level 0: `ROLE_SOFTWARE_ADMIN`
- **Access:** Tenant onboarding, system health/debug logs, T&C compliance monitoring, tenant suspension/revocation.
- **Restrictions:** Does not participate in tenant business workflows (POs, Sales, Approvals).

### Level 1: `ROLE_BUSINESS_OWNER`
- **Access:** Full tenant access across all modules, overall budget allocation, creation of Level 2 (`SENIOR_MANAGER`, `ACCOUNTANT`) and Level 3 users, fallback approver for Maker-Checker escalations.

### Level 2: `ROLE_SENIOR_MANAGER`
- **Access:** Operational overview across all warehouses, approval queue for high-value POs and excess sales discounts (subject to Maker-Checker rule), warehouse resource/capex investment recommendations, creation of Level 3 users (if enabled by Business Owner).
- **Restrictions:** Cannot modify profit margins, base product pricing, or financial thresholds owned by `ACCOUNTANT` / `BUSINESS_OWNER`.

### Level 2: `ROLE_ACCOUNTANT`
- **Access:** Financial dashboard, profit margin configuration, final selling price revisions, approval thresholds, vendor price-spike alerts (`HIGH_PRICE_ALERT`), vendor invoices, and customer billing ledgers.
- **Restrictions:** Does not execute daily warehouse dispatch or procurement order entry.

### Level 3: Operations Roles (Strict Data Isolation)
1. **`ROLE_PROCUREMENT_OFFICER`:**
   - **Visible:** Approved PO queue, Vendor directory, Vendor Quotations, Inbound Shipment Tracking, Vendor Invoices.
   - **Hidden:** Company budget, profit margins, customer list, sales quotes.
2. **`ROLE_INVENTORY_MANAGER`:**
   - **Visible:** Multi-warehouse stock levels (shared view), Reorder Point (ROP) Draft PO alerts, PO generation, Buy-vs-Direct-Transfer fulfillment calculator, Transportation Order (TO) creation.
   - **Hidden:** Vendor negotiation history, company budget, customer discount negotiations.
3. **`ROLE_LOGISTICS_MANAGER`:**
   - **Visible:** Transportation Orders (TOs), Shipping Orders (SOs), Freight Quote Calculator (distance & weight factors), shipment dispatch & delivery status updates.
   - **Hidden:** Raw material prices, vendor directory, company budget, profit margins.
4. **`ROLE_SALES_OFFICER`:**
   - **Visible:** Shared warehouse stock availability (read-only), Customer directory, Sales Quotes & Billing, Discount Approval requests, Shipping Order (SO) generation.
   - **Hidden:** Vendor directory, raw material purchase prices, profit margins, company budgets.