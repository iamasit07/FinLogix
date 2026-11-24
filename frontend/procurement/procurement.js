/**
 * FinLogix — Procurement & Supplier Commitments Controller
 * Module: procurement.js
 *
 * Responsibilities:
 * 1. Procurement Dashboard KPIs (#kpi-active-pos, #kpi-awaiting-approval, #kpi-price-alerts)
 * 2. Vendor Quotes & Catalog Management (Single godown, quality-adjusted scorecards)
 * 3. Prominent Red Warning Banner on HIGH_RISK Vendors (Gate Trigger: RISKY_VENDOR)
 * 4. Multi-Item Catalog Selection with Live Baseline Price Spike Detection (>10%)
 * 5. Purchase Order Generation with Dual-Control Routing to Approvals Queue
 * 6. Register New Sports Vendor Modal (#form-register-vendor) & Add Item Modal (#form-add-vendor-item)
 * 7. Purchase Orders Register Table (#orders-table)
 * 8. Cancel PO Modal (#modal-cancel-po) with Mandatory Audit Reason
 * 9. Upgraded Receive Goods Modal (#modal-receive-po) with Damage Isolation Math & GRN
 */
(function () {
  "use strict";

  if (window.FinLogixProcurementLoaded) return;
  window.FinLogixProcurementLoaded = true;

  document.addEventListener("DOMContentLoaded", function () {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();
    const policy = db.getShopPolicy();

    // ───────────────────────────────────────────────────────────────────────
    // 1. PROCUREMENT DASHBOARD OVERVIEW (index.html)
    // ───────────────────────────────────────────────────────────────────────
    const kpiActivePos = document.getElementById("kpi-active-pos");
    const kpiActivePosSub = document.getElementById("kpi-active-pos-sub");
    const kpiAwaitingApproval = document.getElementById("kpi-awaiting-approval");
    const kpiInboundPos = document.getElementById("kpi-inbound-pos");
    const kpiPriceAlerts = document.getElementById("kpi-price-alerts");

    if (kpiActivePos && kpiAwaitingApproval && kpiInboundPos && kpiPriceAlerts) {
      const orders = db.getOrders();
      const activeOrders = orders.filter(function (o) {
        return o.status !== "CANCELLED" && o.status !== "RECEIVED";
      });
      const activeTotal = activeOrders.reduce(function (sum, o) {
        return sum + (Number(o.totalAmount) || 0);
      }, 0);

      const awaitingCount = orders.filter(function (o) {
        return o.status === "PENDING_APPROVAL";
      }).length;

      const approvedCount = orders.filter(function (o) {
        return o.status === "APPROVED";
      }).length;

      const priceAlerts = (db.getActiveAlerts() || []).filter(function (a) {
        return a.alertType === "PRICE_SPIKE_ALERT";
      });

      kpiActivePos.textContent = activeOrders.length + " Orders";
      if (kpiActivePosSub) {
        kpiActivePosSub.textContent = "Total: " + db.formatINR(activeTotal);
      }
      kpiAwaitingApproval.textContent = awaitingCount + " Orders";
      kpiInboundPos.textContent = approvedCount + " Order" + (approvedCount !== 1 ? "s" : "");
      kpiPriceAlerts.textContent = priceAlerts.length + " Alert" + (priceAlerts.length !== 1 ? "s" : "");
    }

    // ───────────────────────────────────────────────────────────────────────
    // 2. VENDOR QUOTATION & CATALOG (quote.html)
    // ───────────────────────────────────────────────────────────────────────
    const vendorOptionBar = document.querySelector(".vendor-option-bar");
    const quoteTableBody = document.querySelector("#quote-items-table tbody");
    const vendorRiskBanner = document.getElementById("vendor-risk-banner");
    const vendorRiskMsg = document.getElementById("vendor-risk-msg");
    const btnSubmitVendorQuote = document.querySelector(".btn-submit-vendor-quote");
    const formRegisterVendor = document.getElementById("form-register-vendor");
    const formAddVendorItem = document.getElementById("form-add-vendor-item");
    const productSelectModal = document.getElementById("vi-product-select");

    // In-memory local state for live catalog modifications
    const quoteCatalogState = {};

    let selectedVendorId = null;

    function initVendorCatalogState(vendorId) {
      if (quoteCatalogState[vendorId]) return quoteCatalogState[vendorId];

      const rawQuotes = db.getVendorQuotes(vendorId);
      const items = rawQuotes.map(function (q) {
        const prod = db.getProduct(q.productId);
        const baseline = prod ? prod.landedCost : q.quotedUnitPrice;
        return {
          quoteId: q.quoteId,
          productId: q.productId,
          skuCode: prod ? prod.skuCode : "UNKNOWN",
          productName: prod ? prod.productName : "Sports Item",
          baselinePrice: baseline,
          quotedUnitPrice: q.quotedUnitPrice,
          offeredQty: 25,
          leadTimeDays: q.leadTimeDays || 3,
          selected: true,
        };
      });

      quoteCatalogState[vendorId] = items;
      return items;
    }

    function selectVendorInUI(vendor) {
      if (!vendor) return;
      selectedVendorId = vendor.vendorId;
      const scorecard = db.getVendorScorecard(vendor.vendorId);

      // Update Profile Card
      const vpTitle = document.getElementById("vp-title");
      const vpReliabilityBadge = document.getElementById("vp-reliability-badge");
      const vpGstin = document.getElementById("vp-gstin");
      const vpCat = document.getElementById("vp-cat");
      const vpContact = document.getElementById("vp-contact");
      const vpEmail = document.getElementById("vp-email");
      const vpTerms = document.getElementById("vp-terms");
      const vpScorecard = document.getElementById("vp-scorecard");

      if (vpTitle) {
        vpTitle.textContent = `Vendor Profile • ${vendor.legalName}`;
      }

      const isRisky = scorecard.reliabilityStatus === "HIGH_RISK";
      const isNew = scorecard.reliabilityStatus === "NEW_VENDOR";

      if (vpReliabilityBadge) {
        vpReliabilityBadge.className = `badge ${isRisky ? "badge-danger" : isNew ? "badge-muted" : "badge-success"}`;
        vpReliabilityBadge.textContent = `${scorecard.reliabilityStatus} (${scorecard.onTimeRatePct.toFixed(1)}% On-Time, ${scorecard.defectRatePct.toFixed(1)}% Defect)`;
      }

      if (vpGstin) vpGstin.value = vendor.gstin || "—";
      if (vpCat) vpCat.value = vendor.primaryCategory || "Sports Goods";
      if (vpContact) vpContact.value = `${vendor.contactPerson || "Manager"} (${vendor.phone || vendor.contactPhone || "—"})`;
      if (vpEmail) vpEmail.value = vendor.email || vendor.corporateEmail || "orders@vendor.in";
      if (vpTerms) vpTerms.value = vendor.paymentTerms || "Net 30 Days";
      if (vpScorecard) {
        vpScorecard.value = `Delivered Orders: ${scorecard.deliveredOrders} | On-Time: ${scorecard.onTimeRatePct.toFixed(1)}% | Defect Rate: ${scorecard.defectRatePct.toFixed(1)}% | Total Damage: ${db.formatINR(scorecard.totalDamageLoss)}`;
        vpScorecard.style.color = isRisky ? "#be123c" : "#059669";
      }

      // HIGH_RISK Prominent Warning Banner
      if (vendorRiskBanner && vendorRiskMsg) {
        if (isRisky) {
          vendorRiskBanner.style.display = "block";
          vendorRiskMsg.innerHTML = `
            <strong>${window.escapeHTML(vendor.legalName)}</strong> is flagged as <strong>HIGH_RISK</strong> due to a defect rate of
            <strong>${scorecard.defectRatePct.toFixed(1)}%</strong> (exceeds policy maximum of ${policy.maxVendorDefectPct}%)
            and an on-time delivery rate of <strong>${scorecard.onTimeRatePct.toFixed(1)}%</strong> (below policy minimum of ${policy.minVendorOntimePct}%).
            Any Purchase Order issued to this vendor will be <strong>blocked from direct approval</strong> and automatically routed to the Shop Owner's Approvals Queue (Trigger: <code>RISKY_VENDOR</code>).
          `;
        } else {
          vendorRiskBanner.style.display = "none";
        }
      }

      renderVendorItemsTable();
    }

    function renderVendorItemsTable() {
      if (!quoteTableBody) return;
      const items = initVendorCatalogState(selectedVendorId);
      const spikeCap = policy.priceSpikeAlertPct || 10.0;

      if (items.length === 0) {
        quoteTableBody.innerHTML = `
          <tr>
            <td colspan="9" style="text-align:center;padding:24px;color:#64748b;">
              No catalog items registered for this vendor yet. Click <strong>"+ Add Item to Catalog"</strong> below to associate inventory products.
            </td>
          </tr>
        `;
        const grossInput = document.getElementById("inv-gross-val");
        if (grossInput) grossInput.value = db.formatINR(0);
        return;
      }

      let totalUnits = 0;
      let grandTotal = 0;
      let spikesCount = 0;

      const rowsHtml = items
        .map(function (item, idx) {
          const isChecked = Boolean(item.selected);
          const lineTotal = isChecked ? item.quotedUnitPrice * item.offeredQty : 0;
          if (isChecked) {
            totalUnits += item.offeredQty;
            grandTotal += lineTotal;
          }

          const variancePct =
            item.baselinePrice > 0
              ? ((item.quotedUnitPrice - item.baselinePrice) / item.baselinePrice) * 100
              : 0;
          const isSpike = variancePct > spikeCap;
          if (isChecked && isSpike) spikesCount++;

          return `
            <tr style="${isChecked && isSpike ? "background:#fff1f2;" : !isChecked ? "opacity:0.5;" : ""}">
              <td>
                <input type="checkbox" class="vi-select-cb" data-idx="${idx}" ${isChecked ? "checked" : ""} />
              </td>
              <td><strong>${window.escapeHTML(item.skuCode)}</strong></td>
              <td>${window.escapeHTML(item.productName)}</td>
              <td>${db.formatINR(item.baselinePrice)}</td>
              <td>
                <input class="form-control vi-live-price" data-idx="${idx}" type="number" step="0.01" value="${item.quotedUnitPrice}" ${!isChecked ? "disabled" : ""} style="width:105px;font-weight:700;${isSpike ? "color:#be123c;" : ""}" />
              </td>
              <td>
                <input class="form-control vi-live-qty" data-idx="${idx}" type="number" min="1" value="${item.offeredQty}" ${!isChecked ? "disabled" : ""} style="width:80px;" />
              </td>
              <td>${item.leadTimeDays} Days</td>
              <td><strong>${isChecked ? db.formatINR(lineTotal) : "₹0.00 (Unselected)"}</strong></td>
              <td>
                <span class="badge ${isSpike ? "badge-danger" : "badge-success"}">
                  ${variancePct >= 0 ? "+" : ""}${variancePct.toFixed(1)}% (${isSpike ? "Spike Alert" : "Normal"})
                </span>
              </td>
            </tr>
          `;
        })
        .join("");

      quoteTableBody.innerHTML =
        rowsHtml +
        `
        <tr style="background:#f0fdf4;font-weight:700;">
          <td colspan="4"><strong>Quotation Total Commitment (Selected Items)</strong></td>
          <td>—</td>
          <td><strong>${totalUnits} units</strong></td>
          <td>—</td>
          <td><strong style="color:#059669;font-size:16px;">${db.formatINR(grandTotal)}</strong></td>
          <td>
            <span class="badge ${spikesCount > 0 ? "badge-danger" : "badge-success"}">
              ${spikesCount > 0 ? spikesCount + " Spike(s) Detected" : "Within Baseline"}
            </span>
          </td>
        </tr>
      `;

      const grossInput = document.getElementById("inv-gross-val");
      if (grossInput) grossInput.value = db.formatINR(grandTotal);

      // Wire checkboxes
      quoteTableBody.querySelectorAll(".vi-select-cb").forEach(function (cb) {
        cb.addEventListener("change", function () {
          const idx = parseInt(cb.getAttribute("data-idx"), 10);
          items[idx].selected = cb.checked;
          renderVendorItemsTable();
        });
      });

      // Wire live price and quantity inputs
      quoteTableBody.querySelectorAll(".vi-live-price, .vi-live-qty").forEach(function (inp) {
        inp.addEventListener("change", function () {
          const idx = parseInt(inp.getAttribute("data-idx"), 10);
          if (inp.classList.contains("vi-live-price")) {
            items[idx].quotedUnitPrice = parseFloat(inp.value) || 0;
          } else {
            items[idx].offeredQty = parseInt(inp.value, 10) || 0;
          }
          renderVendorItemsTable();
        });
      });
    }

    function renderVendorBar() {
      if (!vendorOptionBar) return;
      const vendors = db.getVendors();
      if (!selectedVendorId && vendors.length > 0) {
        selectedVendorId = vendors[0].vendorId;
      }

      vendorOptionBar.innerHTML = vendors
        .map(function (v) {
          const scorecard = db.getVendorScorecard(v.vendorId);
          const isSelected = v.vendorId === selectedVendorId;
          const isRisky = scorecard.reliabilityStatus === "HIGH_RISK";
          const isNew = scorecard.reliabilityStatus === "NEW_VENDOR";

          let badgeClass = "badge-success";
          if (isRisky) badgeClass = "badge-danger";
          else if (isNew) badgeClass = "badge-muted";

          return `
            <a href="#" class="option-btn ${isSelected ? "active" : ""}" data-vendor-id="${window.escapeHTML(v.vendorId)}">
              <span>${window.escapeHTML(v.legalName)}</span>
              <span class="badge ${badgeClass}" style="margin-left:4px;font-size:10px;">${scorecard.reliabilityStatus}</span>
            </a>
          `;
        })
        .join("");

      vendorOptionBar.querySelectorAll(".option-btn").forEach(function (btn) {
        btn.addEventListener("click", function (e) {
          e.preventDefault();
          const vid = btn.getAttribute("data-vendor-id");
          const v = db.getVendor(vid);
          if (v) {
            selectVendorInUI(v);
            renderVendorBar();
          }
        });
      });
    }

    if (vendorOptionBar) {
      renderVendorBar();
      const initialVendor = db.getVendor(selectedVendorId);
      if (initialVendor) selectVendorInUI(initialVendor);
    }

    // Submit Selected Catalog Items & Redirect to Purchase Orders (quote.html)
    if (btnSubmitVendorQuote) {
      btnSubmitVendorQuote.addEventListener("click", function () {
        const items = (quoteCatalogState[selectedVendorId] || []).filter(function (i) {
          return i.selected && i.offeredQty > 0;
        });

        if (items.length === 0) {
          if (window.showToast) {
            window.showToast("Please select at least 1 catalog item with positive quantity.", "error");
          }
          return;
        }

        const vendor = db.getVendor(selectedVendorId);
        const refInput = document.getElementById("inv-ref-num");
        const refNumber = refInput ? refInput.value.trim() : "VSE-Q-2026";

        const poItems = items.map(function (item) {
          return {
            productId: item.productId,
            orderedQty: item.offeredQty,
            unitPrice: item.quotedUnitPrice,
            baselinePrice: item.baselinePrice,
          };
        });

        const maxLead = items.reduce(function (max, i) {
          return Math.max(max, i.leadTimeDays || 3);
        }, 3);

        const expDate = new Date(Date.now() + maxLead * 24 * 60 * 60 * 1000)
          .toISOString()
          .split("T")[0];

        try {
          const newPO = db.createPO({
            vendorId: selectedVendorId,
            expectedDeliveryDate: expDate,
            remarks: `Proforma ${refNumber} for ${vendor ? vendor.legalName : "Vendor"} (${items.length} SKUs)`,
            items: poItems,
          });

          if (window.showToast) {
            const isPending = newPO.status === "PENDING_APPROVAL";
            const msg = isPending
              ? `PO ${newPO.poNumber} created (PENDING APPROVAL)! Gate tripped: routed to Shop Owner Approvals Queue.`
              : `PO ${newPO.poNumber} created and AUTO-APPROVED!`;
            window.showToast(msg, isPending ? "warn" : "success");
          }

          setTimeout(function () {
            window.location.href = "orders.html";
          }, 600);
        } catch (err) {
          console.error("Failed to generate PO:", err);
          if (window.showToast) {
            window.showToast("Error generating PO: " + err.message, "error");
          }
        }
      });
    }

    // Register New Vendor Form Handler
    if (formRegisterVendor) {
      formRegisterVendor.addEventListener("submit", function (e) {
        e.preventDefault();
        const nameInput = document.getElementById("vendor-legal-name");
        const tradeInput = document.getElementById("vendor-trade-name");
        const gstinInput = document.getElementById("vendor-gstin");
        const catSelect = document.getElementById("vendor-category");
        const contactInput = document.getElementById("vendor-contact-person");
        const phoneInput = document.getElementById("vendor-phone");
        const addrInput = document.getElementById("vendor-address");
        const termsSelect = document.getElementById("vendor-terms");

        const legalName = nameInput ? nameInput.value.trim() : "";
        const gstin = gstinInput ? gstinInput.value.trim().toUpperCase() : "";
        const phone = phoneInput ? phoneInput.value.trim() : "";

        if (!legalName) return;

        // Validation
        if (gstin && window.validateGSTIN && !window.validateGSTIN(gstin)) {
          if (window.showToast) window.showToast("Please enter a valid 15-character GSTIN.", "error");
          return;
        }
        if (phone && window.validateIndianPhone && !window.validateIndianPhone(phone)) {
          if (window.showToast) window.showToast("Phone must be 10 digits starting with 6-9.", "error");
          return;
        }

        const newVendor = db.addVendor({
          legalName: legalName,
          tradeName: tradeInput ? tradeInput.value.trim() : legalName,
          gstin: gstin,
          primaryCategory: catSelect ? catSelect.value : "Sports Goods",
          contactPerson: contactInput ? contactInput.value.trim() : "Manager",
          phone: phone,
          contactPhone: phone,
          email: "orders@" + legalName.toLowerCase().replace(/[^a-z0-9]/g, "") + ".in",
          corporateEmail: "orders@" + legalName.toLowerCase().replace(/[^a-z0-9]/g, "") + ".in",
          registeredAddress: addrInput ? addrInput.value.trim() : "Meerut, UP",
          paymentTerms: termsSelect ? termsSelect.value : "Net 30 Days",
        });

        selectedVendorId = newVendor.vendorId;
        renderVendorBar();
        selectVendorInUI(newVendor);
        formRegisterVendor.reset();
        window.location.hash = "";

        if (window.showToast) {
          window.showToast(`Vendor ${newVendor.legalName} registered and selected!`, "success");
        }
      });
    }

    // Modal to Add Product Item to Catalog
    if (productSelectModal) {
      const allProducts = db.getProducts();
      productSelectModal.innerHTML =
        '<option value="">-- Choose Existing Sports SKU --</option>' +
        allProducts
          .map(function (p) {
            return `<option value="${window.escapeHTML(p.productId)}">${window.escapeHTML(p.skuCode)} &bull; ${window.escapeHTML(p.productName)} (Cost: ${db.formatINR(p.landedCost)})</option>`;
          })
          .join("");

      productSelectModal.addEventListener("change", function () {
        const prod = db.getProduct(productSelectModal.value);
        const baseInput = document.getElementById("vi-baseline");
        const quoteInput = document.getElementById("vi-quoted");
        if (prod) {
          if (baseInput) baseInput.value = prod.landedCost;
          if (quoteInput) quoteInput.value = prod.landedCost;
        } else {
          if (baseInput) baseInput.value = "";
          if (quoteInput) quoteInput.value = "";
        }
      });
    }

    if (formAddVendorItem) {
      formAddVendorItem.addEventListener("submit", function (e) {
        e.preventDefault();
        const pId = productSelectModal ? productSelectModal.value : "";
        const quoteVal = parseFloat(document.getElementById("vi-quoted")?.value) || 0;
        const qtyVal = parseInt(document.getElementById("vi-qty")?.value, 10) || 20;
        const leadVal = parseInt(document.getElementById("vi-lead")?.value, 10) || 3;

        if (!pId || quoteVal <= 0) {
          if (window.showToast) window.showToast("Please choose a product and positive quoted price.", "error");
          return;
        }

        const prod = db.getProduct(pId);
        db.addVendorQuote({
          vendorId: selectedVendorId,
          productId: pId,
          quotedUnitPrice: quoteVal,
          leadTimeDays: leadVal,
        });

        // Add to local state
        const items = initVendorCatalogState(selectedVendorId);
        const existingIdx = items.findIndex(function (i) {
          return i.productId === pId;
        });

        const newItem = {
          quoteId: db.generateUUID(),
          productId: pId,
          skuCode: prod ? prod.skuCode : "SKU",
          productName: prod ? prod.productName : "Product",
          baselinePrice: prod ? prod.landedCost : quoteVal,
          quotedUnitPrice: quoteVal,
          offeredQty: qtyVal,
          leadTimeDays: leadVal,
          selected: true,
        };

        if (existingIdx >= 0) {
          items[existingIdx] = newItem;
        } else {
          items.push(newItem);
        }

        renderVendorItemsTable();
        formAddVendorItem.reset();
        window.location.hash = "";

        if (window.showToast) {
          window.showToast(`Item ${newItem.skuCode} added to quotation catalog!`, "success");
        }
      });
    }

    // ───────────────────────────────────────────────────────────────────────
    // 3. PURCHASE ORDERS REGISTER TABLE (orders.html)
    // ───────────────────────────────────────────────────────────────────────
    const poTableBody = document.querySelector("#orders-table tbody");
    const formCancelPo = document.getElementById("form-cancel-po");
    const formReceivePo = document.getElementById("form-receive-po");
    const ordersCountBadge = document.getElementById("orders-count-badge");

    function renderOrdersTable() {
      if (!poTableBody) return;
      const orders = db.getOrders();

      if (ordersCountBadge) {
        ordersCountBadge.textContent = `${orders.length} Order${orders.length !== 1 ? "s" : ""} on File`;
      }

      if (orders.length === 0) {
        poTableBody.innerHTML = `
          <tr>
            <td colspan="9" style="text-align:center;padding:28px;color:#64748b;font-weight:600;">
              No Purchase Orders recorded for Victory Sports Emporium.
            </td>
          </tr>
        `;
        return;
      }

      poTableBody.innerHTML = orders
        .map(function (order) {
          const vendor = db.getVendor(order.vendorId);
          const vendorName = vendor ? vendor.legalName : "Vendor";

          // Items summary
          const itemSummary = (order.items || [])
            .map(function (it) {
              const p = db.getProduct(it.productId);
              return `${p ? p.skuCode : "SKU"} (${it.orderedQty})`;
            })
            .join(", ") || "Sports Gear";

          const totalUnits = (order.items || []).reduce(function (sum, it) {
            return sum + (it.orderedQty || 0);
          }, 0);

          let statusBadge = '<span class="badge badge-warn">Pending Approval</span>';
          if (order.status === "APPROVED") {
            statusBadge = '<span class="badge badge-success">Approved</span>';
          } else if (order.status === "RECEIVED") {
            statusBadge = '<span class="badge badge-muted">Received</span>';
          } else if (order.status === "CANCELLED") {
            statusBadge = '<span class="badge badge-danger">Cancelled</span>';
          } else if (order.status === "REJECTED") {
            statusBadge = '<span class="badge badge-danger">Rejected</span>';
          }

          const riskBadge = order.isRiskyVendorOrder
            ? '<span class="badge badge-danger">⚠️ High Risk</span>'
            : '<span class="badge badge-muted">Standard</span>';

          let actionsHtml = "";
          if (order.status === "APPROVED") {
            actionsHtml = `
              <div style="display:flex;gap:6px;align-items:center;">
                <button type="button" class="btn btn-primary btn-sm btn-receive-po" data-po-id="${window.escapeHTML(order.poId)}">Receive Goods</button>
                <button type="button" class="btn-table-del btn-cancel-po" data-po-id="${window.escapeHTML(order.poId)}">&times; Cancel</button>
              </div>
            `;
          } else if (order.status === "PENDING_APPROVAL") {
            actionsHtml = `
              <div style="display:flex;gap:6px;align-items:center;">
                <button type="button" class="btn-table-del btn-cancel-po" data-po-id="${window.escapeHTML(order.poId)}">&times; Cancel</button>
                <span style="font-size:11px;color:#d97706;">In Approvals Queue</span>
              </div>
            `;
          } else if (order.status === "RECEIVED") {
            actionsHtml = '<span class="badge badge-muted">GRN Verified</span>';
          } else if (order.status === "CANCELLED") {
            actionsHtml = `<span style="font-size:11px;color:#be123c;">${window.escapeHTML(order.cancelReason || "Cancelled")}</span>`;
          } else {
            actionsHtml = '<span class="badge badge-muted">—</span>';
          }

          return `
            <tr data-po-id="${window.escapeHTML(order.poId)}">
              <td><strong>${window.escapeHTML(order.poNumber)}</strong></td>
              <td>${window.escapeHTML(vendorName)}</td>
              <td><code>${window.escapeHTML(itemSummary)}</code></td>
              <td>${totalUnits}</td>
              <td><strong>${db.formatINR(order.totalAmount)}</strong></td>
              <td>${statusBadge}</td>
              <td>${window.escapeHTML(order.expectedDeliveryDate || "TBD")}</td>
              <td>${riskBadge}</td>
              <td>${actionsHtml}</td>
            </tr>
          `;
        })
        .join("");

      // Wire Cancel buttons
      poTableBody.querySelectorAll(".btn-cancel-po").forEach(function (btn) {
        btn.addEventListener("click", function () {
          const poId = btn.getAttribute("data-po-id");
          const order = db.getOrder(poId);
          const idInput = document.getElementById("cancel-po-id");
          const badge = document.getElementById("cancel-po-badge");
          if (idInput) idInput.value = poId;
          if (badge) badge.textContent = order ? order.poNumber : poId;
          window.location.hash = "modal-cancel-po";
        });
      });

      // Wire Receive Goods buttons
      poTableBody.querySelectorAll(".btn-receive-po").forEach(function (btn) {
        btn.addEventListener("click", function () {
          const poId = btn.getAttribute("data-po-id");
          openReceiveModal(poId);
        });
      });
    }

    if (poTableBody) renderOrdersTable();

    // Cancel PO Modal Submission Handler
    if (formCancelPo) {
      formCancelPo.addEventListener("submit", function (e) {
        e.preventDefault();
        const poId = document.getElementById("cancel-po-id")?.value;
        const cat = document.getElementById("cancel-po-reason-select")?.value || "";
        const remarks = document.getElementById("cancel-po-reason-text")?.value.trim() || "";

        if (!remarks) {
          if (window.showToast) window.showToast("Please provide detailed audit remarks.", "error");
          return;
        }

        const cancelled = db.cancelPO(poId, `${cat}: ${remarks}`);
        if (cancelled) {
          renderOrdersTable();
          formCancelPo.reset();
          window.location.hash = "";
          if (window.showToast) {
            window.showToast(`Purchase Order ${cancelled.poNumber} cancelled. Audit record preserved.`, "warn");
          }
          if (window.refreshTopbarBadges) window.refreshTopbarBadges();
        }
      });
    }

    // ───────────────────────────────────────────────────────────────────────
    // 4. UPGRADED RECEIVE GOODS MODAL & USABLE STOCK MATH (orders.html)
    // ───────────────────────────────────────────────────────────────────────
    function openReceiveModal(poId) {
      const order = db.getOrder(poId);
      if (!order) return;

      const idInput = document.getElementById("receive-po-id");
      const badge = document.getElementById("receive-po-badge");
      const refInput = document.getElementById("receive-po-ref");
      const dateInput = document.getElementById("receive-po-date");
      const itemsTableBody = document.querySelector("#receive-items-table tbody");

      if (idInput) idInput.value = poId;
      if (badge) badge.textContent = order.poNumber;

      const todayStr = new Date().toISOString().split("T")[0];
      if (dateInput) dateInput.value = todayStr;

      // Suggest clean GRN reference code
      if (refInput) {
        const numPart = order.poNumber.replace(/\D/g, "") || "001";
        refInput.value = `GRN-2026-${numPart}`;
      }

      if (!itemsTableBody) return;

      // Populate item rows
      itemsTableBody.innerHTML = (order.items || [])
        .map(function (it, idx) {
          const prod = db.getProduct(it.productId);
          const skuCode = prod ? prod.skuCode : "SKU";
          const prodName = prod ? prod.productName : "Product";

          return `
            <tr data-item-idx="${idx}" data-po-item-id="${window.escapeHTML(it.poItemId)}" data-product-id="${window.escapeHTML(it.productId)}">
              <td>
                <strong>${window.escapeHTML(skuCode)}</strong><br/>
                <span style="font-size:11px;color:#64748b;">${window.escapeHTML(prodName)}</span>
              </td>
              <td>${it.orderedQty}</td>
              <td>
                <input class="form-control rec-item-received" type="number" min="0" max="${it.orderedQty * 2}" value="${it.orderedQty}" style="width:75px;padding:4px 6px;" />
              </td>
              <td>
                <input class="form-control rec-item-damaged" type="number" min="0" max="${it.orderedQty * 2}" value="0" style="width:75px;padding:4px 6px;color:#be123c;" />
              </td>
              <td>
                <select class="form-control rec-item-issue" style="padding:4px 6px;font-size:12px;">
                  <option value="NONE">NONE (Good Condition)</option>
                  <option value="BROKEN_IN_TRANSIT">BROKEN_IN_TRANSIT</option>
                  <option value="DEFECTIVE">DEFECTIVE (Quality Reject)</option>
                  <option value="SHORT_SUPPLY">SHORT_SUPPLY</option>
                  <option value="WRONG_SPEC">WRONG_SPEC</option>
                </select>
              </td>
              <td>
                <strong class="rec-item-usable" style="color:#059669;font-size:14px;">${it.orderedQty}</strong>
              </td>
            </tr>
          `;
        })
        .join("");

      // Recompute summary
      function updateLiveReceiveSummary() {
        const rows = itemsTableBody.querySelectorAll("tr");
        let totalRec = 0;
        let totalDam = 0;
        let totalUse = 0;

        rows.forEach(function (row) {
          const recInp = row.querySelector(".rec-item-received");
          const damInp = row.querySelector(".rec-item-damaged");
          const usableEl = row.querySelector(".rec-item-usable");
          const issueSelect = row.querySelector(".rec-item-issue");

          const recVal = parseInt(recInp?.value, 10) || 0;
          const damVal = parseInt(damInp?.value, 10) || 0;
          const usableVal = Math.max(0, recVal - damVal);

          if (usableEl) usableEl.textContent = usableVal;

          totalRec += recVal;
          totalDam += damVal;
          totalUse += usableVal;

          // If damaged is 0, reset to NONE; if damaged > 0 and NONE, auto-switch to DEFECTIVE
          if (damVal === 0 && issueSelect) {
            issueSelect.value = "NONE";
          } else if (damVal > 0 && issueSelect && issueSelect.value === "NONE") {
            issueSelect.value = "DEFECTIVE";
          }
        });

        const sumReceived = document.getElementById("receive-sum-received");
        const sumDamaged = document.getElementById("receive-sum-damaged");
        const sumUsable = document.getElementById("receive-sum-usable");
        const damageAlert = document.getElementById("receive-damage-alert");
        const delayBadge = document.getElementById("receive-delay-badge");

        if (sumReceived) sumReceived.textContent = totalRec;
        if (sumDamaged) sumDamaged.textContent = totalDam;
        if (sumUsable) sumUsable.textContent = `+${totalUse}`;

        if (damageAlert) {
          damageAlert.style.display = totalDam > 0 ? "block" : "none";
        }

        // Delay calculation
        if (delayBadge && order.expectedDeliveryDate && dateInput) {
          const expected = new Date(order.expectedDeliveryDate + "T00:00:00Z");
          const actual = new Date(dateInput.value + "T00:00:00Z");
          const delayDays = Math.max(0, Math.round((actual.getTime() - expected.getTime()) / (1000 * 60 * 60 * 24)));

          if (delayDays === 0) {
            delayBadge.className = "badge badge-success";
            delayBadge.textContent = "On-Time Delivery (0 Days Delay)";
          } else {
            delayBadge.className = "badge badge-danger";
            delayBadge.textContent = `Delayed by ${delayDays} Business Day${delayDays > 1 ? "s" : ""}`;
          }
        }
      }

      itemsTableBody.querySelectorAll(".rec-item-received, .rec-item-damaged").forEach(function (inp) {
        inp.addEventListener("input", updateLiveReceiveSummary);
      });

      if (dateInput) {
        dateInput.addEventListener("change", updateLiveReceiveSummary);
      }

      updateLiveReceiveSummary();
      window.location.hash = "modal-receive-po";
    }

    // Submit Receive Goods Form
    if (formReceivePo) {
      formReceivePo.addEventListener("submit", function (e) {
        e.preventDefault();
        const poId = document.getElementById("receive-po-id")?.value;
        const refInput = document.getElementById("receive-po-ref");
        const dateInput = document.getElementById("receive-po-date");
        const fileInput = document.getElementById("receive-po-doc");
        const remarksInput = document.getElementById("receive-po-remarks");
        const rows = document.querySelectorAll("#receive-items-table tbody tr");

        const grnRef = refInput ? refInput.value.trim() : "GRN-2026";
        const actualDate = dateInput ? dateInput.value : new Date().toISOString().split("T")[0];
        const remarks = remarksInput ? remarksInput.value.trim() : "";
        const fileName = fileInput?.files?.[0]?.name || "Delivery_Challan_Signed.pdf";

        const receiptItems = [];
        let totalUsableAdded = 0;
        let totalDamagedCount = 0;
        let hasValidationError = false;

        rows.forEach(function (row) {
          const recInp = row.querySelector(".rec-item-received");
          const damInp = row.querySelector(".rec-item-damaged");
          const recVal = parseInt(recInp?.value, 10) || 0;
          const damVal = parseInt(damInp?.value, 10) || 0;
          if (damVal > recVal) {
            hasValidationError = true;
          }
        });

        if (hasValidationError) {
          if (window.showToast) {
            window.showToast("Validation Error: Damaged quantity cannot exceed received quantity.", "error");
          }
          return;
        }

        rows.forEach(function (row) {
          const poItemId = row.getAttribute("data-po-item-id");
          const productId = row.getAttribute("data-product-id");
          const recInp = row.querySelector(".rec-item-received");
          const damInp = row.querySelector(".rec-item-damaged");
          const issueSelect = row.querySelector(".rec-item-issue");

          const recVal = parseInt(recInp?.value, 10) || 0;
          const damVal = parseInt(damInp?.value, 10) || 0;
          const usableVal = Math.max(0, recVal - damVal);
          const issue = issueSelect ? issueSelect.value : (damVal > 0 ? "DEFECTIVE" : "NONE");

          totalUsableAdded += usableVal;
          totalDamagedCount += damVal;

          receiptItems.push({
            poItemId: poItemId,
            productId: productId,
            receivedQty: recVal,
            damagedQty: damVal,
            issueTag: issue,
          });
        });

        const payload = {
          receiptRefNumber: grnRef,
          documentUrl: fileName,
          actualReceivedDate: actualDate,
          remarks: remarks,
          items: receiptItems,
        };

        const result = db.receivePO(poId, payload);
        if (result) {
          renderOrdersTable();
          formReceivePo.reset();
          window.location.hash = "";

          const toastMsg =
            totalDamagedCount > 0
              ? `GRN ${grnRef} recorded! +${totalUsableAdded} usable units added to godown. ⚠️ ${totalDamagedCount} damaged units quarantined & quality alert raised.`
              : `GRN ${grnRef} verified! +${totalUsableAdded} units added to godown inventory.`;

          if (window.showToast) {
            window.showToast(toastMsg, totalDamagedCount > 0 ? "warn" : "success");
          }

          if (window.refreshTopbarBadges) window.refreshTopbarBadges();
        } else {
          if (window.showToast) {
            window.showToast("Could not receive PO. Check that the order is approved.", "error");
          }
        }
      });
    }
  });
})();
