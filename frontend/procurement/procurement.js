/**
 * FinLogix — Procurement & Purchase Orders Controller
 * Module: procurement.js
 *
 * Responsibilities:
 * 1. Purchase Orders Lifecycle & Dynamic Table Rendering (#orders-table, #po-table)
 * 2. PO Goods Receipt Cascade to Inventory (.btn-receive-po) & Cancellation (.btn-cancel-po)
 * 3. Vendor Quotation Pipeline & Live Baseline Price Spike Detection (.vi-live-price, .vi-live-qty)
 * 4. Vendor Switcher & Profile Binding (.vendor-option-bar)
 * 5. Add Custom Line Items to Vendor Quotation Modal (#form-add-vendor-item)
 * 6. Submit Vendor Quotation & Create Purchase Order (.btn-submit-vendor-quote)
 * 7. Vendor Enterprise Registration (#form-register-vendor)
 */
(function () {
  "use strict";

  if (window.FinLogixProcurementLoaded) return;
  window.FinLogixProcurementLoaded = true;

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();
    const poTableBody =
      document.querySelector("#orders-table tbody") ||
      document.querySelector("#po-table tbody");
    const vendorOptionBar = document.querySelector(".vendor-option-bar");
    const quoteTableBody = document.querySelector(".workspace table tbody");
    const formAddVendorItem = document.getElementById("form-add-vendor-item");
    const btnSubmitVendorQuote = document.querySelector(
      ".btn-submit-vendor-quote",
    );
    const registerVendorForm = document.getElementById("form-register-vendor");

    const formCancelPo = document.getElementById("form-cancel-po");
    const formReceivePo = document.getElementById("form-receive-po");

    if (
      !poTableBody &&
      !vendorOptionBar &&
      !formAddVendorItem &&
      !btnSubmitVendorQuote &&
      !registerVendorForm
    ) {
      return;
    }

    // --- 1. PURCHASE ORDERS TABLE & POPUP MODALS (ISSUE 4) ---
    function renderOrdersTable() {
      if (!poTableBody) return;
      const orders = db.getOrders();
      poTableBody.innerHTML = orders
        .map(
          (order) => `
        <tr data-po-id="${window.escapeHTML(order.id)}">
          <td><strong>${window.escapeHTML(order.id)}</strong></td>
          <td>${window.escapeHTML(order.vendor)}</td>
          <td><code>${window.escapeHTML(order.material)}</code></td>
          <td>${window.escapeHTML(String(order.units))}</td>
          <td><strong>${db.formatINR(order.total, false)}</strong></td>
          <td>
            <span class="badge ${
              order.status === "Approved"
                ? "badge-success"
                : order.status === "Received"
                  ? "badge-muted"
                  : order.status === "Escalated" ||
                      order.status === "Rejected" ||
                      order.status === "Cancelled"
                    ? "badge-danger"
                    : "badge-warn"
            }">${window.escapeHTML(order.status)}</span>
            ${order.cancelReason ? `<div style="font-size:11px;color:#be123c;margin-top:2px;">Reason: ${window.escapeHTML(order.cancelReason)}</div>` : ""}
          </td>
          <td>${window.escapeHTML(order.invoice || "Pending")}</td>
          <td>${window.escapeHTML(order.carrier || "TBD")}</td>
          <td>${window.escapeHTML(order.estArrival || "TBD")}</td>
          <td>
            <div style="display:flex;gap:4px;align-items:center;">
              ${
                order.status === "Approved"
                  ? `<button type="button" class="btn btn-primary btn-sm btn-receive-po" data-po-id="${window.escapeHTML(order.id)}">Receive Goods</button>`
                  : ""
              }
              ${
                order.status !== "Cancelled" && order.status !== "Received"
                  ? `<button type="button" class="btn-table-del btn-cancel-po" data-po-id="${window.escapeHTML(order.id)}">&times; Cancel</button>`
                  : ""
              }
            </div>
          </td>
        </tr>
      `,
        )
        .join("");

      poTableBody.querySelectorAll(".btn-receive-po").forEach((btn) => {
        btn.addEventListener("click", () => {
          const poId = btn.getAttribute("data-po-id");
          const idInput = document.getElementById("receive-po-id");
          const badge = document.getElementById("receive-po-badge");
          if (idInput) idInput.value = poId;
          if (badge) badge.textContent = poId;
          window.location.hash = "modal-receive-po";
        });
      });

      poTableBody.querySelectorAll(".btn-cancel-po").forEach((btn) => {
        btn.addEventListener("click", () => {
          const poId = btn.getAttribute("data-po-id");
          const idInput = document.getElementById("cancel-po-id");
          const badge = document.getElementById("cancel-po-badge");
          if (idInput) idInput.value = poId;
          if (badge) badge.textContent = poId;
          window.location.hash = "modal-cancel-po";
        });
      });
    }

    if (poTableBody) renderOrdersTable();

    if (formCancelPo) {
      formCancelPo.addEventListener("submit", (e) => {
        e.preventDefault();
        const poId = document.getElementById("cancel-po-id")?.value;
        const cat =
          document.getElementById("cancel-po-reason-select")?.value || "";
        const remarks =
          document.getElementById("cancel-po-reason-text")?.value.trim() || "";
        if (!remarks) {
          if (window.showToast)
            window.showToast("Please provide a cancellation reason.", "error");
          return;
        }
        db.cancelPO(poId, `${cat}: ${remarks}`);
        renderOrdersTable();
        formCancelPo.reset();
        window.location.hash = "";
        if (window.showToast) {
          window.showToast(
            `Purchase Order ${poId} cancelled. Reason logged.`,
            "warn",
          );
        }
      });
    }

    if (formReceivePo) {
      formReceivePo.addEventListener("submit", (e) => {
        e.preventDefault();
        const poId = document.getElementById("receive-po-id")?.value;
        const fileInput = document.getElementById("receive-po-doc");
        const refInput = document.getElementById("receive-po-ref");
        const fileName = fileInput?.files?.[0]?.name || "GRN_Document.pdf";
        const refVal = refInput?.value.trim() || "GRN-VERIFIED";

        if (db.receivePO(poId, `${refVal} (${fileName})`)) {
          renderOrdersTable();
          formReceivePo.reset();
          window.location.hash = "";
          if (window.showToast) {
            window.showToast(
              `Receipt ${fileName} verified! Goods for ${poId} added to warehouse inventory.`,
              "success",
            );
          }
        }
      });
    }

    // --- 2. VENDOR QUOTATION WITH CHECKBOXES & REDIRECT (ISSUE 3) ---
    let selectedVendorName = "Bharat Steel Corp";
    const DEFAULT_BHARAT_ITEMS = [
      {
        sku: "IND-CRS-200",
        desc: "Cold Rolled Steel Coil",
        baseline: 1240,
        quoted: 1420,
        qty: 500,
        leadDays: 5,
        selected: true,
      },
      {
        sku: "IND-PIPE-100",
        desc: "Seamless Steel Pipe 100mm",
        baseline: 560,
        quoted: 565,
        qty: 150,
        leadDays: 4,
        selected: true,
      },
      {
        sku: "IND-FLNG-50",
        desc: "Flange Coupling 50mm",
        baseline: 160,
        quoted: 160,
        qty: 400,
        leadDays: 3,
        selected: false,
      },
    ];

    function getVendorItems(vendorName) {
      const store = JSON.parse(
        localStorage.getItem("finlogix_vendor_items") || "{}",
      );
      if (store[vendorName]) {
        return store[vendorName].map((item) => ({
          ...item,
          selected: item.selected !== undefined ? item.selected : true,
        }));
      }
      if (vendorName === "Bharat Steel Corp") {
        store[vendorName] = DEFAULT_BHARAT_ITEMS;
        localStorage.setItem("finlogix_vendor_items", JSON.stringify(store));
        return store[vendorName];
      }
      return [];
    }

    function saveVendorItems(vendorName, items) {
      const store = JSON.parse(
        localStorage.getItem("finlogix_vendor_items") || "{}",
      );
      store[vendorName] = items;
      localStorage.setItem("finlogix_vendor_items", JSON.stringify(store));
    }

    function renderVendorItemsTable() {
      if (!quoteTableBody || !window.location.pathname.includes("quote.html"))
        return;
      const items = getVendorItems(selectedVendorName);

      if (items.length === 0) {
        quoteTableBody.innerHTML = `
          <tr>
            <td colspan="9" style="text-align:center;padding:24px;color:#64748b;">
              No catalog items recorded for <strong>${window.escapeHTML(selectedVendorName)}</strong> yet. Click <strong>"+ Add Item"</strong> below to add items manually.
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
        .map((item, idx) => {
          const isChecked = Boolean(item.selected);
          const lineTotal = isChecked ? item.quoted * item.qty : 0;
          if (isChecked) {
            totalUnits += item.qty;
            grandTotal += lineTotal;
          }
          const variancePct =
            item.baseline > 0
              ? ((item.quoted - item.baseline) / item.baseline) * 100
              : 0;
          const isSpike = variancePct > 10.0;
          if (isChecked && isSpike) spikesCount++;

          return `
          <tr style="${isChecked && isSpike ? "background:#fff1f2;" : !isChecked ? "opacity:0.55;" : ""}">
            <td>
              <input type="checkbox" class="vi-select-cb" data-idx="${idx}" ${isChecked ? "checked" : ""} />
            </td>
            <td><strong>${window.escapeHTML(item.sku)}</strong></td>
            <td>${window.escapeHTML(item.desc)}</td>
            <td>${db.formatINR(item.baseline)}</td>
            <td><input class="form-control vi-live-price" data-idx="${idx}" type="text" value="${item.quoted}" ${!isChecked ? "disabled" : ""} style="width:95px;font-weight:700;${isSpike ? "color:#be123c;" : ""}" /></td>
            <td><input class="form-control vi-live-qty" data-idx="${idx}" type="text" value="${item.qty}" ${!isChecked ? "disabled" : ""} style="width:75px;" /></td>
            <td>${item.leadDays} Days</td>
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
          <td colspan="4"><strong>Selected Quotation Total for ${window.escapeHTML(selectedVendorName)}</strong></td>
          <td>—</td>
          <td><strong>${totalUnits} units</strong></td>
          <td>—</td>
          <td><strong style="color:#059669;font-size:16px;">${db.formatINR(grandTotal)}</strong></td>
          <td><span class="badge ${spikesCount > 0 ? "badge-danger" : "badge-success"}">${spikesCount > 0 ? spikesCount + " Spike Detected" : "Within Limit"}</span></td>
        </tr>
      `;

      const grossInput = document.getElementById("inv-gross-val");
      if (grossInput) grossInput.value = db.formatINR(grandTotal);

      quoteTableBody.querySelectorAll(".vi-select-cb").forEach((cb) => {
        cb.addEventListener("change", () => {
          const idx = parseInt(cb.getAttribute("data-idx"), 10);
          const currentItems = getVendorItems(selectedVendorName);
          if (!currentItems[idx]) return;
          currentItems[idx].selected = cb.checked;
          saveVendorItems(selectedVendorName, currentItems);
          renderVendorItemsTable();
        });
      });

      quoteTableBody
        .querySelectorAll(".vi-live-price, .vi-live-qty")
        .forEach((inp) => {
          inp.addEventListener("change", () => {
            const idx = parseInt(inp.getAttribute("data-idx"), 10);
            const currentItems = getVendorItems(selectedVendorName);
            if (!currentItems[idx]) return;
            if (inp.classList.contains("vi-live-price")) {
              currentItems[idx].quoted = db.parseINR(inp.value);
            } else {
              currentItems[idx].qty =
                parseInt(inp.value.replace(/\D/g, ""), 10) || 0;
            }
            saveVendorItems(selectedVendorName, currentItems);
            renderVendorItemsTable();
          });
        });
    }

    function selectVendorInUI(vendor) {
      if (!vendor) return;
      selectedVendorName = vendor.name;
      document.querySelectorAll(".card-header .card-title").forEach((el) => {
        if (el.textContent.includes("Vendor Profile"))
          el.textContent = `Vendor Profile • ${vendor.name}`;
      });
      const gstinEl = document.getElementById("vp-gstin");
      const catEl = document.getElementById("vp-cat");
      const contactEl = document.getElementById("vp-contact");
      const emailEl = document.getElementById("vp-email");
      const termsEl = document.getElementById("vp-terms");
      if (gstinEl) gstinEl.value = vendor.gstin || "";
      if (catEl) catEl.value = vendor.category || "";
      if (contactEl) contactEl.value = vendor.contact || "";
      if (emailEl) emailEl.value = vendor.email || "";
      if (termsEl) termsEl.value = vendor.terms || "";
      renderVendorItemsTable();
    }

    function renderVendorBar() {
      if (!vendorOptionBar) return;
      const vendors = db.getVendors();
      vendorOptionBar.innerHTML = vendors
        .map(
          (v) => `
        <a href="#" class="option-btn ${v.name === selectedVendorName ? "active" : ""}" data-vendor-id="${window.escapeHTML(v.id)}">
          <span>${window.escapeHTML(v.name)}</span>
          ${v.name === selectedVendorName ? '<span class="badge badge-success">Selected</span>' : ""}
        </a>
      `,
        )
        .join("");

      vendorOptionBar.querySelectorAll(".option-btn").forEach((btn) => {
        btn.addEventListener("click", (e) => {
          e.preventDefault();
          const v = db
            .getVendors()
            .find((item) => item.id === btn.getAttribute("data-vendor-id"));
          if (v) {
            selectVendorInUI(v);
            renderVendorBar();
          }
        });
      });
    }

    if (vendorOptionBar) {
      renderVendorBar();
      renderVendorItemsTable();
    }

    if (formAddVendorItem) {
      formAddVendorItem.addEventListener("submit", (e) => {
        e.preventDefault();
        const sku = document
          .getElementById("vi-sku")
          ?.value.trim()
          .toUpperCase();
        const desc = document.getElementById("vi-desc")?.value.trim();
        const baseline = db.parseINR(
          document.getElementById("vi-baseline")?.value,
        );
        const quoted = db.parseINR(document.getElementById("vi-quoted")?.value);
        const qty = parseInt(document.getElementById("vi-qty")?.value, 10) || 0;
        const leadDays =
          parseInt(document.getElementById("vi-lead")?.value, 10) || 3;

        if (!sku || !desc || baseline <= 0 || quoted <= 0 || qty <= 0) {
          if (window.showToast)
            window.showToast(
              "Please enter valid SKU, description, prices, and quantity.",
              "error",
            );
          return;
        }

        const items = getVendorItems(selectedVendorName);
        items.push({
          sku,
          desc,
          baseline,
          quoted,
          qty,
          leadDays,
          selected: true,
        });
        saveVendorItems(selectedVendorName, items);
        renderVendorItemsTable();
        formAddVendorItem.reset();
        window.location.hash = "";
        if (window.showToast)
          window.showToast(
            `Added ${sku} to ${selectedVendorName}'s quotation!`,
            "success",
          );
      });
    }

    // Submit Selected Catalog Items & Redirect to Purchase Orders Page (Issue 3)
    if (btnSubmitVendorQuote) {
      btnSubmitVendorQuote.addEventListener("click", () => {
        const items = getVendorItems(selectedVendorName).filter(
          (i) => i.selected && i.qty > 0,
        );
        if (items.length === 0) {
          if (window.showToast) {
            window.showToast(
              "Please select at least 1 item via checkbox and set a positive quantity.",
              "error",
            );
          }
          return;
        }
        const refInput = document.getElementById("inv-ref-num");
        const whSelect = document.getElementById("vp-wh");
        const whCode = whSelect ? whSelect.value.split(" ")[0] : "WH-NOI-03";

        const createdIds = [];
        items.forEach((selectedItem) => {
          const newPO = db.createPO(
            {
              vendor: selectedVendorName,
              material: selectedItem.sku,
              units: selectedItem.qty,
              unitPrice: selectedItem.quoted,
              facility: whCode,
              invoice: refInput ? refInput.value : "BSC-Q-2026-881",
            },
            currentUser,
          );
          createdIds.push(newPO.id);
        });

        if (window.showToast) {
          window.showToast(
            `Generated Purchase Order(s): ${createdIds.join(", ")}. Redirecting to Purchase Orders...`,
            "success",
          );
        }
        setTimeout(() => {
          window.location.href = "orders.html";
        }, 550);
      });
    }

    if (registerVendorForm) {
      registerVendorForm.addEventListener("submit", (e) => {
        e.preventDefault();
        const vendorNameInput = document.getElementById("vendor-legal-name");
        const gstinInput = document.getElementById("vendor-gstin");
        const categorySelect = document.getElementById("vendor-category");
        const contactInput = document.getElementById("vendor-contact-person");
        const vendorPhoneInput = document.getElementById("vendor-phone");
        const termsSelect = document.getElementById("vendor-terms");

        if (!vendorNameInput?.value.trim()) return;
        if (!gstinInput || !window.validateGSTIN(gstinInput.value)) {
          window.setFieldFeedback(
            gstinInput,
            false,
            "Enter a valid 15-character GSTIN.",
          );
          return;
        }
        if (
          !vendorPhoneInput ||
          !window.validateIndianPhone(vendorPhoneInput.value)
        ) {
          window.setFieldFeedback(
            vendorPhoneInput,
            false,
            "Phone must be 10 digits starting with 6-9.",
          );
          return;
        }

        const vName = vendorNameInput.value.trim();
        const newVendor = db.addVendor({
          name: vName,
          category: categorySelect ? categorySelect.value : "Raw Materials",
          gstin: gstinInput.value.trim().toUpperCase(),
          contact: `${contactInput?.value.trim() || "Manager"} (${vendorPhoneInput.value.trim()})`,
          email:
            "sales@" + vName.toLowerCase().replace(/[^a-z0-9]/g, "") + ".in",
          terms: termsSelect ? termsSelect.value : "Net 30 Days",
        });

        saveVendorItems(vName, []);
        selectVendorInUI(newVendor);
        renderVendorBar();
        window.location.hash = "";
        registerVendorForm.reset();
      });
    }
  });
})();
