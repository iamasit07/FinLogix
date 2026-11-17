# FinLogix Frontend Execution Plan — Closing Financial Resilience & RBAC Gaps

> **Instructions for Agent:** Read `AGENTS.md` and `.agents/rules/*` before starting. Maintain pure semantic HTML5, the shared `frontend/assets/css/style.css` green palette, and modular vanilla JS (`common.js`, `finance.js`, `db.js`). Do not introduce external CSS/JS frameworks.

---

## Task 1: Dynamic RBAC Sidebar Enforcement (`frontend/assets/js/common.js`)
**Objective:** Prove strict Role-Based Access Control (RBAC) visually when switching users in the Topbar `#topbar-role-switcher` dropdown.

- [ ] **Map Role-to-Route Permissions in `common.js`:**
  - Read `currentUser = db.getCurrentUser()` and evaluate the union (`OR`) of `currentUser.roles` (Rule 4 & Rule 5).
  - Define allowed sidebar navigation paths per role:
    - `Business Owner` (Level 1): All routes (`dashboard`, `finance`, `inventory`, `procurement`, `logistics`, `sales`, `approvals`, `access`).
    - `Senior Manager` (Level 2): `dashboard`, `inventory`, `procurement`, `logistics`, `sales`, `approvals`, `access` (Hide `finance` threshold editing or show read-only).
    - `Accountant` (Level 2): `dashboard`, `finance`, `approvals` (Hide Level 3 operational queues).
    - `Procurement Officer` (Level 3): `procurement` only.
    - `Inventory Manager` (Level 3): `inventory` only.
    - `Logistics Manager` (Level 3): `logistics` only.
    - `Sales Officer` (Level 3): `sales` only.
- [ ] **Filter Sidebar Links & Show RBAC Status Pill:**
  - Loop through `.sidebar .nav-list li a` and hide (`display: none`) any `<li>` whose `href` does not match the union of the active user's allowed modules.
  - Display a subtle indicator in `.sidebar-footer` showing `"RBAC Filter Active: Showing X of 8 Modules"` so evaluators see the dynamic filtering immediately upon switching roles.

---

## Task 2: Live Dynamic Financial & Executive KPIs (`frontend/dashboard/index.html`, `frontend/finance/index.html`, `frontend/assets/js/finance.js`)
**Objective:** Replace static hardcoded KPI numbers on the Dashboard and Finance hubs with live calculations from `window.FinLogixDB` (`localStorage`) so every operational CRUD action updates financial metrics in real time.

- [ ] **Add Identifiable `id` Hooks to KPI Values:**
  - In `frontend/dashboard/index.html` and `frontend/finance/index.html`, add IDs to the 4 `.kpi-value` elements:
    - `#kpi-available-capital`
    - `#kpi-locked-inventory`
    - `#kpi-net-margin`
    - `#kpi-active-alerts`
- [ ] **Compute Live KPIs in `common.js` / `finance.js`:**
  - **Locked Inventory Capital:** Calculate `SUM(item.available * item.landedCost)` across all records in `db.getInventory()` and format using `db.formatINR(totalLocked, false)`.
  - **Available Working Capital:** Calculate `67,70,000 - totalLockedInventory` (dynamically reflects cash freed when stock is sold/dispatched or locked when POs are received).
  - **Active Alerts Count:** Read `(db.getAll().alerts || []).length` and update `#kpi-active-alerts` (e.g., `"0 Pending"` with green badge once the price spike is resolved).
  - **Dynamic Alerts Feed on `dashboard/index.html`:** Render the `#alerts` card list directly from `db.getAll().alerts` so resolving an alert in `finance/index.html` immediately removes it from the Dashboard.

---

## Task 3: Interactive "Market Shift & Stress-Test Simulator" (`frontend/finance/index.html` & `frontend/finance/finance.js`)
**Objective:** Directly showcase the SGB **"Small Business Finance Resilience at the time of market shifts & unexpected shocks"** theme on the Accountant/Owner Finance page.

- [ ] **Add "Market Shock & Margin Stress-Test Simulator" Card to `frontend/finance/index.html`:**
  - Place a new `.card` right above **Financial Policies** with two interactive range sliders and a live financial impact summary:
    1. **Raw Material / Supplier Inflation Shock (`0%` to `+30%`, default `+12%`)** (`#sim-material-shock`)
    2. **3PL Freight & Fuel Surge (`0%` to `+25%`, default `+8%`)** (`#sim-freight-shock`)
- [ ] **Wire Real-Time Financial Resilience Calculations in `frontend/finance/finance.js`:**
  - As either slider moves, recalculate and update:
    - **Projected Net Margin %** (starting from `18.4%` baseline, dropping dynamically as material/freight shocks increase).
    - **Monthly Margin Erosion (₹):** Exact rupees lost per month at current `₹24,80,000` revenue run-rate.
    - **Recommended Auto-Repricing Adjustment (%):** Exact selling price hike needed to maintain the `15.0%` minimum acceptable margin hurdle.
    - **Resilience Status Badge:** Automatically switches between `badge-success` (`Resilient: Above 15% Hurdle`), `badge-warn` (`Margin Compression Warning`), and `badge-danger` (`Critical Breach: Action Required`).

---

## Verification Checklist Before Completion
1. Switch session in Topbar to **Priya Sharma (Sales Officer — L3)** $\rightarrow$ verify sidebar shrinks to only **Sales** and `sales/stock.html` masks supplier costs.
2. Switch session to **Sunita Rao (Accountant — L2)** $\rightarrow$ open `finance/index.html`, drag the **Market Shock** sliders, and click **Update Selling Price to ₹2,195** $\rightarrow$ verify `Locked Inventory`, `Active Alerts`, and Dashboard alerts update live.
3. Click **Reset Demo Data** in sidebar footer $\rightarrow$ verify clean restoration to factory seed state.
```