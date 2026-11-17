(function () {
  "use strict";

  if (window.FinLogixSalesLoaded) return;
  window.FinLogixSalesLoaded = true;

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();

    const customerTableBody = document.querySelector("#customer-table tbody");
    const formAddCustomer = document.getElementById("form-add-customer");
    const catalogTable = document.getElementById("catalog-items-table");
    const cartTableBody = document.querySelector("#cart-items-table tbody");
    const discInput = document.getElementById("sales-req-disc");
    const calcDiscInput = document.getElementById("sales-calc-disc");
    const quotesTableBody = document.querySelector("#quotes-table tbody");
    const salesStockTableBody = document.querySelector(
      "#sales-stock-table tbody",
    );

    if (
      !customerTableBody &&
      !formAddCustomer &&
      !catalogTable &&
      !discInput &&
      !quotesTableBody &&
      !salesStockTableBody
    ) {
      return;
    }

    // --- 1. CUSTOMER DIRECTORY & SELECTION (ISSUE 6) ---
    function renderCustomerTable() {
      if (!customerTableBody) return;
      const customers = db.getCustomers();
      let activeCust = null;
      try {
        activeCust = JSON.parse(
          localStorage.getItem("finlogix_active_customer"),
        );
      } catch (e) {}
      if (!activeCust && customers.length) {
        activeCust = customers[0];
        localStorage.setItem(
          "finlogix_active_customer",
          JSON.stringify(activeCust),
        );
      }

      customerTableBody.innerHTML = customers
        .map((c) => {
          const isSelected = activeCust && activeCust.id === c.id;
          return `
          <tr class="clickable-row" style="${isSelected ? "background:#ecfdf5;" : ""}" data-cust-id="${window.escapeHTML(c.id)}">
            <td>
              <input type="radio" name="customer-radio" ${isSelected ? "checked" : ""} />
            </td>
            <td><strong>${window.escapeHTML(c.name)}</strong></td>
            <td>${window.escapeHTML(c.contact)}</td>
            <td>${window.escapeHTML(c.city)}</td>
            <td>${window.escapeHTML(c.gstin)}</td>
            <td>${db.formatINR(c.creditLimit, false)}</td>
            <td><span class="badge badge-success">${window.escapeHTML(c.status || "Verified Active")}</span></td>
          </tr>
        `;
        })
        .join("");

      const summaryEl = document.getElementById("selected-customer-summary");
      if (summaryEl && activeCust) {
        summaryEl.innerHTML = `Selected: <strong>${window.escapeHTML(activeCust.name)}, ${window.escapeHTML(activeCust.city)}</strong>`;
      }

      customerTableBody.querySelectorAll("tr").forEach((row) => {
        row.addEventListener("click", () => {
          const cid = row.getAttribute("data-cust-id");
          const picked = customers.find((c) => c.id === cid);
          if (picked) {
            localStorage.setItem(
              "finlogix_active_customer",
              JSON.stringify(picked),
            );
            renderCustomerTable();
          }
        });
      });
    }

    if (customerTableBody) renderCustomerTable();

    if (formAddCustomer) {
      formAddCustomer.addEventListener("submit", (e) => {
        e.preventDefault();
        const nameInp = document.getElementById("cust-new-name");
        const contactInp = document.getElementById("cust-new-contact");
        const phoneInp = document.getElementById("cust-new-phone");
        const gstinInp = document.getElementById("cust-new-gstin");
        const cityInp = document.getElementById("cust-new-city");
        const limitInp = document.getElementById("cust-new-limit");

        if (!gstinInp || !window.validateGSTIN(gstinInp.value)) {
          window.setFieldFeedback(
            gstinInp,
            false,
            "Enter a valid 15-character GSTIN (e.g. 09AABCR1234F1Z5).",
          );
          if (window.showToast)
            window.showToast("Invalid Customer GSTIN format.", "error");
          return;
        }
        if (!nameInp?.value.trim() || !cityInp?.value.trim()) {
          if (window.showToast)
            window.showToast(
              "Please enter customer company name and destination city.",
              "error",
            );
          return;
        }
        if (!phoneInp || !window.validateIndianPhone(phoneInp.value)) {
          window.setFieldFeedback(
            phoneInp,
            false,
            "Enter a valid 10-digit Indian mobile number starting with 6-9.",
          );
          if (window.showToast) {
            window.showToast(
              "Invalid Customer Phone: Must be a 10-digit Indian mobile number starting with 6, 7, 8, or 9.",
              "error",
            );
          }
          return;
        }

        const newCust = db.addCustomer({
          name: nameInp.value.trim(),
          contact: `${contactInp?.value.trim() || "Commercial Head"} (${phoneInp.value.trim()})`,
          city: cityInp.value.trim(),
          gstin: gstinInp?.value.trim() || "09AABCU9911B1Z2",
          creditLimit:
            limitInp && limitInp.value ? db.parseINR(limitInp.value) : 500000.0,
        });

        localStorage.setItem(
          "finlogix_active_customer",
          JSON.stringify(newCust),
        );
        renderCustomerTable();
        formAddCustomer.reset();
        formAddCustomer
          .querySelectorAll(".is-valid, .is-invalid")
          .forEach((el) => el.classList.remove("is-valid", "is-invalid"));
        window.location.hash = "";
        if (window.showToast)
          window.showToast(
            `Customer ${newCust.name} added and selected!`,
            "success",
          );
      });
    }

    // --- 2. ITEMS CATALOG & ACTIVE CART MANAGEMENT ---
    if (catalogTable && cartTableBody) {
      let activeCart = {
        sku: "IND-FLNG-50",
        description: "Flange Coupling 50mm",
        originCode: "WH-MRT-02",
        originLabel: "WH-MRT-02 (Meerut Hub)",
        units: 250,
        unitPrice: 340.0,
      };
      try {
        const savedCart = JSON.parse(localStorage.getItem("finlogix_cart"));
        if (savedCart && savedCart.sku) activeCart = savedCart;
      } catch (e) {}

      const renderCartSummary = () => {
        const subtotal = activeCart.units * activeCart.unitPrice;
        localStorage.setItem("finlogix_cart", JSON.stringify(activeCart));
        cartTableBody.innerHTML = `
          <tr>
            <td><strong>${window.escapeHTML(activeCart.sku)}</strong></td>
            <td>${window.escapeHTML(activeCart.description)}</td>
            <td>${window.escapeHTML(activeCart.originLabel)}</td>
            <td><strong>${activeCart.units} units</strong></td>
            <td>${db.formatINR(activeCart.unitPrice)}</td>
            <td><strong>${db.formatINR(subtotal)}</strong></td>
          </tr>
          <tr style="background:#f0fdf4;font-weight:700;">
            <td colspan="4"><strong>Material Goods Subtotal</strong></td>
            <td></td>
            <td><strong style="color:#059669;font-size:16px;">${db.formatINR(subtotal)}</strong></td>
          </tr>
        `;
      };
      renderCartSummary();

      catalogTable.querySelectorAll("tbody tr").forEach((row) => {
        const cells = row.querySelectorAll("td");
        const input = row.querySelector("input");
        const btn = row.querySelector("button");
        if (!input || cells.length < 5) return;

        const sku = cells[0].textContent.trim();
        const desc = cells[1].textContent.trim();
        const originLabel = cells[2].textContent.trim();
        const originCode = originLabel.split(" ")[0].trim();
        const avail =
          parseInt(cells[3].textContent.replace(/\D/g, ""), 10) || 0;
        const price = db.parseINR(cells[4].textContent);

        const updateFromRow = () => {
          const qty = parseInt(input.value, 10) || 0;
          if (qty > avail) {
            input.classList.add("is-invalid");
            if (window.showToast)
              window.showToast(
                `Rule 6 Guard: Requested ${qty} exceeds available ${avail} units!`,
                "warn",
              );
            return;
          }
          input.classList.remove("is-invalid");
          if (qty > 0) {
            activeCart = {
              sku,
              description: desc,
              originCode,
              originLabel,
              units: qty,
              unitPrice: price,
            };
            renderCartSummary();
          }
        };

        input.addEventListener("input", updateFromRow);
        if (btn) {
          btn.classList.remove("btn-toast-trigger");
          btn.addEventListener("click", () => {
            if (!parseInt(input.value, 10)) input.value = "50";
            updateFromRow();
            if (window.showToast)
              window.showToast(
                `Selected ${input.value} units of ${sku} for quotation!`,
                "success",
              );
          });
        }
      });
    }

    // --- 3. QUOTATION FINALIZATION & DYNAMIC FINANCE DISCOUNT LINK (ISSUE 7) ---
    if (discInput && calcDiscInput) {
      let activeCust = {
        name: "Rajesh Traders",
        city: "Lucknow, UP",
        distanceKm: 460,
      };
      let activeCart = {
        sku: "IND-FLNG-50",
        description: "Flange Coupling 50mm",
        originCode: "WH-MRT-02",
        units: 250,
        unitPrice: 340.0,
      };
      try {
        const c = JSON.parse(localStorage.getItem("finlogix_active_customer"));
        if (c && c.name) activeCust = c;
        const k = JSON.parse(localStorage.getItem("finlogix_cart"));
        if (k && k.sku) activeCart = k;
      } catch (e) {}

      const liveInvItem =
        db
          .getInventory(activeCart.originCode)
          .find((i) => i.sku === activeCart.sku) ||
        db.getInventory().find((i) => i.sku === activeCart.sku);
      if (liveInvItem) {
        activeCart.unitPrice =
          Number(liveInvItem.catalogPrice) || activeCart.unitPrice;
      }
      const unitLandedCost = liveInvItem
        ? Number(liveInvItem.landedCost) || 160
        : 160;

      const thresh = db.getFacilityThreshold(activeCart.originCode) || {
        maxDiscountPct: 4.0,
      };
      const maxAllowedDisc = Number(thresh.maxDiscountPct);

      const quotaInput = document.getElementById("sales-quota");
      if (quotaInput) {
        quotaInput.value = `${maxAllowedDisc.toFixed(1)}% (Finance Policy Cap for ${activeCart.originCode})`;
      }

      const discCard = discInput.closest(".card");
      const discHeaderBadge = discCard?.querySelector(".card-header .badge");
      const discDesc = discCard?.querySelector(".card-desc");
      if (discHeaderBadge) {
        discHeaderBadge.textContent = `Warehouse Cap (${activeCart.originCode}): ${maxAllowedDisc.toFixed(1)}%`;
      }
      if (discDesc) {
        discDesc.textContent = `Discounts within the Finance policy limit (up to ${maxAllowedDisc.toFixed(1)}% for ${activeCart.originCode}) are auto-approved. Exceeding this cap triggers Senior Manager authorization.`;
      }

      const materialSubtotal = activeCart.units * activeCart.unitPrice;
      const freightCharge = 5520.0;
      const grossTotal = materialSubtotal + freightCharge;

      const summaryTableBody = document.querySelector(
        ".workspace .card table tbody",
      );
      if (summaryTableBody) {
        summaryTableBody.innerHTML = `
          <tr>
            <td><strong>${window.escapeHTML(activeCart.sku)} (${window.escapeHTML(activeCart.description)})</strong></td>
            <td>${window.escapeHTML(activeCart.originCode)}</td>
            <td>${activeCart.units} units</td>
            <td>${db.formatINR(activeCart.unitPrice)} / unit</td>
            <td>${db.formatINR(materialSubtotal)}</td>
          </tr>
          <tr>
            <td><strong>Estimated Freight Charge</strong></td>
            <td>${window.escapeHTML(activeCart.originCode)} &rarr; ${window.escapeHTML(activeCust.city)}</td>
            <td>1.25 Tonnes</td>
            <td>₹12.00 / km / tonne</td>
            <td>${db.formatINR(freightCharge)}</td>
          </tr>
          <tr style="background:#f8fafc;font-weight:700;">
            <td colspan="4">Gross Order Total (Goods + Estimated Freight)</td>
            <td><strong>${db.formatINR(grossTotal)}</strong></td>
          </tr>
        `;
      }

      const warnBox = discCard?.querySelector(".alert-box");
      const finalAmountSpan = discCard?.querySelector(
        "div[style*='border-top'] span",
      );

      const updateDiscountPreview = () => {
        const discPct =
          parseFloat(String(discInput.value).replace("%", "")) || 0;
        const discAmt = (materialSubtotal * discPct) / 100;
        const netPayable = grossTotal - discAmt;
        const totalCOGS = activeCart.units * unitLandedCost + freightCharge;
        const realizedMarginPct =
          netPayable > 0 ? ((netPayable - totalCOGS) / netPayable) * 100 : 0;

        calcDiscInput.value = db.formatINR(discAmt);
        if (finalAmountSpan) {
          finalAmountSpan.textContent = `Final Net Payable: ${db.formatINR(netPayable)} (Realized Margin: ${realizedMarginPct.toFixed(1)}%)`;
        }

        const exceedsCap = discPct > maxAllowedDisc;
        discInput.style.color = exceedsCap ? "#b45309" : "#059669";

        if (warnBox) {
          if (exceedsCap) {
            warnBox.className = "alert-box alert-warn";
            warnBox.style.background = "";
            warnBox.style.borderColor = "";
            warnBox.style.color = "";
            warnBox.querySelector("strong").textContent =
              `Manager Approval Required: ${discPct.toFixed(1)}% Discount Exceeds ${maxAllowedDisc.toFixed(1)}% Finance Cap`;
            warnBox.querySelector("p").innerHTML =
              `You entered a <strong>${discPct.toFixed(1)}% discount</strong> for <strong>${window.escapeHTML(activeCust.name)}</strong>. Because this exceeds the <strong>${maxAllowedDisc.toFixed(1)}%</strong> threshold set in Finance &amp; Accounting for ${window.escapeHTML(activeCart.originCode)}, Senior Manager approval is required (Projected Margin: <strong>${realizedMarginPct.toFixed(1)}%</strong>).`;
          } else {
            warnBox.className = "alert-box";
            warnBox.style.background = "#f0fdf4";
            warnBox.style.borderColor = "#059669";
            warnBox.style.color = "#064e3b";
            warnBox.querySelector("strong").textContent =
              `Auto-Approved: ${discPct.toFixed(1)}% Discount Within ${maxAllowedDisc.toFixed(1)}% Finance Policy Cap`;
            warnBox.querySelector("p").innerHTML =
              `This discount complies with the ${window.escapeHTML(activeCart.originCode)} threshold (${maxAllowedDisc.toFixed(1)}%) configured in Finance &amp; Accounting and maintains a healthy <strong>${realizedMarginPct.toFixed(1)}% net margin</strong>.`;
          }
        }
      };

      discInput.addEventListener("input", updateDiscountPreview);
      updateDiscountPreview();

      const btnSubmitQuoteApproval = document.getElementById(
        "btn-submit-quote-approval",
      );
      if (btnSubmitQuoteApproval) {
        btnSubmitQuoteApproval.addEventListener("click", () => {
          const discPct =
            parseFloat(String(discInput.value).replace("%", "")) || 0;
          const fullCustomer = db
            .getCustomers()
            .find((c) => c.name === activeCust.name);
          const creditLimit = fullCustomer
            ? Number(fullCustomer.creditLimit)
            : 500000;
          const existingExposure = db
            .getQuotations()
            .filter(
              (q) =>
                q.customer.startsWith(activeCust.name) &&
                !q.status.includes("Rejected"),
            )
            .reduce(
              (sum, q) => sum + Number(q.netValue || q.grossValue || 0),
              0,
            );
          const projectedNet = grossTotal - (materialSubtotal * discPct) / 100;

          if (existingExposure + projectedNet > creditLimit) {
            if (window.showToast) {
              window.showToast(
                `Credit Limit Breach: ${activeCust.name}'s total exposure (${db.formatINR(existingExposure + projectedNet, false)}) exceeds approved limit of ${db.formatINR(creditLimit, false)}!`,
                "error",
              );
            }
            return;
          }

          const quote = db.createSalesQuote(
            {
              customer: `${activeCust.name}, ${activeCust.city}`,
              sku: activeCart.sku,
              units: activeCart.units,
              materialCost: materialSubtotal,
              freightCost: freightCharge,
              grossValue: grossTotal,
              discountPct: discPct,
              originCode: activeCart.originCode,
            },
            currentUser,
          );
          if (window.showToast) {
            window.showToast(
              `Quotation ${quote.id} saved (${quote.status})!`,
              "success",
            );
          }
        });
      }

      const btnFinalizeSalesOrder = document.getElementById(
        "btn-finalize-sales-order",
      );
      if (btnFinalizeSalesOrder) {
        btnFinalizeSalesOrder.addEventListener("click", () => {
          try {
            const res = db.dispatchSalesOrder("#SQ-118");
            if (window.showToast) {
              window.showToast(
                `Sales Order ${res.transportOrder.id} dispatched! Deducted ${res.quote.units} units from ${res.quote.originCode}.`,
                "success",
              );
            }
          } catch (err) {
            if (window.showToast) window.showToast(err.message, "error");
          }
        });
      }
    }

    // --- 4. SALES QUOTES PIPELINE TABLE ---
    function renderQuotesTable() {
      if (!quotesTableBody) return;
      const quotes = db.getQuotations();
      quotesTableBody.innerHTML = quotes
        .map(
          (quote) => `
        <tr data-sq-id="${window.escapeHTML(quote.id)}">
          <td><strong>${window.escapeHTML(quote.id)}</strong></td>
          <td>${window.escapeHTML(quote.customer)}</td>
          <td><code>${window.escapeHTML(quote.sku)}</code></td>
          <td>${window.escapeHTML(String(quote.units))} units</td>
          <td><strong>${db.formatINR(quote.netValue || quote.grossValue, false)}</strong></td>
          <td><span class="badge ${parseFloat(quote.discountPct) > 5 ? "badge-warn" : "badge-success"}">${window.escapeHTML(String(quote.discountPct))}%</span></td>
          <td>
            <span class="badge ${
              quote.status.includes("Auto-Approved") ||
              quote.status === "Approved"
                ? "badge-success"
                : quote.status.includes("Dispatched")
                  ? "badge-muted"
                  : quote.status === "Rejected"
                    ? "badge-danger"
                    : "badge-warn"
            }">${window.escapeHTML(quote.status)}</span>
          </td>
          <td>
            <div style="display:flex;gap:4px;align-items:center;">
              ${
                quote.status.includes("Auto-Approved") ||
                quote.status === "Approved"
                  ? `<button type="button" class="btn btn-primary btn-sm btn-dispatch-quote" data-sq-id="${window.escapeHTML(quote.id)}">Dispatch</button>`
                  : `<a href="quotation.html" class="btn btn-secondary btn-sm">Inspect &rarr;</a>`
              }
              <button type="button" class="btn-table-del btn-delete-quote" data-sq-id="${window.escapeHTML(quote.id)}">&times; Delete</button>
            </div>
          </td>
        </tr>
      `,
        )
        .join("");

      quotesTableBody.querySelectorAll(".btn-dispatch-quote").forEach((btn) => {
        btn.addEventListener("click", () => {
          const sqId = btn.getAttribute("data-sq-id");
          try {
            const res = db.dispatchSalesOrder(sqId);
            renderQuotesTable();
            if (window.showToast) {
              window.showToast(
                `Dispatched ${sqId} as ${res.transportOrder.id}! Inventory deducted.`,
                "success",
              );
            }
          } catch (err) {
            if (window.showToast) window.showToast(err.message, "error");
          }
        });
      });

      quotesTableBody.querySelectorAll(".btn-delete-quote").forEach((btn) => {
        btn.addEventListener("click", () => {
          const sqId = btn.getAttribute("data-sq-id");
          if (db.deleteQuotation(sqId)) {
            renderQuotesTable();
            if (window.showToast)
              window.showToast(`Quotation ${sqId} deleted.`, "info");
          }
        });
      });
    }

    if (quotesTableBody) renderQuotesTable();

    // --- 5. STOCK LOOKUP WITH RBAC CONFIDENTIALITY ---
    if (salesStockTableBody) {
      const inv = db.getInventory();
      const showConfidential = currentUser && currentUser.level <= 2;
      salesStockTableBody.innerHTML = inv
        .map(
          (i) => `
        <tr>
          <td><strong>${window.escapeHTML(i.sku)}</strong></td>
          <td>${window.escapeHTML(i.description)}</td>
          <td>${window.escapeHTML(i.facility)} (${window.escapeHTML(i.facilityCode)})</td>
          <td><strong>${window.escapeHTML(String(i.available))} units</strong></td>
          <td>${showConfidential ? `<strong>${db.formatINR(i.landedCost)}</strong>` : '<span class="badge badge-muted">Confidential (Finance Only)</span>'}</td>
          <td>${showConfidential ? '<span class="badge badge-success">~22.4% Margin</span>' : '<span class="badge badge-muted">Confidential (Finance Only)</span>'}</td>
        </tr>
      `,
        )
        .join("");
    }
  });
})();
