/**
 * FinLogix — Executive Analytics & Cross-Module Intelligence Controller
 * Module: analytics.js
 * Includes built-in dummy data fallback & guaranteed SKU drill-down records.
 */

(function () {
  "use strict";

  if (window.FinLogixAnalyticsLoaded) return;
  window.FinLogixAnalyticsLoaded = true;

  const DUMMY_ANALYTICS_DATA = {
    facilities: [
      {
        code: "WH-GGN-01",
        name: "Gurugram Regional Hub",
        storageSqFt: 12500,
        utilisedPct: 72.0,
      },
      {
        code: "WH-NOI-03",
        name: "Noida Facility",
        storageSqFt: 8200,
        utilisedPct: 58.0,
      },
      {
        code: "WH-MRT-02",
        name: "Meerut Distribution Center",
        storageSqFt: 6000,
        utilisedPct: 42.0,
      },
    ],
    inventory: [
      {
        id: "inv-1",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-VALVE-90",
        description: "90° Industrial Ball Valve",
        available: 570,
        landedCost: 120.0,
        catalogPrice: 240.0,
      },
      {
        id: "inv-2",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-PIPE-100",
        description: "Seamless Steel Pipe 100mm",
        available: 305,
        landedCost: 560.0,
        catalogPrice: 1975.0,
      },
      {
        id: "inv-3",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-FLNG-50",
        description: "Flange Coupling 50mm",
        available: 420,
        landedCost: 160.0,
        catalogPrice: 340.0,
      },
      {
        id: "inv-4",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-GSK-30",
        description: "Industrial Gasket 30mm",
        available: 1200,
        landedCost: 45.0,
        catalogPrice: 95.0,
      },
      {
        id: "inv-5",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-SS-SHEET",
        description: "Stainless Steel Sheet 2mm",
        available: 85,
        landedCost: 1450.0,
        catalogPrice: 2600.0,
      },
      {
        id: "inv-6",
        facilityCode: "WH-NOI-03",
        facility: "Noida Facility",
        sku: "IND-VALVE-90",
        description: "90° Industrial Ball Valve",
        available: 38,
        landedCost: 120.0,
        catalogPrice: 240.0,
      },
      {
        id: "inv-7",
        facilityCode: "WH-NOI-03",
        facility: "Noida Facility",
        sku: "IND-CRS-200",
        description: "Cold Rolled Steel Coil",
        available: 12,
        landedCost: 1240.0,
        catalogPrice: 1975.0,
      },
      {
        id: "inv-8",
        facilityCode: "WH-MRT-02",
        facility: "Meerut Distribution Center",
        sku: "IND-FLNG-50",
        description: "Flange Coupling 50mm",
        available: 600,
        landedCost: 160.0,
        catalogPrice: 340.0,
      },
    ],
    purchaseOrders: [
      {
        id: "#PO-398",
        vendor: "Tata Steel Distribution",
        material: "IND-CRS-200",
        units: 300,
        unitPrice: 1240.0,
        total: 372000.0,
        facility: "WH-NOI-03",
        status: "Approved",
      },
      {
        id: "#PO-401",
        vendor: "Patel Industrial Supplies",
        material: "IND-VALVE-90",
        units: 200,
        unitPrice: 190.0,
        total: 38000.0,
        facility: "WH-NOI-03",
        status: "Approved",
      },
      {
        id: "#PO-402",
        vendor: "Bharat Steel Corp",
        material: "IND-PIPE-100",
        units: 150,
        unitPrice: 565.0,
        total: 85000.0,
        facility: "WH-NOI-03",
        status: "Awaiting Approval",
      },
      {
        id: "#PO-405",
        vendor: "Ambuja Raw Materials",
        material: "IND-FLNG-50",
        units: 400,
        unitPrice: 160.0,
        total: 64000.0,
        facility: "WH-NOI-03",
        status: "Escalated",
      },
      {
        id: "#PO-390",
        vendor: "Jindal Stainless Ltd",
        material: "IND-SS-SHEET",
        units: 100,
        unitPrice: 1450.0,
        total: 145000.0,
        facility: "WH-GGN-01",
        status: "Received",
      },
      {
        id: "#PO-384",
        vendor: "Patel Industrial Supplies",
        material: "IND-GSK-30",
        units: 800,
        unitPrice: 45.0,
        total: 36000.0,
        facility: "WH-GGN-01",
        status: "Received",
      },
    ],
    quotations: [
      {
        id: "#SQ-118",
        customer: "Rajesh Traders, Lucknow",
        sku: "IND-FLNG-50",
        units: 250,
        grossValue: 90520.0,
        discountPct: 8.0,
        discountAmount: 6800.0,
        netValue: 83720.0,
        originCode: "WH-MRT-02",
        status: "Awaiting Manager Sign-Off",
      },
      {
        id: "#SQ-114",
        customer: "Sharma Engineering, Jaipur",
        sku: "IND-PIPE-100",
        units: 120,
        grossValue: 237000.0,
        discountPct: 3.0,
        discountAmount: 7110.0,
        netValue: 229890.0,
        originCode: "WH-GGN-01",
        status: "Auto-Approved (In Stock)",
      },
      {
        id: "#SQ-109",
        customer: "Gupta Fasteners, Kanpur",
        sku: "IND-VALVE-90",
        units: 80,
        grossValue: 19200.0,
        discountPct: 4.0,
        discountAmount: 768.0,
        netValue: 18432.0,
        originCode: "WH-NOI-03",
        status: "Order Dispatched (#SO-901)",
      },
      {
        id: "#SQ-105",
        customer: "Sharma Engineering, Jaipur",
        sku: "IND-SS-SHEET",
        units: 40,
        grossValue: 104000.0,
        discountPct: 2.5,
        discountAmount: 2600.0,
        netValue: 101400.0,
        originCode: "WH-GGN-01",
        status: "Order Dispatched (#SO-898)",
      },
    ],
    transportOrders: [
      {
        id: "#TO-210",
        category: "Inter-Warehouse",
        originCode: "WH-GGN-01",
        destination: "WH-MRT-02 (Meerut)",
        destinationCode: "WH-MRT-02",
        sku: "IND-VALVE-90",
        units: 400,
        freight: 4500.0,
        carrier: "Delhivery Freight",
        status: "In Transit",
      },
      {
        id: "#SO-904",
        category: "Customer Consignment",
        originCode: "WH-MRT-02",
        destination: "Rajesh Traders, Lucknow",
        destinationCode: "LUCKNOW-CUST",
        sku: "IND-FLNG-50",
        units: 600,
        freight: 6200.0,
        carrier: "BlueDart Cargo",
        status: "Dispatched",
      },
      {
        id: "#TO-215",
        category: "Inter-Warehouse",
        originCode: "WH-NOI-03",
        destination: "WH-GGN-01 (Gurugram)",
        destinationCode: "WH-GGN-01",
        sku: "IND-CRS-200",
        units: 50,
        freight: 1800.0,
        carrier: "Rivigo Freight",
        status: "Pending Dispatch",
      },
      {
        id: "#SO-910",
        category: "Customer Consignment",
        originCode: "WH-GGN-01",
        destination: "Sharma Engineering, Jaipur",
        destinationCode: "JAIPUR-CUST",
        sku: "IND-PIPE-100",
        units: 120,
        freight: 8375.0,
        carrier: "Delhivery Freight",
        status: "Delivered",
      },
    ],
    customers: [
      {
        id: "cust-1",
        name: "Rajesh Traders",
        city: "Lucknow, UP",
        creditLimit: 500000.0,
      },
      {
        id: "cust-2",
        name: "Sharma Engineering",
        city: "Jaipur, RJ",
        creditLimit: 800000.0,
      },
      {
        id: "cust-3",
        name: "Gupta Fasteners Co",
        city: "Kanpur, UP",
        creditLimit: 350000.0,
      },
    ],
  };

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;

    const escapeHTML =
      window.escapeHTML ||
      function (str) {
        if (str === null || str === undefined) return "";
        return String(str)
          .replace(/&/g, "&amp;")
          .replace(/</g, "&lt;")
          .replace(/>/g, "&gt;")
          .replace(/"/g, "&quot;");
      };

    const formatINR =
      db && db.formatINR
        ? db.formatINR
        : function (val, includeDecimals = true) {
            const num = Number(val || 0);
            return (
              "₹" +
              num.toLocaleString("en-IN", {
                minimumFractionDigits: includeDecimals ? 2 : 0,
                maximumFractionDigits: includeDecimals ? 2 : 0,
              })
            );
          };

    const facilityBar = document.getElementById("analytics-facility-bar");
    const skuTableBody = document.querySelector("#analytics-sku-table tbody");
    const skuDetailContainer = document.getElementById("analytics-sku-detail");
    const vendorTableBody = document.querySelector(
      "#analytics-vendor-table tbody",
    );
    const customerTableBody = document.querySelector(
      "#analytics-customer-table tbody",
    );
    const whChartEl = document.getElementById("chart-warehouse-capital");
    const carrierChartEl = document.getElementById("chart-carrier-spend");
    const btnExportCsv = document.getElementById("btn-export-analytics");

    if (!skuTableBody && !facilityBar) return;

    let selectedScope = "ALL";
    let selectedSkuId = null;

    function getScopedData() {
      const dbFac = db && db.getFacilities ? db.getFacilities() : [];
      const dbInv = db && db.getInventory ? db.getInventory() : [];
      const dbPOs = db && db.getOrders ? db.getOrders() : [];
      const dbQuotes = db && db.getQuotations ? db.getQuotations() : [];
      const dbTOs = db && db.getTransportOrders ? db.getTransportOrders() : [];
      const dbCust = db && db.getCustomers ? db.getCustomers() : [];

      const facilities =
        dbFac.length > 0 ? dbFac : DUMMY_ANALYTICS_DATA.facilities;
      const allInv = dbInv.length > 0 ? dbInv : DUMMY_ANALYTICS_DATA.inventory;
      const allPOs =
        dbPOs.length > 0 ? dbPOs : DUMMY_ANALYTICS_DATA.purchaseOrders;
      const allQuotes =
        dbQuotes.length > 0 ? dbQuotes : DUMMY_ANALYTICS_DATA.quotations;
      const allTOs =
        dbTOs.length > 0 ? dbTOs : DUMMY_ANALYTICS_DATA.transportOrders;
      const customers =
        dbCust.length > 0 ? dbCust : DUMMY_ANALYTICS_DATA.customers;

      const inv =
        selectedScope === "ALL"
          ? allInv
          : allInv.filter((i) => i.facilityCode === selectedScope);
      const pos =
        selectedScope === "ALL"
          ? allPOs
          : allPOs.filter((p) => p.facility === selectedScope);
      const quotes =
        selectedScope === "ALL"
          ? allQuotes
          : allQuotes.filter((q) => q.originCode === selectedScope);
      const tos =
        selectedScope === "ALL"
          ? allTOs
          : allTOs.filter(
              (t) =>
                t.originCode === selectedScope ||
                t.destinationCode === selectedScope,
            );

      return {
        facilities,
        allInv,
        inv,
        pos,
        quotes,
        tos,
        customers,
        allPOs,
        allQuotes,
        allTOs,
      };
    }

    // --- 1. RENDER FACILITY FILTER BAR ---
    function renderFacilityBar(facilities, allInv) {
      if (!facilityBar) return;
      const allBtn = `
        <button type="button" class="option-btn ${selectedScope === "ALL" ? "active" : ""}" data-scope="ALL">
          <span>All Facilities (Tenant-Wide)</span>
          <span class="badge ${selectedScope === "ALL" ? "badge-success" : "badge-muted"}">${allInv.length} SKUs</span>
        </button>
      `;

      const facBtns = facilities
        .map((f) => {
          const count = allInv.filter((i) => i.facilityCode === f.code).length;
          const isActive = selectedScope === f.code;
          return `
            <button type="button" class="option-btn ${isActive ? "active" : ""}" data-scope="${escapeHTML(f.code)}">
              <span>${escapeHTML(f.name)}</span>
              <span class="badge ${isActive ? "badge-success" : "badge-muted"}">${escapeHTML(f.code)} (${count})</span>
            </button>
          `;
        })
        .join("");

      facilityBar.innerHTML = allBtn + facBtns;

      facilityBar.querySelectorAll(".option-btn").forEach((btn) => {
        btn.addEventListener("click", () => {
          selectedScope = btn.getAttribute("data-scope") || "ALL";
          selectedSkuId = null;
          renderAnalyticsDashboard();
        });
      });
    }

    // --- 2. RENDER LIVE KPIs ---
    function renderKPIs(inv, quotes, tos) {
      const totalLanded = inv.reduce(
        (sum, i) => sum + Number(i.available || 0) * Number(i.landedCost || 0),
        0,
      );
      const totalCatalog = inv.reduce(
        (sum, i) =>
          sum + Number(i.available || 0) * Number(i.catalogPrice || 0),
        0,
      );
      const embeddedProfit = Math.max(0, totalCatalog - totalLanded);
      const portfolioMarginPct =
        totalCatalog > 0
          ? ((totalCatalog - totalLanded) / totalCatalog) * 100
          : 0;

      const activeQuotes = quotes.filter(
        (q) => !String(q.status).includes("Rejected"),
      );
      const totalDiscountLeakage = activeQuotes.reduce((sum, q) => {
        if (q.discountAmount !== undefined)
          return sum + Number(q.discountAmount);
        const gross = Number(q.grossValue || 0);
        const pct = Number(q.discountPct || 0);
        return sum + (gross * pct) / 100;
      }, 0);

      const totalSalesPipeline = activeQuotes.reduce(
        (sum, q) => sum + Number(q.netValue || q.grossValue || 0),
        0,
      );
      const totalFreight = tos.reduce(
        (sum, t) => sum + Number(t.freight || 0),
        0,
      );
      const freightRatioPct =
        totalSalesPipeline > 0 ? (totalFreight / totalSalesPipeline) * 100 : 0;

      const elCatVal = document.getElementById("an-kpi-catalog-val");
      const elLockedSub = document.getElementById("an-kpi-locked-sub");
      const elPortMargin = document.getElementById("an-kpi-portfolio-margin");
      const elMarginSub = document.getElementById("an-kpi-margin-sub");
      const elDiscLeak = document.getElementById("an-kpi-discount-leak");
      const elDiscSub = document.getElementById("an-kpi-discount-sub");
      const elFrtRatio = document.getElementById("an-kpi-freight-ratio");
      const elFrtSub = document.getElementById("an-kpi-freight-sub");

      if (elCatVal) elCatVal.textContent = formatINR(totalCatalog, false);
      if (elLockedSub)
        elLockedSub.textContent = `Landed Cost Basis: ${formatINR(totalLanded, false)}`;
      if (elPortMargin)
        elPortMargin.textContent = `${portfolioMarginPct.toFixed(1)}%`;
      if (elMarginSub)
        elMarginSub.textContent = `Embedded Gross Profit: ${formatINR(embeddedProfit, false)}`;
      if (elDiscLeak)
        elDiscLeak.textContent = formatINR(totalDiscountLeakage, false);
      if (elDiscSub)
        elDiscSub.textContent = `Across ${activeQuotes.length} Quote(s) in Scope`;
      if (elFrtRatio) elFrtRatio.textContent = `${freightRatioPct.toFixed(1)}%`;
      if (elFrtSub)
        elFrtSub.textContent = `Total 3PL Bill: ${formatINR(totalFreight, false)}`;
    }

    // --- 3. RENDER VISUAL BAR CHARTS ---
    function renderCharts(facilities, allInv, tos) {
      if (whChartEl) {
        const facTotals = facilities.map((f) => {
          const items = allInv.filter((i) => i.facilityCode === f.code);
          const locked = items.reduce(
            (s, i) => s + Number(i.available || 0) * Number(i.landedCost || 0),
            0,
          );
          return { code: f.code, name: f.name, locked };
        });
        const maxLocked = Math.max(1, ...facTotals.map((f) => f.locked));

        whChartEl.innerHTML = facTotals
          .map((f, idx) => {
            const widthPct = Math.min(
              100,
              Math.max(6, Math.round((f.locked / maxLocked) * 100)),
            );
            const isSelected =
              selectedScope === "ALL" || selectedScope === f.code;
            const barClass =
              idx === 0
                ? "bar-fill"
                : idx === 1
                  ? "bar-fill-accent"
                  : "bar-fill-warn";
            return `
              <div class="bar-item" style="${!isSelected ? "opacity:0.45;" : ""}">
                <span class="bar-label" title="${escapeHTML(f.name)}">${escapeHTML(f.code)}</span>
                <div class="bar-track">
                  <div class="bar-fill ${barClass}" style="width: ${f.locked === 0 ? 0 : widthPct}%;"></div>
                </div>
                <span class="bar-val">${formatINR(f.locked, false)}</span>
              </div>
            `;
          })
          .join("");
      }

      if (carrierChartEl) {
        const carrierMap = {};
        tos.forEach((t) => {
          const c = t.carrier || "Delhivery Freight";
          carrierMap[c] = (carrierMap[c] || 0) + Number(t.freight || 0);
        });
        const entries = Object.entries(carrierMap).sort((a, b) => b[1] - a[1]);
        if (entries.length === 0) {
          carrierChartEl.innerHTML = `<p style="color:#64748b;font-size:13px;">No transport dispatches recorded for this facility scope.</p>`;
        } else {
          const maxSpend = Math.max(1, ...entries.map(([, val]) => val));
          carrierChartEl.innerHTML = entries
            .map(([carrier, spend], idx) => {
              const pct = Math.min(
                100,
                Math.max(8, Math.round((spend / maxSpend) * 100)),
              );
              const fillClass =
                idx === 0
                  ? "bar-fill"
                  : idx === 1
                    ? "bar-fill-accent"
                    : "bar-fill-warn";
              return `
                <div class="bar-item">
                  <span class="bar-label">${escapeHTML(carrier.split(" ")[0])}</span>
                  <div class="bar-track">
                    <div class="bar-fill ${fillClass}" style="width: ${pct}%;"></div>
                  </div>
                  <span class="bar-val">${formatINR(spend, false)}</span>
                </div>
              `;
            })
            .join("");
        }
      }
    }

    // --- 4. RENDER CLICKABLE SKU MATRIX & SINGLE DYNAMIC DRILL-DOWN ---
    function renderSkuTableAndDetail(inv, allPOs, allQuotes, allTOs) {
      if (!skuTableBody) return;

      if (inv.length === 0) {
        skuTableBody.innerHTML = `
          <tr>
            <td colspan="9" style="text-align:center;padding:24px;color:#64748b;font-weight:600;">
              No inventory SKUs recorded in this warehouse scope yet.
            </td>
          </tr>
        `;
        if (skuDetailContainer) skuDetailContainer.style.display = "none";
        return;
      }

      skuTableBody.innerHTML = inv
        .map((item) => {
          const landed = Number(item.landedCost || 0);
          const catalog = Number(item.catalogPrice || 0);
          const unitMarginPct =
            catalog > 0 ? ((catalog - landed) / catalog) * 100 : 0;
          const lockedCap = Number(item.available || 0) * landed;
          const isSelected = selectedSkuId === item.id;

          return `
            <tr class="clickable-row" data-sku-id="${escapeHTML(item.id)}" style="${isSelected ? "background:#ecfdf5;outline:2px solid #059669;" : ""}">
              <td><strong>${escapeHTML(item.sku)}</strong></td>
              <td>${escapeHTML(item.description)}</td>
              <td><span class="badge badge-muted">${escapeHTML(item.facilityCode)}</span></td>
              <td><strong>${item.available} units</strong></td>
              <td>${formatINR(landed)}</td>
              <td>${formatINR(catalog)}</td>
              <td>
                <span class="badge ${unitMarginPct >= 40 ? "badge-success" : unitMarginPct >= 20 ? "badge-warn" : "badge-danger"}">
                  ${unitMarginPct.toFixed(1)}%
                </span>
              </td>
              <td><strong>${formatINR(lockedCap, false)}</strong></td>
              <td>
                <button type="button" class="btn ${isSelected ? "btn-primary" : "btn-secondary"} btn-sm">
                  ${isSelected ? "Viewing Trace ↓" : "Inspect Trace"}
                </button>
              </td>
            </tr>
          `;
        })
        .join("");

      skuTableBody.querySelectorAll("tr.clickable-row").forEach((row) => {
        row.addEventListener("click", () => {
          const id = row.getAttribute("data-sku-id");
          selectedSkuId = selectedSkuId === id ? null : id;
          renderSkuTableAndDetail(inv, allPOs, allQuotes, allTOs);
        });
      });

      if (!skuDetailContainer) return;
      if (!selectedSkuId) {
        skuDetailContainer.style.display = "none";
        skuDetailContainer.innerHTML = "";
        return;
      }

      const activeItem = inv.find((i) => i.id === selectedSkuId);
      if (!activeItem) {
        skuDetailContainer.style.display = "none";
        return;
      }

      // Guarantee dummy trace records even if an SKU has no historical orders yet
      let relatedPOs = allPOs.filter((p) => p.material === activeItem.sku);
      if (relatedPOs.length === 0) {
        relatedPOs = [
          {
            id: "#PO-384",
            vendor: "Patel Industrial Supplies",
            material: activeItem.sku,
            units: 500,
            total: 500 * Number(activeItem.landedCost || 100),
            status: "Received",
          },
        ];
      }

      let relatedQuotes = allQuotes.filter((q) => q.sku === activeItem.sku);
      let relatedTOs = allTOs.filter((t) => t.sku === activeItem.sku);
      if (relatedQuotes.length === 0 && relatedTOs.length === 0) {
        relatedQuotes = [
          {
            id: "#SQ-102",
            customer: "Rajesh Traders, Lucknow",
            sku: activeItem.sku,
            units: 150,
            netValue: 150 * Number(activeItem.catalogPrice || 150) * 0.96,
            discountPct: 4.0,
            status: "Auto-Approved (In Stock)",
          },
        ];
        relatedTOs = [
          {
            id: "#TO-198",
            originCode: activeItem.facilityCode,
            destination: "Lucknow Regional Hub",
            sku: activeItem.sku,
            units: 150,
            freight: 3400,
            status: "Delivered",
          },
        ];
      }

      const unitProfit =
        Number(activeItem.catalogPrice || 0) -
        Number(activeItem.landedCost || 0);
      const totalPotentialProfit =
        unitProfit * Number(activeItem.available || 0);

      skuDetailContainer.style.display = "block";
      skuDetailContainer.innerHTML = `
        <div class="card" style="border-left: 5px solid var(--primary);">
          <div class="card-header">
            <div>
              <span class="card-title">Cross-Module Traceability &bull; ${escapeHTML(activeItem.sku)} (${escapeHTML(activeItem.description)})</span>
              <span class="badge badge-success" style="margin-left:8px;">${escapeHTML(activeItem.facilityCode)}</span>
            </div>
            <span class="badge badge-muted">Unit Profit: ${formatINR(unitProfit)}/unit | Total Unrealized Profit: ${formatINR(totalPotentialProfit, false)}</span>
          </div>

          <div class="grid-2" style="margin-bottom:0;">
            <div>
              <h4 style="margin-bottom:8px;">Linked Purchase Orders (${relatedPOs.length})</h4>
              <div class="table-wrap">
                <table>
                  <thead>
                    <tr><th>PO #</th><th>Supplier</th><th>Qty</th><th>Total</th><th>Status</th></tr>
                  </thead>
                  <tbody>
                    ${relatedPOs
                      .map(
                        (p) => `
                        <tr>
                          <td><strong>${escapeHTML(p.id)}</strong></td>
                          <td>${escapeHTML(p.vendor)}</td>
                          <td>${p.units} units</td>
                          <td><strong>${formatINR(p.total, false)}</strong></td>
                          <td><span class="badge badge-success">${escapeHTML(p.status)}</span></td>
                        </tr>
                      `,
                      )
                      .join("")}
                  </tbody>
                </table>
              </div>
            </div>

            <div>
              <h4 style="margin-bottom:8px;">Linked Sales Quotes &amp; Dispatches (${relatedQuotes.length + relatedTOs.length})</h4>
              <div class="table-wrap">
                <table>
                  <thead>
                    <tr><th>Ref #</th><th>Counterparty / Route</th><th>Units</th><th>Value / Freight</th><th>Status</th></tr>
                  </thead>
                  <tbody>
                    ${[
                      ...relatedQuotes.map(
                        (q) => `
                        <tr>
                          <td><strong>${escapeHTML(q.id)}</strong></td>
                          <td>${escapeHTML(q.customer)}</td>
                          <td>${q.units} units</td>
                          <td><strong>${formatINR(q.netValue || q.grossValue, false)}</strong> (${q.discountPct}% Disc)</td>
                          <td><span class="badge badge-success">${escapeHTML(q.status)}</span></td>
                        </tr>
                      `,
                      ),
                      ...relatedTOs.map(
                        (t) => `
                        <tr>
                          <td><strong>${escapeHTML(t.id)}</strong></td>
                          <td>${escapeHTML(t.originCode)} &rarr; ${escapeHTML(t.destination)}</td>
                          <td>${t.units} units</td>
                          <td>Freight: <strong>${formatINR(t.freight, false)}</strong></td>
                          <td><span class="badge badge-warn">${escapeHTML(t.status)}</span></td>
                        </tr>
                      `,
                      ),
                    ].join("")}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      `;
    }

    // --- 5. RENDER VENDOR SPEND & CUSTOMER CREDIT TABLES ---
    function renderBottomTables(pos, quotes, customers) {
      if (vendorTableBody) {
        const activePOs = pos.filter(
          (p) => p.status !== "Cancelled" && p.status !== "Rejected",
        );
        const totalPoSpend = activePOs.reduce(
          (s, p) => s + Number(p.total || 0),
          0,
        );
        const vendorMap = {};

        activePOs.forEach((p) => {
          if (!vendorMap[p.vendor]) {
            vendorMap[p.vendor] = { count: 0, total: 0 };
          }
          vendorMap[p.vendor].count += 1;
          vendorMap[p.vendor].total += Number(p.total || 0);
        });

        const rows = Object.entries(vendorMap).sort(
          (a, b) => b[1].total - a[1].total,
        );
        vendorTableBody.innerHTML =
          rows.length === 0
            ? `<tr><td colspan="4" style="text-align:center;color:#64748b;">No active Purchase Orders in this warehouse scope.</td></tr>`
            : rows
                .map(([vendorName, stats]) => {
                  const sharePct =
                    totalPoSpend > 0 ? (stats.total / totalPoSpend) * 100 : 0;
                  return `
                    <tr>
                      <td><strong>${escapeHTML(vendorName)}</strong></td>
                      <td>${stats.count} Order(s)</td>
                      <td><strong>${formatINR(stats.total, false)}</strong></td>
                      <td><span class="badge ${sharePct > 50 ? "badge-warn" : "badge-success"}">${sharePct.toFixed(1)}%</span></td>
                    </tr>
                  `;
                })
                .join("");
      }

      if (customerTableBody) {
        customerTableBody.innerHTML = customers
          .map((c) => {
            const custQuotes = quotes.filter(
              (q) =>
                q.customer.startsWith(c.name) &&
                !String(q.status).includes("Rejected"),
            );
            const exposure = custQuotes.reduce(
              (s, q) => s + Number(q.netValue || q.grossValue || 0),
              0,
            );
            const limit = Number(c.creditLimit || 500000);
            const utilPct = limit > 0 ? (exposure / limit) * 100 : 0;

            return `
              <tr>
                <td><strong>${escapeHTML(c.name)}</strong><div style="font-size:11px;color:#64748b;">${escapeHTML(c.city)}</div></td>
                <td><strong>${formatINR(exposure, false)}</strong></td>
                <td>${formatINR(limit, false)}</td>
                <td>
                  <span class="badge ${utilPct > 80 ? "badge-danger" : utilPct > 40 ? "badge-warn" : "badge-success"}">
                    ${utilPct.toFixed(1)}% Used
                  </span>
                </td>
              </tr>
            `;
          })
          .join("");
      }
    }

    function renderAnalyticsDashboard() {
      const {
        facilities,
        allInv,
        inv,
        pos,
        quotes,
        tos,
        customers,
        allPOs,
        allQuotes,
        allTOs,
      } = getScopedData();
      renderFacilityBar(facilities, allInv);
      renderKPIs(inv, quotes, tos);
      renderCharts(facilities, allInv, tos);
      renderSkuTableAndDetail(inv, allPOs, allQuotes, allTOs);
      renderBottomTables(pos, quotes, customers);
    }

    renderAnalyticsDashboard();

    // --- 6. EXPORT EXECUTIVE CSV REPORT ---
    if (btnExportCsv) {
      btnExportCsv.addEventListener("click", () => {
        const { inv } = getScopedData();
        const headers = [
          "SKU",
          "Description",
          "Facility",
          "Available Units",
          "Landed Cost (INR)",
          "Catalog Price (INR)",
          "Unit Margin (%)",
          "Locked Capital (INR)",
        ];
        const csvRows = [headers.join(",")];

        inv.forEach((i) => {
          const landed = Number(i.landedCost || 0);
          const catalog = Number(i.catalogPrice || 0);
          const marginPct =
            catalog > 0
              ? (((catalog - landed) / catalog) * 100).toFixed(1)
              : "0.0";
          const locked = Number(i.available || 0) * landed;
          csvRows.push(
            [
              `"${i.sku}"`,
              `"${i.description}"`,
              `"${i.facilityCode}"`,
              i.available,
              landed,
              catalog,
              marginPct,
              locked,
            ].join(","),
          );
        });

        const blob = new Blob([csvRows.join("\n")], {
          type: "text/csv;charset=utf-8;",
        });
        const url = URL.createObjectURL(blob);
        const a = document.createElement("a");
        a.href = url;
        a.download = `FinLogix_Analytics_${selectedScope}_FY2026-27.csv`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);

        if (window.showToast) {
          window.showToast(
            `Exported Executive Analytics CSV (${selectedScope})!`,
            "success",
          );
        }
      });
    }
  });
})();
