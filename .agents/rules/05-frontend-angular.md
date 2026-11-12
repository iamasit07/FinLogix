---
trigger: glob
globs: "**/*.ts, **/*.html, **/*.css, **/angular.json, **/tailwind.config.js"
description: "Angular Standalone Components, Tailwind CSS, Signals/Reactive Forms, and RBAC UI visibility standards."
---

# Frontend Engineering Standards (Angular + Tailwind CSS)

## 1. Component & State Architecture
- Use **Standalone Components** (`standalone: true`) across the application; do not create `NgModule` files.
- Use **Angular Signals** (`signal`, `computed`) for local component state and reactive cost/margin previews.
- Use **Typed Reactive Forms** (`FormBuilder.nonNullable`) for all data entry (Vendor Quotations, Purchase Orders, Freight Calculator, Sales Quotes).
- Use a centralized `AuthStore` service that decodes the user's JWT and exposes:
  - `currentUserId: Signal<string>`
  - `businessId: Signal<string>`
  - `roles: Signal<string[]>` (supports multiple roles per user)
  - `hasAnyRole(allowedRoles: string[]): boolean` (evaluates the union `OR` of assigned roles)

## 2. RBAC Route Guards & Structural Directives
- Protect routes using functional `CanActivateFn` guards checking `authStore.hasAnyRole(...)`.
- Build and use a reusable `*appHasRole="[...]"` structural directive to hide restricted UI sections:
  - **Sales Officers** see `WarehouseInventoryTable` (available stock quantities only) but NEVER see `baseline_unit_cost`, `vendor_name`, or `target_margin_pct` columns.
  - **Maker-Checker UI Lock:** In any approval table (POs, Sales Discounts, Margin Exceptions), if `row.createdByUserId === authStore.currentUserId()`, disable the **Approve** button and display a badge: `"Created by you — Escalated to Peer / Business Owner"`.

## 3. Core Interactive Views to Maintain
1. **Inventory Manager — Shortfall Fulfillment Modal:**
   - Displays side-by-side comparison cards returned by the backend JDBC calculator:
     - **Card 1: Direct Split Transfer** (shows source warehouse name, surplus stock available, transfer freight cost, total cost, and delivery days).
     - **Card 2: Fresh Vendor Procurement** (shows latest vendor quote cost, inbound + outbound freight, total cost, and vendor lead time).
   - Highlights whether the selected option triggers a **Margin Erosion Alert** for the Accountant.
2. **Accountant — Price Spike Alert Drawer:**
   - Shows old material cost vs. new vendor quote percentage jump, current final product selling price, eroded margin percentage, and a one-click input to revise the final product's `base_selling_price`.