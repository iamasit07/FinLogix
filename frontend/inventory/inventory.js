/**
 * FinLogix — Inventory & Single Godown Shortfall Controller
 * Module: inventory.js
 *
 * Responsibilities:
 * 1. Single Shop Stock Ledger for Victory Sports Emporium (#dynamic-warehouse-table)
 * 2. Landed Cost Confidentiality (Masked for Sales Officer)
 * 3. Stock Shortfall Identification (Low Stock & Safety Buffer Breaches)
 * 4. Quality-Adjusted Vendor Comparison (Effective Cost per Usable Unit: Quoted / (1 - Defect%))
 * 5. 1-Click Purchase Order Generation & Redirect to Procurement
 * 6. Inventory Dashboard KPI Rendering
 */
(function () {
  "use strict";

  if (window.FinLogixInventoryLoaded) return;
  window.FinLogixInventoryLoaded = true;

  document.addEventListener("DOMContentLoaded", function () {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();
    const isSalesOfficer =
      currentUser &&
      currentUser.level > 2 &&
      currentUser.roleCodes &&
      currentUser.roleCodes.includes("ROLE_SALES_OFFICER");

    // ───────────────────────────────────────────────────────────────────────
    // 1. INVENTORY INDEX OVERVIEW (KPIs)
    // ───────────────────────────────────────────────────────────────────────
    const kpiTotalSkus = document.getElementById("kpi-total-skus");
    const kpiStockValue = document.getElementById("kpi-stock-value");
    const kpiLowStock = document.getElementById("kpi-low-stock");
    const kpiShortfalls = document.getElementById("kpi-shortfalls");

    if (kpiTotalSkus && kpiStockValue && kpiLowStock && kpiShortfalls) {
      const products = db.getProducts();
      const shortfalls = db.getShortfalls();
      const criticalCount = products.filter(function (p) {
        return p.isActive && p.availableQty <= p.safetyBuffer;
      }).length;

      const totalVal = products.reduce(function (sum, p) {
        return sum + (Number(p.availableQty) || 0) * (Number(p.landedCost) || 0);
      }, 0);

      kpiTotalSkus.textContent = products.length + " SKUs";
      kpiStockValue.textContent = db.formatINR(totalVal);
      kpiLowStock.textContent = shortfalls.length + " Items";
      kpiShortfalls.textContent = criticalCount + " Critical";
    }

    // ───────────────────────────────────────────────────────────────────────
    // 2. SHOP STOCK LEDGER (warehouse.html)
    // ───────────────────────────────────────────────────────────────────────
    const whTableBody = document.querySelector("#dynamic-warehouse-table tbody");
    const infoTotalUnits = document.getElementById("info-total-units");
    const infoBufferCompliance = document.getElementById("info-buffer-compliance");

    function renderStockLedger() {
      if (!whTableBody) return;
      const products = db.getProducts();

      const totalUnits = products.reduce(function (sum, p) {
        return sum + (Number(p.availableQty) || 0);
      }, 0);
      const lowCount = products.filter(function (p) {
        return p.availableQty < p.reorderPoint;
      }).length;

      if (infoTotalUnits) {
        infoTotalUnits.value = `${totalUnits} Units across ${products.length} Sports SKUs`;
      }
      if (infoBufferCompliance) {
        if (lowCount === 0) {
          infoBufferCompliance.value = "100% Buffer Compliance (0 Deficits)";
          infoBufferCompliance.style.color = "#059669";
        } else {
          infoBufferCompliance.value = `${lowCount} SKU(s) Below Reorder Point`;
          infoBufferCompliance.style.color = "#d97706";
        }
      }

      if (products.length === 0) {
        whTableBody.innerHTML = `
          <tr>
            <td colspan="12" style="text-align:center;padding:28px;color:#64748b;font-weight:600;">
              No inventory products recorded for Victory Sports Emporium.
            </td>
          </tr>
        `;
        return;
      }

      whTableBody.innerHTML = products
        .map(function (p) {
          const isCritical = p.availableQty <= p.safetyBuffer;
          const isLow = !isCritical && p.availableQty < p.reorderPoint;
          const rowBg = isCritical
            ? "background:#fff1f2;"
            : isLow
              ? "background:#fffbeb;"
              : "";

          let healthBadge = '<span class="badge badge-success">Healthy Stock</span>';
          if (isCritical) {
            healthBadge = '<span class="badge badge-danger">Critical Shortfall</span>';
          } else if (isLow) {
            healthBadge = '<span class="badge badge-warn">Low Stock</span>';
          }

          const actionHtml =
            isCritical || isLow
              ? `<a href="shortfall.html?productId=${encodeURIComponent(p.productId)}" class="btn btn-primary btn-sm">Resolve Shortfall &rarr;</a>`
              : '<span class="badge badge-muted">Healthy</span>';

          const landedCostDisplay = isSalesOfficer
            ? '<span style="color:#94a3b8;font-style:italic;">Masked (L1/L2)</span>'
            : db.formatINR(p.landedCost);

          return `
            <tr style="${rowBg}">
              <td><strong>${window.escapeHTML(p.skuCode)}</strong></td>
              <td>${window.escapeHTML(p.productName)}</td>
              <td>${window.escapeHTML(p.brand || "Victory")}</td>
              <td>${window.escapeHTML(p.sportCategory || "General")}</td>
              <td>${window.escapeHTML(p.sizeSpec || "Standard")}</td>
              <td><strong style="color:${isCritical ? "#be123c" : isLow ? "#b45309" : "#059669"};">${p.availableQty} ${window.escapeHTML(p.unitOfMeasure || "units")}</strong></td>
              <td>${p.safetyBuffer}</td>
              <td>${p.reorderPoint}</td>
              <td>${landedCostDisplay}</td>
              <td>${db.formatINR(p.sellingPrice)}</td>
              <td>${healthBadge}</td>
              <td>${actionHtml}</td>
            </tr>
          `;
        })
        .join("");
    }

    if (whTableBody) {
      renderStockLedger();
    }

    // ───────────────────────────────────────────────────────────────────────
    // 3. STOCK SHORTFALLS & VENDOR COMPARISON (shortfall.html)
    // ───────────────────────────────────────────────────────────────────────
    const shortfallTableBody = document.querySelector("#shortfall-table tbody");
    const shortfallDetailContainer = document.getElementById("shortfall-detail-container");
    const shortfallCountBadge = document.getElementById("shortfall-count-badge");

    let selectedProductId = null;

    // Check query params for initial auto-selection
    const urlParams = new URLSearchParams(window.location.search);
    const paramProductId = urlParams.get("productId");
    const paramSku = urlParams.get("sku");

    if (paramProductId) {
      selectedProductId = paramProductId;
    } else if (paramSku) {
      const p = db.getProducts().find(function (item) {
        return item.skuCode === paramSku;
      });
      if (p) selectedProductId = p.productId;
    }

    function renderShortfallPage() {
      if (!shortfallTableBody || !shortfallDetailContainer) return;
      const shortfalls = db.getShortfalls();

      if (shortfallCountBadge) {
        shortfallCountBadge.textContent =
          shortfalls.length > 0
            ? `${shortfalls.length} Low-Stock SKU${shortfalls.length > 1 ? "s" : ""} • Click to Compare`
            : "All Stock Levels Healthy";
      }

      if (shortfalls.length === 0) {
        shortfallTableBody.innerHTML = `
          <tr>
            <td colspan="9" style="text-align:center;padding:28px;color:#059669;font-weight:600;">
              ✓ All inventory items are currently at or above their reorder points. No active stock shortfalls!
            </td>
          </tr>
        `;
        shortfallDetailContainer.style.display = "none";
        return;
      }

      // Keep selected shortfall valid or null (starts collapsed)
      if (selectedProductId) {
        const found = shortfalls.some(function (item) {
          return item.productId === selectedProductId;
        });
        if (!found) {
          selectedProductId = null;
        }
      }

      shortfallTableBody.innerHTML = shortfalls
        .map(function (item) {
          const deficit = Math.max(0, item.reorderPoint - item.availableQty);
          const isCritical = item.availableQty <= item.safetyBuffer;
          const isSelected = selectedProductId === item.productId;

          const statusBadge = isCritical
            ? '<span class="badge badge-danger">Critical Buffer Breach</span>'
            : '<span class="badge badge-warn">Below Reorder Point</span>';

          return `
            <tr class="clickable-row" data-product-id="${window.escapeHTML(item.productId)}" style="${isSelected ? "background:#ecfdf5;outline:2px solid #059669;" : ""}">
              <td><strong>${window.escapeHTML(item.skuCode)}</strong></td>
              <td>${window.escapeHTML(item.productName)}</td>
              <td>${window.escapeHTML(item.brand || "")} &bull; ${window.escapeHTML(item.sportCategory || "")}</td>
              <td><strong style="color:${isCritical ? "#be123c" : "#b45309"};">${item.availableQty} ${window.escapeHTML(item.unitOfMeasure || "units")}</strong></td>
              <td>${item.safetyBuffer}</td>
              <td>${item.reorderPoint}</td>
              <td><strong style="color:#be123c;">-${deficit} ${window.escapeHTML(item.unitOfMeasure || "units")}</strong></td>
              <td>${statusBadge}</td>
              <td>
                <button type="button" class="btn ${isSelected ? "btn-primary" : "btn-secondary"} btn-sm">
                  ${isSelected ? "Comparing Below ↓" : "Compare Vendors"}
                </button>
              </td>
            </tr>
          `;
        })
        .join("");

      // Attach row click listeners
      shortfallTableBody.querySelectorAll("tr.clickable-row").forEach(function (row) {
        row.addEventListener("click", function () {
          const pid = row.getAttribute("data-product-id");
          selectedProductId = selectedProductId === pid ? null : pid;
          renderShortfallPage();
        });
      });

      // Render Vendor Comparison Card
      if (!selectedProductId) {
        shortfallDetailContainer.style.display = "none";
        shortfallDetailContainer.innerHTML = "";
        return;
      }

      const activeProduct = db.getProduct(selectedProductId);
      if (!activeProduct) {
        shortfallDetailContainer.style.display = "none";
        return;
      }

      const deficitUnits = Math.max(
        activeProduct.reorderPoint - activeProduct.availableQty,
        activeProduct.safetyBuffer,
      );

      const comparisons = db.getVendorComparisonForProduct(activeProduct.productId);

      // Check if Apex and Metro are in the comparisons for the highlighted insight
      const apexComparison = comparisons.find(function (c) {
        return c.legalName.includes("Apex");
      });
      const metroComparison = comparisons.find(function (c) {
        return c.legalName.includes("Metro");
      });

      let insightBannerHtml = "";
      if (apexComparison && metroComparison) {
        const diff = (metroComparison.effectiveUnitCost - apexComparison.effectiveUnitCost).toFixed(2);
        insightBannerHtml = `
          <div class="alert-box alert-warn" style="margin-bottom:16px;background:#fefce8;border:1px solid #fef08a;">
            <div style="display:flex;align-items:center;gap:8px;margin-bottom:6px;">
              <strong style="color:#854d0e;font-size:15px;">💡 Quality-Adjusted Unit Economics &bull; Why Face Value is Deceptive</strong>
              <span class="badge badge-success">Decision Support</span>
            </div>
            <p style="margin:0;color:#713f12;line-height:1.5;font-size:13.5px;">
              <strong>Metro Cheap Sports Traders</strong> quotes a cheaper face value price of <strong>${db.formatINR(metroComparison.quotedUnitPrice)}</strong>,
              but their <strong>${metroComparison.defectRatePct.toFixed(1)}% historical defect rate</strong> elevates true cost to
              <strong style="color:#be123c;">${db.formatINR(metroComparison.effectiveUnitCost)}</strong> per usable unit.
              Meanwhile, <strong>Apex Sporting Goods Co.</strong> quotes <strong>${db.formatINR(apexComparison.quotedUnitPrice)}</strong> with a
              <strong>${apexComparison.defectRatePct.toFixed(1)}% defect rate</strong> and <strong>100% on-time record</strong>, yielding an effective unit cost of
              <strong style="color:#059669;">${db.formatINR(apexComparison.effectiveUnitCost)}</strong> — saving <strong>₹${diff}</strong> per usable unit while eliminating stockout delays.
            </p>
          </div>
        `;
      }

      const vendorRowsHtml = comparisons
        .map(function (v) {
          const isRec = Boolean(v.isRecommended);
          const isRisky = v.reliabilityStatus === "HIGH_RISK";
          const totalOrderVal = v.quotedUnitPrice * deficitUnits;

          let badgeHtml = '<span class="badge badge-success">RELIABLE</span>';
          if (isRisky) {
            badgeHtml = '<span class="badge badge-danger">HIGH_RISK</span>';
          } else if (v.reliabilityStatus === "NEW_VENDOR") {
            badgeHtml = '<span class="badge badge-muted">NEW_VENDOR</span>';
          }

          return `
            <tr style="${isRec ? "background:#f0fdf4;border-left:4px solid #059669;" : isRisky ? "background:#fff1f2;" : ""}">
              <td>
                <div style="font-weight:700;color:var(--text-main);">${window.escapeHTML(v.legalName)}</div>
                ${isRec ? '<span class="badge badge-success" style="margin-top:3px;font-size:10px;">★ Recommended &bull; Lowest Effective Cost</span>' : ""}
                ${isRisky ? '<span class="badge badge-danger" style="margin-top:3px;font-size:10px;">⚠️ Requires Shop Owner Approval</span>' : ""}
              </td>
              <td>${badgeHtml}</td>
              <td><strong style="font-size:14px;">${db.formatINR(v.quotedUnitPrice)}</strong></td>
              <td>${v.leadTimeDays} Days</td>
              <td>
                <span class="badge ${v.onTimeRatePct >= 85 ? "badge-success" : "badge-danger"}">
                  ${v.onTimeRatePct.toFixed(1)}%
                </span>
              </td>
              <td>
                <span class="badge ${v.defectRatePct <= 5 ? "badge-success" : "badge-danger"}">
                  ${v.defectRatePct.toFixed(1)}%
                </span>
              </td>
              <td>
                <div style="font-weight:800;font-size:15px;color:${isRec ? "#059669" : isRisky ? "#be123c" : "var(--text-main)"};">
                  ${db.formatINR(v.effectiveUnitCost)}
                </div>
                <div style="font-size:11px;color:#64748b;">Quoted / (1 - Defect%)</div>
              </td>
              <td><strong>${db.formatINR(totalOrderVal)}</strong><br/><span style="font-size:11px;color:#64748b;">(${deficitUnits} units)</span></td>
              <td>
                <button type="button" class="btn ${isRec ? "btn-primary" : "btn-secondary"} btn-sm btn-raise-po" data-vendor-id="${window.escapeHTML(v.vendorId)}" data-product-id="${window.escapeHTML(activeProduct.productId)}" data-deficit="${deficitUnits}" data-price="${v.quotedUnitPrice}" data-lead="${v.leadTimeDays || 7}">
                  1-Click Raise PO &rarr;
                </button>
              </td>
            </tr>
          `;
        })
        .join("");

      shortfallDetailContainer.style.display = "block";
      shortfallDetailContainer.innerHTML = `
        <div class="card">
          <div class="card-header" style="border-bottom:1px solid #bbf7d0;padding-bottom:12px;margin-bottom:14px;">
            <div>
              <span class="card-title">Vendor Comparison Scorecard &bull; ${window.escapeHTML(activeProduct.productName)}</span>
              <span class="badge badge-success" style="margin-left:8px;">${window.escapeHTML(activeProduct.skuCode)}</span>
            </div>
            <span class="badge badge-danger">Recommended Order: ${deficitUnits} Units</span>
          </div>

          ${insightBannerHtml}

          <div class="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Vendor Partner</th>
                  <th>Reliability</th>
                  <th>Quoted Price (₹)</th>
                  <th>Lead Time</th>
                  <th>On-Time Rate</th>
                  <th>Defect Rate</th>
                  <th>Effective Unit Cost (₹)</th>
                  <th>Total Commitment</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                ${vendorRowsHtml.length > 0 ? vendorRowsHtml : '<tr><td colspan="9" style="text-align:center;padding:20px;color:#64748b;">No registered vendor quotes for this SKU.</td></tr>'}
              </tbody>
            </table>
          </div>
        </div>
      `;

      // Wire 1-Click Raise PO buttons
      shortfallDetailContainer.querySelectorAll(".btn-raise-po").forEach(function (btn) {
        btn.addEventListener("click", function () {
          const vId = btn.getAttribute("data-vendor-id");
          const pId = btn.getAttribute("data-product-id");
          const qty = parseInt(btn.getAttribute("data-deficit"), 10) || deficitUnits;
          const unitPrice = parseFloat(btn.getAttribute("data-price")) || 0;
          const leadDays = parseInt(btn.getAttribute("data-lead"), 10) || 7;

          const vendor = db.getVendor(vId);
          const product = db.getProduct(pId);

          try {
            const newPO = db.createPO({
              vendorId: vId,
              expectedDeliveryDate: new Date(Date.now() + leadDays * 24 * 60 * 60 * 1000).toISOString().split("T")[0],
              remarks: `Automated replenishment for ${product.skuCode} (${qty} ${product.unitOfMeasure || "units"})`,
              items: [
                {
                  productId: pId,
                  orderedQty: qty,
                  unitPrice: unitPrice,
                  baselinePrice: product.landedCost,
                },
              ],
            });

            if (window.showToast) {
              const statusMsg =
                newPO.status === "PENDING_APPROVAL"
                  ? "Purchase Order routed to Shop Owner for approval (Gate Triggered)."
                  : "Purchase Order auto-approved and issued!";
              window.showToast(
                `Created ${newPO.poNumber} for ${vendor ? vendor.legalName : "Vendor"}. ${statusMsg} Redirecting...`,
                newPO.status === "PENDING_APPROVAL" ? "warn" : "success",
              );
            }

            setTimeout(function () {
              window.location.href = "../procurement/orders.html";
            }, 600);
          } catch (err) {
            console.error("Failed to create PO from shortfall:", err);
            if (window.showToast) {
              window.showToast("Error creating Purchase Order: " + err.message, "error");
            }
          }
        });
      });
    }

    if (shortfallTableBody) {
      renderShortfallPage();
    }
  });
})();
