/**
 * FinLogix — Inventory & Multi-Warehouse Shortfall Controller
 * Module: inventory.js
 *
 * Responsibilities:
 * 1. Multi-Warehouse Inventory Stock Tables (#warehouse-ggn-table, #warehouse-noi-table)
 * 2. Visual Alerts for Stock Below Reorder Point (ROP) Thresholds
 * 3. Cross-Warehouse Shortfall Resolution: Buy vs. Direct Transfer Calculator
 * 4. Resolve Shortfall via Direct Transfer (.btn-resolve-transfer)
 * 5. Resolve Shortfall via Local Vendor Procurement (.btn-resolve-buy)
 */
(function () {
  "use strict";

  if (window.FinLogixInventoryLoaded) return;
  window.FinLogixInventoryLoaded = true;

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    // --- ISSUE 1: DYNAMIC PER-WAREHOUSE STOCK & NEW WAREHOUSE CREATION ---
    const whOptionBar = document.getElementById("warehouse-option-bar");
    const whInfoCard = document.getElementById("active-warehouse-info");
    const whTableBody = document.querySelector(
      "#dynamic-warehouse-table tbody",
    );
    const formCreateWh = document.getElementById("form-create-warehouse");

    let activeFacilityCode = "WH-GGN-01";

    function renderWarehouseView() {
      if (!whOptionBar || !whInfoCard || !whTableBody) return;
      const facilities = db.getFacilities();
      if (
        !facilities.some((f) => f.code === activeFacilityCode) &&
        facilities.length > 0
      ) {
        activeFacilityCode = facilities[0].code;
      }

      whOptionBar.innerHTML = facilities
        .map((f) => {
          const items = db.getInventory(f.code);
          const lowCount = items.filter(
            (i) =>
              i.available < i.reorderPoint || i.status === "Order Shortfall",
          ).length;
          const isActive = f.code === activeFacilityCode;
          return `
            <button type="button" class="option-btn ${isActive ? "active" : ""}" data-wh-code="${window.escapeHTML(f.code)}">
              <span>${window.escapeHTML(f.name)}</span>
              <span class="badge ${lowCount > 0 ? "badge-danger" : "badge-success"}">
                ${window.escapeHTML(f.code)}${lowCount > 0 ? ` (${lowCount} Alert${lowCount > 1 ? "s" : ""})` : ""}
              </span>
            </button>
          `;
        })
        .join("");

      whOptionBar.querySelectorAll(".option-btn").forEach((btn) => {
        btn.addEventListener("click", () => {
          activeFacilityCode = btn.getAttribute("data-wh-code");
          renderWarehouseView();
        });
      });

      const currentFac = facilities.find((f) => f.code === activeFacilityCode);
      const stockItems = db.getInventory(activeFacilityCode);
      const totalUnits = stockItems.reduce(
        (acc, item) => acc + (Number(item.available) || 0),
        0,
      );
      const lowItemsCount = stockItems.filter(
        (i) => i.available < i.reorderPoint || i.status === "Order Shortfall",
      ).length;

      if (currentFac) {
        whInfoCard.innerHTML = `
          <div class="card-header">
            <div>
              <span class="card-title">Warehouse Info &bull; ${window.escapeHTML(currentFac.name)}</span>
              <span class="badge badge-success" style="margin-left: 8px">${window.escapeHTML(currentFac.code)}</span>
            </div>
            <span class="badge ${lowItemsCount > 0 ? "badge-danger" : "badge-success"}">
              ${lowItemsCount > 0 ? `${lowItemsCount} SKU Alert(s)` : `Operational • ${currentFac.utilisedPct}% Utilized`}
            </span>
          </div>
          <div class="form-grid">
            <div class="form-group">
              <label>Facility Address</label>
              <input class="form-control" type="text" value="${window.escapeHTML(currentFac.address)}" readonly />
            </div>
            <div class="form-group">
              <label>Facility Head / Supervisor</label>
              <input class="form-control" type="text" value="${window.escapeHTML(currentFac.supervisor)}" readonly />
            </div>
            <div class="form-group">
              <label>Storage Capacity</label>
              <input class="form-control" type="text" value="${window.escapeHTML(String(currentFac.storageSqFt))} sq ft" readonly />
            </div>
            <div class="form-group">
              <label>Current Stock Units</label>
              <input class="form-control" type="text" value="${totalUnits} units across ${stockItems.length} active SKUs" readonly />
            </div>
            <div class="form-group">
              <label>Safety Buffer Compliance</label>
              <input class="form-control" type="text" value="${lowItemsCount === 0 ? "100% Buffer Met (0 Deficits)" : `${lowItemsCount} SKU(s) Require Attention`}" readonly style="font-weight:700;color:${lowItemsCount === 0 ? "#059669" : "#be123c"};" />
            </div>
          </div>
        `;
      }

      const tableTitle = document.getElementById("active-wh-table-title");
      const tableBadge = document.getElementById("active-wh-table-badge");
      if (tableTitle && currentFac)
        tableTitle.textContent = `Itemized Stock • ${currentFac.name}`;
      if (tableBadge && currentFac)
        tableBadge.textContent = `${currentFac.code} Ledger`;

      if (stockItems.length === 0) {
        whTableBody.innerHTML = `
          <tr>
            <td colspan="9" style="text-align:center;padding:28px;color:#64748b;font-weight:600;">
              No stock items recorded in <strong>${window.escapeHTML(currentFac ? currentFac.name : activeFacilityCode)}</strong> yet. New warehouse ledger is currently empty.
            </td>
          </tr>
        `;
      } else {
        whTableBody.innerHTML = stockItems
          .map((i) => {
            const isLow =
              i.available < i.reorderPoint || i.status === "Order Shortfall";
            return `
              <tr style="${isLow ? "background:#fff1f2;" : ""}">
                <td><strong>${window.escapeHTML(i.sku)}</strong></td>
                <td>${window.escapeHTML(i.description)}</td>
                <td>${window.escapeHTML(i.category)}</td>
                <td><strong style="color:${isLow ? "#be123c" : "#059669"};">${window.escapeHTML(String(i.available))} units</strong></td>
                <td>${window.escapeHTML(String(i.buffer))}</td>
                <td>${window.escapeHTML(String(i.reorderPoint))}</td>
                <td>${db.formatINR(i.landedCost)} / unit</td>
                <td><span class="badge ${isLow ? "badge-danger" : "badge-success"}">${window.escapeHTML(i.status)}</span></td>
                <td>
                  ${isLow ? `<a href="shortfall.html" class="btn btn-primary btn-sm">Resolve Shortfall &rarr;</a>` : `<span class="badge badge-muted">Healthy</span>`}
                </td>
              </tr>
            `;
          })
          .join("");
      }
    }

    if (whOptionBar) renderWarehouseView();

    if (formCreateWh) {
      formCreateWh.addEventListener("submit", (e) => {
        e.preventDefault();
        const code = document
          .getElementById("new-wh-code")
          ?.value.trim()
          .toUpperCase();
        const name = document.getElementById("new-wh-name")?.value.trim();
        const address = document.getElementById("new-wh-addr")?.value.trim();
        const supervisor = document.getElementById("new-wh-sup")?.value.trim();
        const storageSqFt = document.getElementById("new-wh-sqft")?.value;

        if (!code || !name) return;
        const created = db.addFacility({
          code,
          name,
          address,
          supervisor,
          storageSqFt,
        });
        activeFacilityCode = created.code;
        renderWarehouseView();
        formCreateWh.reset();
        window.location.hash = "";
        if (window.showToast) {
          window.showToast(
            `Warehouse ${created.name} (${created.code}) created with an empty stock list!`,
            "success",
          );
        }
      });
    }

    // --- ISSUE 2: CLICKABLE STOCK SHORTFALL ROWS WITH DYNAMIC DETAIL VIEW ---
    const shortfallTableBody = document.querySelector("#shortfall-table tbody");
    const shortfallDetailContainer = document.getElementById(
      "shortfall-detail-container",
    );
    let selectedShortfallId = null;

    function getShortfallItems() {
      const allInv = db.getInventory();
      return allInv.filter(
        (i) =>
          (i.sku === "IND-FLNG-50" && i.facilityCode === "WH-MRT-02") ||
          i.available < i.reorderPoint ||
          i.status === "Order Shortfall",
      );
    }

    function renderShortfallPage() {
      if (!shortfallTableBody || !shortfallDetailContainer) return;
      const items = getShortfallItems();

      shortfallTableBody.innerHTML = items
        .map((item) => {
          const isOrderShortfall =
            item.sku === "IND-FLNG-50" && item.facilityCode === "WH-MRT-02";
          const reqUnits = isOrderShortfall ? 1000 : item.reorderPoint + 150;
          const deficit = isOrderShortfall
            ? Math.max(0, 1000 - item.available)
            : Math.max(0, item.reorderPoint - item.available);
          const isResolved = deficit === 0;
          const isSelected = selectedShortfallId === item.id;

          return `
            <tr class="clickable-row" data-item-id="${window.escapeHTML(item.id)}" style="${isSelected ? "background:#ecfdf5;outline:2px solid #059669;" : ""}">
              <td><strong>${window.escapeHTML(item.sku)}</strong></td>
              <td>${window.escapeHTML(item.description)}${isOrderShortfall ? " (Order #SO-904)" : ""}</td>
              <td>${window.escapeHTML(item.facilityCode)} (${window.escapeHTML(item.facility)})</td>
              <td>${item.available} units${isOrderShortfall ? " (Req: 1,000)" : ""}</td>
              <td>${item.buffer}</td>
              <td>${item.reorderPoint}</td>
              <td><strong style="color:${isResolved ? "#059669" : "#be123c"};">${isResolved ? "0 Deficit (Resolved)" : `-${deficit} units`}</strong></td>
              <td><span class="badge ${isResolved ? "badge-success" : "badge-danger"}">${window.escapeHTML(item.status)}</span></td>
              <td>
                <button type="button" class="btn ${isSelected ? "btn-primary" : "btn-secondary"} btn-sm">
                  ${isSelected ? "Viewing Below ↓" : "Compare Options"}
                </button>
              </td>
            </tr>
          `;
        })
        .join("");

      shortfallTableBody.querySelectorAll("tr.clickable-row").forEach((row) => {
        row.addEventListener("click", () => {
          const itemId = row.getAttribute("data-item-id");
          selectedShortfallId = selectedShortfallId === itemId ? null : itemId;
          renderShortfallPage();
        });
      });

      if (!selectedShortfallId) {
        shortfallDetailContainer.style.display = "none";
        shortfallDetailContainer.innerHTML = "";
        return;
      }

      const activeItem = items.find((i) => i.id === selectedShortfallId);
      if (!activeItem) {
        shortfallDetailContainer.style.display = "none";
        return;
      }

      const isOrderShortfall =
        activeItem.sku === "IND-FLNG-50" &&
        activeItem.facilityCode === "WH-MRT-02";
      const deficitUnits = isOrderShortfall
        ? Math.max(200, 1000 - activeItem.available)
        : Math.max(100, activeItem.reorderPoint * 2 - activeItem.available);
      const ggnSurplus = db
        .getInventory("WH-GGN-01")
        .find((i) => i.sku === activeItem.sku);
      const surplusAvailable = ggnSurplus ? ggnSurplus.available : 550;
      const histCost = activeItem.landedCost || 120;
      const transferMatCost = deficitUnits * histCost;
      const transferFreight = 4500;
      const transferTotal = transferMatCost + transferFreight;

      const vendorUnitQuote = Math.round(histCost * 0.96);
      const vendorMatCost = deficitUnits * vendorUnitQuote;
      const vendorInboundFreight = 3800;
      const vendorOutboundFreight = 2400;
      const vendorTotal =
        vendorMatCost + vendorInboundFreight + vendorOutboundFreight;

      shortfallDetailContainer.style.display = "block";
      shortfallDetailContainer.innerHTML = `
        <div class="card-header" style="margin-top:10px;margin-bottom:14px;padding-bottom:8px;border-bottom:1px solid #bbf7d0;">
          <span class="card-title">Fulfillment Comparison &bull; ${window.escapeHTML(activeItem.sku)} (${deficitUnits} Units Replenishment)</span>
          <span class="badge badge-muted">Facility: ${window.escapeHTML(activeItem.facilityCode)} | Available: ${activeItem.available} units</span>
        </div>
        <div class="grid-2">
          <div class="card">
            <div class="card-header">
              <span class="card-title">Option 1: Direct Transfer</span>
              <span class="badge badge-success">Fastest: 2 Days</span>
            </div>
            <div class="table-wrap">
              <table>
                <tbody>
                  <tr><td><strong>Fulfillment Route</strong></td><td>Inter-Warehouse Balance Transfer</td></tr>
                  <tr><td><strong>Sourcing Origin</strong></td><td>Gurugram Hub (WH-GGN-01) [${surplusAvailable} Available]</td></tr>
                  <tr><td><strong>Supplied Units</strong></td><td>${deficitUnits} units</td></tr>
                  <tr><td><strong>Base Unit Price</strong></td><td>${db.formatINR(histCost)} / unit (Historical Cost)</td></tr>
                  <tr><td><strong>Base Material Cost</strong></td><td>${db.formatINR(transferMatCost)}</td></tr>
                  <tr><td><strong>Direct Transfer Freight</strong></td><td>${db.formatINR(transferFreight)}</td></tr>
                  <tr><td><strong>Total Landed Cost</strong></td><td><strong style="font-size:16px;color:#059669;">${db.formatINR(transferTotal)}</strong></td></tr>
                  <tr><td><strong>Delivery Lead Time</strong></td><td><span class="badge badge-success">2 Business Days</span></td></tr>
                </tbody>
              </table>
            </div>
            <div style="margin-top:16px;">
              <button type="button" id="btn-dynamic-transfer" class="btn btn-primary" style="width:100%;">
                Authorize Transfer (${deficitUnits} units from WH-GGN-01)
              </button>
            </div>
          </div>

          <div class="card">
            <div class="card-header">
              <span class="card-title">Option 2: Vendor Purchase</span>
              <span class="badge badge-warn">Longer Lead: 6 Days</span>
            </div>
            <div class="table-wrap">
              <table>
                <tbody>
                  <tr><td><strong>Fulfillment Route</strong></td><td>Fresh Supplier Procurement Order</td></tr>
                  <tr><td><strong>Sourcing Origin</strong></td><td>Patel Industrial Supplies (External)</td></tr>
                  <tr><td><strong>Supplied Units</strong></td><td>${deficitUnits} units</td></tr>
                  <tr><td><strong>Base Unit Price</strong></td><td>${db.formatINR(vendorUnitQuote)} / unit (Commercial Quote)</td></tr>
                  <tr><td><strong>Base Material Cost</strong></td><td>${db.formatINR(vendorMatCost)}</td></tr>
                  <tr><td><strong>Inbound + Outbound Freight</strong></td><td>${db.formatINR(vendorInboundFreight + vendorOutboundFreight)}</td></tr>
                  <tr><td><strong>Total Landed Cost</strong></td><td><strong style="font-size:16px;color:#059669;">${db.formatINR(vendorTotal)}</strong></td></tr>
                  <tr><td><strong>Delivery Lead Time</strong></td><td><span class="badge badge-warn">6 Business Days</span></td></tr>
                </tbody>
              </table>
            </div>
            <div style="margin-top:16px;">
              <button type="button" id="btn-dynamic-buy" class="btn btn-secondary" style="width:100%;">
                Issue Purchase Order to Supplier (${deficitUnits} units)
              </button>
            </div>
          </div>
        </div>
      `;

      document
        .getElementById("btn-dynamic-transfer")
        ?.addEventListener("click", () => {
          try {
            const order = db.resolveShortfall(
              activeItem.sku,
              activeItem.facilityCode,
              "transfer",
              deficitUnits,
            );
            renderShortfallPage();
            if (window.showToast) {
              window.showToast(
                `Direct Transfer ${order.id} authorized for ${deficitUnits} units of ${activeItem.sku}!`,
                "success",
              );
            }
          } catch (err) {
            if (window.showToast) window.showToast(err.message, "error");
          }
        });

      document
        .getElementById("btn-dynamic-buy")
        ?.addEventListener("click", () => {
          const po = db.resolveShortfall(
            activeItem.sku,
            activeItem.facilityCode,
            "buy",
            deficitUnits,
          );
          renderShortfallPage();
          if (window.showToast) {
            window.showToast(
              `Purchase Order ${po.id} issued for ${deficitUnits} units of ${activeItem.sku}!`,
              "success",
            );
          }
        });
    }

    if (shortfallTableBody) renderShortfallPage();
  });
})();
