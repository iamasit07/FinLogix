/**
 * FinLogix — Executive Analytics & Cross-Module Intelligence Controller
 * Module: analytics.js
 *
 * Single-warehouse sports shop architecture for Victory Sports Emporium.
 * Computes live metrics from db.js matching seed_data.json v2.0.0 schema truth.
 */
(function () {
  "use strict";

  if (window.FinLogixAnalyticsLoaded) return;
  window.FinLogixAnalyticsLoaded = true;

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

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

    const skuTableBody = document.querySelector("#analytics-sku-table tbody");
    const skuDetailContainer = document.getElementById("analytics-sku-detail");
    const vendorRelTableBody = document.querySelector(
      "#analytics-vendor-reliability-table tbody",
    );
    const vendorSpendTableBody = document.querySelector(
      "#analytics-vendor-table tbody",
    );
    const customerTableBody = document.querySelector(
      "#analytics-customer-table tbody",
    );
    const vendorChartEl = document.getElementById("chart-vendor-reliability");
    const catChartEl = document.getElementById("chart-category-capital");
    const btnExportCsv = document.getElementById("btn-export-analytics");

    let selectedProductId = null;

    // --- 1. RENDER LIVE RESILIENCE KPIs ---
    function renderKPIs(products, salesOrders, vendors) {
      const totalLanded = products.reduce(
        (sum, p) => sum + Number(p.availableQty || 0) * Number(p.landedCost || 0),
        0,
      );
      const totalCatalog = products.reduce(
        (sum, p) => sum + Number(p.availableQty || 0) * Number(p.sellingPrice || 0),
        0,
      );
      const embeddedProfit = Math.max(0, totalCatalog - totalLanded);
      const portfolioMarginPct =
        totalCatalog > 0
          ? ((totalCatalog - totalLanded) / totalCatalog) * 100
          : 0;

      const activeSales = salesOrders.filter(
        (s) => s.status !== "CANCELLED" && s.status !== "REJECTED",
      );
      const totalDiscountLeakage = activeSales.reduce(
        (sum, s) => sum + Number(s.discountAmount || 0),
        0,
      );

      const totalDamageLoss = vendors.reduce((sum, v) => {
        const sc = db.getVendorScorecard(v.vendorId);
        return sum + (sc ? Number(sc.totalDamageLoss || 0) : 0);
      }, 0);

      const elCatVal = document.getElementById("an-kpi-catalog-val");
      const elLockedSub = document.getElementById("an-kpi-locked-sub");
      const elPortMargin = document.getElementById("an-kpi-portfolio-margin");
      const elMarginSub = document.getElementById("an-kpi-margin-sub");
      const elDiscLeak = document.getElementById("an-kpi-discount-leak");
      const elDiscSub = document.getElementById("an-kpi-discount-sub");
      const elDamageLoss = document.getElementById("an-kpi-damage-loss");
      const elDamageSub = document.getElementById("an-kpi-damage-sub");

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
        elDiscSub.textContent = `Across ${activeSales.length} Commercial Orders`;
      if (elDamageLoss)
        elDamageLoss.textContent = formatINR(totalDamageLoss, false);
      if (elDamageSub)
        elDamageSub.textContent = `Cumulative Transit & Defect Loss`;
    }

    // --- 2. RENDER CHARTS ---
    function renderCharts(vendors, products) {
      if (vendorChartEl) {
        const vendorScores = vendors.map((v) => {
          const sc = db.getVendorScorecard(v.vendorId);
          const legalName = v.legalName || v.vendorName || "Supplier";
          return {
            name: legalName.replace(" Co.", "").replace(" Ltd", "").replace(" Traders", ""),
            onTime: sc ? sc.onTimeRatePct : 0.0,
            defect: sc ? sc.defectRatePct : 0.0,
            status: sc ? sc.reliabilityStatus : "NEW_VENDOR",
            deliveredOrders: sc ? sc.deliveredOrders : 0,
          };
        });

        vendorChartEl.innerHTML = vendorScores
          .map((v) => {
            const isNew = v.deliveredOrders === 0 || v.status === "NEW_VENDOR";
            const isHighRisk = v.status === "HIGH_RISK";
            const widthPct = isNew ? 10 : Math.min(100, Math.max(15, Math.round(v.onTime)));
            const barClass = isNew ? "bar-fill-muted" : isHighRisk ? "bar-fill-warn" : "bar-fill";
            const valLabel = isNew
              ? "New Vendor (0 Orders)"
              : `${v.onTime.toFixed(1)}% On-Time (${v.defect.toFixed(1)}% Defect)`;

            return `
              <div class="bar-item">
                <span class="bar-label" title="${escapeHTML(v.name)}">${escapeHTML(v.name)}</span>
                <div class="bar-track">
                  <div class="${barClass}" style="width: ${widthPct}%;"></div>
                </div>
                <span class="bar-val">${valLabel}</span>
              </div>
            `;
          })
          .join("");
      }

      if (catChartEl) {
        const catMap = {};
        products.forEach((p) => {
          const cat = p.sportCategory || p.category || "General";
          catMap[cat] =
            (catMap[cat] || 0) +
            Number(p.availableQty || 0) * Number(p.landedCost || 0);
        });

        const entries = Object.entries(catMap).sort((a, b) => b[1] - a[1]);
        const maxVal = Math.max(1, ...entries.map(([, val]) => val));
        const colors = ["bar-fill", "bar-fill-accent", "bar-fill-warn", "bar-fill"];

        catChartEl.innerHTML = entries
          .map(([category, value], idx) => {
            const pct = Math.min(
              100,
              Math.max(12, Math.round((value / maxVal) * 100)),
            );
            return `
              <div class="bar-item">
                <span class="bar-label">${escapeHTML(category)}</span>
                <div class="bar-track">
                  <div class="${colors[idx % colors.length]}" style="width: ${pct}%;"></div>
                </div>
                <span class="bar-val">${formatINR(value, false)}</span>
              </div>
            `;
          })
          .join("");
      }
    }

    // --- 3. RENDER VENDOR RELIABILITY LEADERBOARD ---
    function renderVendorReliabilityTable(vendors) {
      if (!vendorRelTableBody) return;

      const rows = vendors.map((v) => {
        const sc = db.getVendorScorecard(v.vendorId);
        const costMultiplier = sc && sc.defectRatePct < 100
          ? 1 / (1 - sc.defectRatePct / 100)
          : 1.0;
        return {
          vendor: v,
          scorecard: sc,
          costMultiplier,
        };
      });

      // Sort: RELIABLE first, NEW_VENDOR, HIGH_RISK last
      rows.sort((a, b) => {
        const rank = (status) => (status === "RELIABLE" ? 1 : status === "NEW_VENDOR" ? 2 : 3);
        const diff = rank(a.scorecard?.reliabilityStatus) - rank(b.scorecard?.reliabilityStatus);
        if (diff !== 0) return diff;
        return (b.scorecard?.onTimeRatePct || 0) - (a.scorecard?.onTimeRatePct || 0);
      });

      vendorRelTableBody.innerHTML = rows
        .map(({ vendor, scorecard, costMultiplier }) => {
          const isHighRisk = scorecard?.reliabilityStatus === "HIGH_RISK";
          const isNewVendor = scorecard?.reliabilityStatus === "NEW_VENDOR" || (scorecard?.deliveredOrders || 0) === 0;

          const statusBadge = isHighRisk
            ? '<span class="badge badge-danger">HIGH_RISK</span>'
            : isNewVendor
              ? '<span class="badge badge-muted">NEW_VENDOR</span>'
              : '<span class="badge badge-success">RELIABLE</span>';

          const onTimeDisplay = isNewVendor
            ? "—"
            : `<span class="badge ${scorecard && scorecard.onTimeRatePct >= 90 ? "badge-success" : "badge-warn"}">${scorecard.onTimeRatePct.toFixed(1)}%</span>`;

          const defectDisplay = isNewVendor
            ? "—"
            : `<span class="badge ${scorecard && scorecard.defectRatePct <= 5 ? "badge-success" : "badge-danger"}">${scorecard.defectRatePct.toFixed(1)}%</span>`;

          const costDisplay = isNewVendor
            ? '<span class="badge badge-muted">1.000x Baseline</span>'
            : `<span class="badge ${costMultiplier > 1.1 ? "badge-danger" : "badge-muted"}">${costMultiplier.toFixed(3)}x Usable Cost</span>`;

          return `
            <tr>
              <td>
                <strong>${escapeHTML(vendor.legalName || vendor.vendorName)}</strong>
                <div style="font-size:11px;color:#64748b;">${escapeHTML(vendor.contactPerson || "")} &bull; ${escapeHTML(vendor.phone || "")}</div>
              </td>
              <td><strong>${scorecard ? scorecard.deliveredOrders : 0} Orders</strong></td>
              <td>${onTimeDisplay}</td>
              <td>${defectDisplay}</td>
              <td><strong>${formatINR(scorecard ? scorecard.totalDamageLoss : 0, false)}</strong></td>
              <td>${costDisplay}</td>
              <td>${statusBadge}</td>
            </tr>
          `;
        })
        .join("");
    }

    // --- 4. RENDER SKU PROFITABILITY MATRIX & SINGLE DYNAMIC DRILL-DOWN ---
    function renderSkuTableAndDetail(products, purchaseOrders, goodsReceipts, salesOrders) {
      if (!skuTableBody) return;

      skuTableBody.innerHTML = products
        .map((p) => {
          const landed = Number(p.landedCost || 0);
          const selling = Number(p.sellingPrice || 0);
          const unitMarginPct =
            selling > 0 ? ((selling - landed) / selling) * 100 : 0;
          const lockedCap = Number(p.availableQty || 0) * landed;
          const isSelected = selectedProductId === p.productId;

          return `
            <tr class="clickable-row" data-product-id="${escapeHTML(p.productId)}" style="${isSelected ? "background:#ecfdf5;outline:2px solid #059669;" : ""}">
              <td><strong>${escapeHTML(p.skuCode || p.sku)}</strong></td>
              <td>${escapeHTML(p.productName)}</td>
              <td><span class="badge badge-muted">${escapeHTML(p.sportCategory || p.category)}</span></td>
              <td><strong>${p.availableQty} units</strong></td>
              <td>${formatINR(landed)}</td>
              <td>${formatINR(selling)}</td>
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
          const pid = row.getAttribute("data-product-id");
          selectedProductId = selectedProductId === pid ? null : pid;
          renderSkuTableAndDetail(products, purchaseOrders, goodsReceipts, salesOrders);
        });
      });

      if (!skuDetailContainer) return;
      if (!selectedProductId) {
        skuDetailContainer.style.display = "none";
        skuDetailContainer.innerHTML = "";
        return;
      }

      const activeProduct = products.find((p) => p.productId === selectedProductId);
      if (!activeProduct) {
        skuDetailContainer.style.display = "none";
        return;
      }

      // Filter linked Purchase Orders
      const relatedPOs = purchaseOrders.filter(
        (po) =>
          po.items &&
          po.items.some(
            (it) => it.productId === activeProduct.productId,
          ),
      );

      // Filter linked Goods Receipts
      const relatedPOIds = relatedPOs.map((po) => po.poId);
      const relatedGRNs = goodsReceipts.filter((grn) => relatedPOIds.includes(grn.poId));

      // Filter linked Sales Orders
      const relatedSOs = salesOrders.filter(
        (so) =>
          so.items &&
          so.items.some(
            (it) => it.productId === activeProduct.productId,
          ),
      );

      const unitProfit =
        Number(activeProduct.sellingPrice || 0) -
        Number(activeProduct.landedCost || 0);
      const totalPotentialProfit =
        unitProfit * Number(activeProduct.availableQty || 0);

      skuDetailContainer.style.display = "block";
      skuDetailContainer.innerHTML = `
        <div class="card" style="border-left: 5px solid #059669;">
          <div class="card-header">
            <div>
              <span class="card-title">Cross-Module SKU Traceability &bull; ${escapeHTML(activeProduct.skuCode || activeProduct.sku)} (${escapeHTML(activeProduct.productName)})</span>
              <span class="badge badge-success" style="margin-left:8px;">${escapeHTML(activeProduct.sportCategory || activeProduct.category)}</span>
            </div>
            <span class="badge badge-muted">Unit Margin: ${formatINR(unitProfit)}/unit | Unrealized Godown Profit: ${formatINR(totalPotentialProfit, false)}</span>
          </div>

          <div class="grid-2" style="margin-bottom:0;">
            <!-- Left: Linked Procurement & Inbound GRNs -->
            <div>
              <h4 style="margin-bottom:8px;">Procurement &amp; Goods Receipts (${relatedPOs.length} POs, ${relatedGRNs.length} GRNs)</h4>
              <div class="table-wrap">
                <table>
                  <thead>
                    <tr><th>Ref #</th><th>Vendor / Source</th><th>Qty</th><th>Damaged</th><th>Status</th></tr>
                  </thead>
                  <tbody>
                    ${relatedPOs.length > 0 ? relatedPOs.map((po) => {
                      const item = po.items.find((it) => it.productId === activeProduct.productId);
                      const vendor = db.getVendor(po.vendorId);
                      const vendorName = vendor ? vendor.legalName : (po.vendorName || "Supplier");
                      return `
                        <tr>
                          <td><strong>${escapeHTML(po.poNumber || po.poId)}</strong></td>
                          <td>${escapeHTML(vendorName)}</td>
                          <td>${item ? (item.orderedQty || item.quantity) : "—"} units</td>
                          <td>—</td>
                          <td><span class="badge badge-success">${escapeHTML(po.status)}</span></td>
                        </tr>
                      `;
                    }).join("") : `<tr><td colspan="5" style="text-align:center;color:#64748b;">No direct POs recorded.</td></tr>`}
                    ${relatedGRNs.map((grn) => `
                      <tr style="background:#fef2f2;">
                        <td><strong>${escapeHTML(grn.receiptRefNumber)}</strong></td>
                        <td>Goods Receipt (GRN)</td>
                        <td>${grn.items?.[0]?.receivedQty || 0} rcvd</td>
                        <td><strong style="color:#dc2626;">${grn.items?.[0]?.damagedQty || 0} dmg</strong></td>
                        <td><span class="badge badge-danger">${escapeHTML(grn.items?.[0]?.issueTag || "RECEIPT")}</span></td>
                      </tr>
                    `).join("")}
                  </tbody>
                </table>
              </div>
            </div>

            <!-- Right: Linked Sales Orders & Dispatches -->
            <div>
              <h4 style="margin-bottom:8px;">Commercial Sales &amp; Fulfillments (${relatedSOs.length} Orders)</h4>
              <div class="table-wrap">
                <table>
                  <thead>
                    <tr><th>SO #</th><th>Customer Account</th><th>Units</th><th>Delivery Mode</th><th>Status</th></tr>
                  </thead>
                  <tbody>
                    ${relatedSOs.length > 0 ? relatedSOs.map((so) => {
                      const item = so.items.find((it) => it.productId === activeProduct.productId);
                      const customer = db.getCustomer(so.customerId);
                      const customerName = customer ? customer.companyName : (so.customerName || "Customer");
                      return `
                        <tr>
                          <td><strong>${escapeHTML(so.orderNumber || so.orderId)}</strong></td>
                          <td>${escapeHTML(customerName)}</td>
                          <td>${item ? item.quantity : "—"} units</td>
                          <td>${so.deliveryMode === "LOCAL_DELIVERY" ? "Local Delivery" : "Shop Pickup"}</td>
                          <td><span class="badge badge-success">${escapeHTML(so.status)}</span></td>
                        </tr>
                      `;
                    }).join("") : `<tr><td colspan="5" style="text-align:center;color:#64748b;">No commercial sales orders yet.</td></tr>`}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      `;
    }

    // --- 5. RENDER VENDOR SPEND & CUSTOMER CREDIT TABLES ---
    function renderBottomTables(purchaseOrders, salesOrders, customers) {
      if (vendorSpendTableBody) {
        const activePOs = purchaseOrders.filter(
          (p) => p.status !== "CANCELLED" && p.status !== "REJECTED",
        );
        const totalPoSpend = activePOs.reduce(
          (s, p) => s + Number(p.totalAmount || 0),
          0,
        );
        const vendorMap = {};

        activePOs.forEach((p) => {
          const vendor = db.getVendor(p.vendorId);
          const vName = vendor ? vendor.legalName : (p.vendorName || "Supplier");
          if (!vendorMap[vName]) {
            vendorMap[vName] = { count: 0, total: 0 };
          }
          vendorMap[vName].count += 1;
          vendorMap[vName].total += Number(p.totalAmount || 0);
        });

        const rows = Object.entries(vendorMap).sort(
          (a, b) => b[1].total - a[1].total,
        );

        vendorSpendTableBody.innerHTML =
          rows.length === 0
            ? `<tr><td colspan="4" style="text-align:center;color:#64748b;">No active Purchase Orders.</td></tr>`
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
            const custSales = salesOrders.filter(
              (s) => s.customerId === c.customerId && s.status !== "CANCELLED",
            );
            const exposure = custSales.reduce(
              (sum, s) => sum + Number(s.netPayable || s.materialSubtotal || s.subtotal || 0),
              0,
            );
            const limit = Number(c.creditLimit || 0);
            const isWalkIn = c.customerType === "WALK_IN";
            const utilPct = !isWalkIn && limit > 0 ? (exposure / limit) * 100 : 0;

            return `
              <tr>
                <td>
                  <strong>${escapeHTML(c.companyName || c.customerName)}</strong>
                  <div style="font-size:11px;color:#64748b;">${escapeHTML(c.phone || c.email || "")}</div>
                </td>
                <td>
                  <span class="badge ${isWalkIn ? "badge-muted" : "badge-primary"}">
                    ${isWalkIn ? "Walk-In Cash" : "B2B Registered"}
                  </span>
                </td>
                <td><strong>${formatINR(exposure, false)}</strong></td>
                <td>${isWalkIn ? "N/A (Cash)" : formatINR(limit, false)}</td>
                <td>
                  ${isWalkIn ? '<span class="badge badge-success">Cash Settlement</span>' : `
                    <span class="badge ${utilPct > 80 ? "badge-danger" : utilPct > 50 ? "badge-warn" : "badge-success"}">
                      ${utilPct.toFixed(1)}% Used
                    </span>
                  `}
                </td>
              </tr>
            `;
          })
          .join("");
      }
    }

    function renderAnalyticsDashboard() {
      const products = db.getProducts();
      const vendors = db.getVendors();
      const purchaseOrders = db.getOrders();
      const goodsReceipts = db.getGoodsReceipts();
      const salesOrders = db.getSalesOrders();
      const customers = db.getCustomers();

      renderKPIs(products, salesOrders, vendors);
      renderCharts(vendors, products);
      renderVendorReliabilityTable(vendors);
      renderSkuTableAndDetail(products, purchaseOrders, goodsReceipts, salesOrders);
      renderBottomTables(purchaseOrders, salesOrders, customers);
    }

    renderAnalyticsDashboard();

    // --- 6. EXPORT EXECUTIVE CSV REPORT ---
    if (btnExportCsv) {
      btnExportCsv.addEventListener("click", () => {
        const products = db.getProducts();
        const headers = [
          "SKU",
          "Product Description",
          "Sport Category",
          "Available Units",
          "Landed Cost (INR)",
          "Catalog Price (INR)",
          "Unit Margin (%)",
          "Locked Capital (INR)",
        ];
        const csvRows = [headers.join(",")];

        products.forEach((p) => {
          const landed = Number(p.landedCost || 0);
          const selling = Number(p.sellingPrice || 0);
          const marginPct =
            selling > 0
              ? (((selling - landed) / selling) * 100).toFixed(1)
              : "0.0";
          const locked = Number(p.availableQty || 0) * landed;
          csvRows.push(
            [
              `"${p.skuCode || p.sku}"`,
              `"${p.productName}"`,
              `"${p.sportCategory || p.category}"`,
              p.availableQty,
              landed,
              selling,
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
        a.download = `FinLogix_Executive_Analytics_VictorySports_FY2026-27.csv`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);

        if (window.showToast) {
          window.showToast(
            "Exported Executive Analytics CSV for Victory Sports Emporium!",
            "success",
          );
        }
      });
    }
  });
})();