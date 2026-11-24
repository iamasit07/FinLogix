/**
 * FinLogix — Commercial Sales & Order Fulfillment Controller
 * Module: sales.js
 *
 * Responsibilities:
 * 1. Sales Dashboard KPIs (Revenue, Pipeline Exposure, Discount Cap)
 * 2. Customer Directory: B2B Accounts (Credit Checks) & Walk-In Cash Buyers
 * 3. Inventory Item Selection from Single Shop Godown (Rule 6: Non-Negative Guard)
 * 4. Quotation Finalization: Delivery Mode ("Shop Pickup — ₹0" vs "Local Delivery") & Delivery Charge
 * 5. Dynamic Store Policy Discount Caps (db.getShopPolicy().maxDiscountPct)
 * 6. Sales Order Lifecycle (AUTO_APPROVED, PENDING_APPROVAL, COMPLETED with Stock Deduction)
 * 7. Stock Lookup with Role-Based Landed Cost & Margin Confidentiality
 */
(function () {
  "use strict";

  if (window.FinLogixSalesLoaded) return;
  window.FinLogixSalesLoaded = true;

  document.addEventListener("DOMContentLoaded", function () {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();
    const policy = db.getShopPolicy();

    // ───────────────────────────────────────────────────────────────────────
    // 1. SALES OVERVIEW (index.html)
    // ───────────────────────────────────────────────────────────────────────
    const kpiCompleted = document.getElementById("kpi-sales-completed");
    const kpiCompletedCount = document.getElementById("kpi-sales-count");
    const kpiPipeline = document.getElementById("kpi-sales-pipeline");
    const kpiPipelineCount = document.getElementById("kpi-pipeline-count");
    const kpiDiscCap = document.getElementById("kpi-sales-disc-cap");
    const kpiPending = document.getElementById("kpi-sales-pending");
    const cardPendingBadge = document.getElementById("card-pending-badge");

    if (kpiCompleted && kpiPipeline && kpiDiscCap && kpiPending) {
      const orders = db.getSalesOrders();
      const completedOrders = orders.filter(function (o) {
        return o.status === "COMPLETED";
      });
      const completedRev = completedOrders.reduce(function (sum, o) {
        return sum + (Number(o.netPayable) || 0);
      }, 0);

      const pipelineOrders = orders.filter(function (o) {
        return (
          o.status === "PENDING_APPROVAL" ||
          o.status === "AUTO_APPROVED" ||
          o.status === "APPROVED"
        );
      });
      const pipelineVal = pipelineOrders.reduce(function (sum, o) {
        return sum + (Number(o.netPayable) || 0);
      }, 0);

      const pendingCount = orders.filter(function (o) {
        return o.status === "PENDING_APPROVAL";
      }).length;

      kpiCompleted.textContent = db.formatINR(completedRev);
      if (kpiCompletedCount) {
        kpiCompletedCount.textContent = `${completedOrders.length} Orders Completed`;
      }
      kpiPipeline.textContent = db.formatINR(pipelineVal);
      if (kpiPipelineCount) {
        kpiPipelineCount.textContent = `${pipelineOrders.length} Active in Pipeline`;
      }
      kpiDiscCap.textContent = `${policy.maxDiscountPct.toFixed(1)}% Max`;
      kpiPending.textContent = `${pendingCount} Quote${pendingCount !== 1 ? "s" : ""}`;

      if (cardPendingBadge) {
        cardPendingBadge.textContent =
          pendingCount > 0
            ? `${pendingCount} Awaiting Sign-Off`
            : `${orders.length} Total Orders`;
      }
    }

    // ───────────────────────────────────────────────────────────────────────
    // 2. STEP 1: CUSTOMER SELECTION & ONBOARDING (customer.html)
    // ───────────────────────────────────────────────────────────────────────
    const customerTableBody = document.querySelector("#customer-table tbody");
    const formAddCustomer = document.getElementById("form-add-customer");
    const custTypeSelect = document.getElementById("cust-new-type");
    const groupCustGstin = document.getElementById("group-cust-gstin");
    const groupCustLimit = document.getElementById("group-cust-limit");
    const selectedCustomerSummary = document.getElementById("selected-customer-summary");

    function renderCustomerTable() {
      if (!customerTableBody) return;
      const customers = db.getCustomers();

      let activeCust = null;
      try {
        activeCust = JSON.parse(localStorage.getItem("finlogix_active_customer"));
      } catch (e) {}

      // If no valid active customer, pick the first
      if (
        (!activeCust || !customers.some(function (c) { return c.customerId === activeCust.customerId; })) &&
        customers.length > 0
      ) {
        activeCust = customers[0];
        localStorage.setItem("finlogix_active_customer", JSON.stringify(activeCust));
      }

      customerTableBody.innerHTML = customers
        .map(function (c) {
          const isSelected = activeCust && activeCust.customerId === c.customerId;
          const isWalkIn = c.customerType === "WALK_IN";
          const exposure = isWalkIn ? 0 : db.getCustomerExposure(c.customerId);
          const limitDisplay = isWalkIn ? "N/A (Cash)" : db.formatINR(c.creditLimit);
          const exposureDisplay = isWalkIn ? "₹0.00" : db.formatINR(exposure);

          return `
            <tr class="clickable-row" style="${isSelected ? "background:#ecfdf5;outline:2px solid #059669;" : ""}" data-cust-id="${window.escapeHTML(c.customerId)}">
              <td>
                <input type="radio" name="customer-radio" ${isSelected ? "checked" : ""} />
              </td>
              <td><strong>${window.escapeHTML(c.companyName || c.customerName)}</strong></td>
              <td>
                <span class="badge ${isWalkIn ? "badge-muted" : "badge-success"}">
                  ${isWalkIn ? "Walk-In Cash" : "B2B Account"}
                </span>
              </td>
              <td>${window.escapeHTML(c.contactPerson || "Manager")} &bull; ${window.escapeHTML(c.phone || c.contactPhone || "")}</td>
              <td>${window.escapeHTML(c.city || "Local")}</td>
              <td><code>${window.escapeHTML(c.gstin || "—")}</code></td>
              <td><strong>${limitDisplay}</strong></td>
              <td><span style="color:${exposure > (c.creditLimit || 0) * 0.8 ? "#be123c" : "inherit"};">${exposureDisplay}</span></td>
              <td><span class="badge badge-success">${window.escapeHTML(c.status || "ACTIVE")}</span></td>
            </tr>
          `;
        })
        .join("");

      if (selectedCustomerSummary && activeCust) {
        const isWalkIn = activeCust.customerType === "WALK_IN";
        selectedCustomerSummary.innerHTML = `Selected: <strong>${window.escapeHTML(activeCust.companyName || activeCust.customerName)}</strong> (${isWalkIn ? "Walk-In Cash Buyer" : activeCust.city || "B2B Institutional"})`;
      }

      // Attach row selection
      customerTableBody.querySelectorAll("tr.clickable-row").forEach(function (row) {
        row.addEventListener("click", function () {
          const cid = row.getAttribute("data-cust-id");
          const picked = customers.find(function (c) {
            return c.customerId === cid;
          });
          if (picked) {
            localStorage.setItem("finlogix_active_customer", JSON.stringify(picked));
            renderCustomerTable();
          }
        });
      });
    }

    if (customerTableBody) renderCustomerTable();

    // Toggle GSTIN / Credit fields based on customer type
    if (custTypeSelect && groupCustGstin && groupCustLimit) {
      custTypeSelect.addEventListener("change", function () {
        const isWalkIn = custTypeSelect.value === "WALK_IN";
        groupCustGstin.style.display = isWalkIn ? "none" : "block";
        groupCustLimit.style.display = isWalkIn ? "none" : "block";
      });
    }

    if (formAddCustomer) {
      formAddCustomer.addEventListener("submit", function (e) {
        e.preventDefault();
        const typeVal = custTypeSelect ? custTypeSelect.value : "B2B";
        const nameVal = document.getElementById("cust-new-name")?.value.trim();
        const contactVal = document.getElementById("cust-new-contact")?.value.trim();
        const phoneVal = document.getElementById("cust-new-phone")?.value.trim();
        const cityVal = document.getElementById("cust-new-city")?.value.trim();
        const gstinVal = document.getElementById("cust-new-gstin")?.value.trim().toUpperCase();
        const limitVal = parseFloat(document.getElementById("cust-new-limit")?.value) || 0;

        if (!nameVal) {
          if (window.showToast) window.showToast("Please enter a customer or institution name.", "error");
          return;
        }

        if (typeVal === "B2B") {
          if (gstinVal && window.validateGSTIN && !window.validateGSTIN(gstinVal)) {
            if (window.showToast) window.showToast("Invalid GSTIN format (15 characters expected).", "error");
            return;
          }
        }

        const newCust = db.addCustomer({
          companyName: nameVal,
          customerName: nameVal,
          customerType: typeVal,
          contactPerson: contactVal || "Manager",
          phone: phoneVal || "",
          contactPhone: phoneVal || "",
          city: cityVal || "Sports City",
          gstin: typeVal === "B2B" ? (gstinVal || "09AABCV4821M1Z5") : null,
          creditLimit: typeVal === "B2B" ? (limitVal || 100000) : 0,
          status: "ACTIVE",
        });

        localStorage.setItem("finlogix_active_customer", JSON.stringify(newCust));
        renderCustomerTable();
        formAddCustomer.reset();
        window.location.hash = "";

        if (window.showToast) {
          window.showToast(`Customer ${newCust.companyName || newCust.customerName} added & selected!`, "success");
        }
      });
    }

    // ───────────────────────────────────────────────────────────────────────
    // 3. STEP 2: CHOOSE SPORTS ITEMS (items.html)
    // ───────────────────────────────────────────────────────────────────────
    const catalogTable = document.getElementById("catalog-items-table");
    const cartTableBody = document.querySelector("#cart-items-table tbody");
    const cartItemsCount = document.getElementById("cart-items-count");
    const cartSummaryText = document.getElementById("cart-summary-text");
    const stepCustomerName = document.getElementById("step-customer-name");

    if (catalogTable && cartTableBody) {
      // Hydrate step 1 label
      let activeCustomer = null;
      try {
        activeCustomer = JSON.parse(localStorage.getItem("finlogix_active_customer"));
      } catch (e) {}
      if (stepCustomerName && activeCustomer) {
        stepCustomerName.textContent = `Customer: ${activeCustomer.companyName || activeCustomer.customerName}`;
      }

      // Load cart items or initialize with default
      let cartItems = [];
      try {
        const savedCart = JSON.parse(localStorage.getItem("finlogix_cart"));
        if (Array.isArray(savedCart)) cartItems = savedCart;
      } catch (e) {}

      if (cartItems.length === 0) {
        // Default seed cart item
        const p1 = db.getProducts()[0];
        if (p1) {
          cartItems = [
            {
              productId: p1.productId,
              skuCode: p1.skuCode,
              productName: p1.productName,
              quantity: 5,
              unitSellingPrice: p1.sellingPrice,
              landedCost: p1.landedCost,
            },
          ];
        }
      }

      function renderCart() {
        localStorage.setItem("finlogix_cart", JSON.stringify(cartItems));

        let totalQty = 0;
        let subtotal = 0;

        if (cartItems.length === 0) {
          cartTableBody.innerHTML = `
            <tr>
              <td colspan="5" style="text-align:center;padding:20px;color:#64748b;">
                No items added to order cart yet. Specify quantities in the catalog above.
              </td>
            </tr>
          `;
        } else {
          cartTableBody.innerHTML =
            cartItems
              .map(function (item, idx) {
                const lineTotal = item.quantity * item.unitSellingPrice;
                totalQty += item.quantity;
                subtotal += lineTotal;

                return `
                  <tr>
                    <td><strong>${window.escapeHTML(item.skuCode)}</strong></td>
                    <td>${window.escapeHTML(item.productName)}</td>
                    <td><strong>${item.quantity} units</strong></td>
                    <td>${db.formatINR(item.unitSellingPrice)}</td>
                    <td><strong>${db.formatINR(lineTotal)}</strong></td>
                  </tr>
                `;
              })
              .join("") +
            `
              <tr style="background:#f0fdf4;font-weight:700;">
                <td colspan="3"><strong>Material Goods Subtotal</strong></td>
                <td>—</td>
                <td><strong style="color:#059669;font-size:16px;">${db.formatINR(subtotal)}</strong></td>
              </tr>
            `;
        }

        if (cartItemsCount) {
          cartItemsCount.textContent = `${cartItems.length} Product${cartItems.length !== 1 ? "s" : ""} Selected`;
        }
        if (cartSummaryText) {
          cartSummaryText.innerHTML = `${totalQty} units &bull; Subtotal: <strong>${db.formatINR(subtotal)}</strong>`;
        }
      }

      function renderCatalog() {
        const products = db.getProducts();
        const tbody = catalogTable.querySelector("tbody");
        if (!tbody) return;

        tbody.innerHTML = products
          .map(function (p) {
            const inCart = cartItems.find(function (c) {
              return c.productId === p.productId;
            });
            const currentQty = inCart ? inCart.quantity : 0;
            const isAdded = currentQty > 0;

            return `
              <tr style="${isAdded ? "background:#ecfdf5;" : ""}">
                <td><strong>${window.escapeHTML(p.skuCode)}</strong></td>
                <td>${window.escapeHTML(p.productName)}</td>
                <td>${window.escapeHTML(p.brand || "")} &bull; ${window.escapeHTML(p.sportCategory || "")}</td>
                <td><strong>${p.availableQty} ${window.escapeHTML(p.unitOfMeasure || "units")}</strong></td>
                <td>${db.formatINR(p.sellingPrice)}</td>
                <td>
                  <input class="form-control item-order-qty" data-product-id="${window.escapeHTML(p.productId)}" type="number" min="0" max="${p.availableQty}" value="${currentQty > 0 ? currentQty : ""}" placeholder="0" style="width:85px;font-weight:700;" />
                </td>
                <td>
                  <button type="button" class="btn ${isAdded ? "btn-secondary" : "btn-primary"} btn-sm btn-update-cart" data-product-id="${window.escapeHTML(p.productId)}">
                    ${isAdded ? "Update" : "+ Add"}
                  </button>
                </td>
              </tr>
            `;
          })
          .join("");

        // Wire inputs and buttons
        tbody.querySelectorAll(".btn-update-cart").forEach(function (btn) {
          btn.addEventListener("click", function () {
            const pid = btn.getAttribute("data-product-id");
            const row = btn.closest("tr");
            const inp = row.querySelector(".item-order-qty");
            const p = db.getProduct(pid);
            if (!p || !inp) return;

            let qty = parseInt(inp.value, 10) || 0;
            if (qty <= 0 && !cartItems.some(function (c) { return c.productId === pid; })) {
              qty = 1;
              inp.value = "1";
            }

            if (qty > p.availableQty) {
              qty = p.availableQty;
              inp.value = String(qty);
              if (window.showToast) {
                window.showToast(`Rule 6 Non-Negative Guard: Capped at maximum available ${p.availableQty} units.`, "warn");
              }
            }

            const existingIdx = cartItems.findIndex(function (c) {
              return c.productId === pid;
            });

            if (qty > 0) {
              const cartEntry = {
                productId: p.productId,
                skuCode: p.skuCode,
                productName: p.productName,
                quantity: qty,
                unitSellingPrice: p.sellingPrice,
                landedCost: p.landedCost,
              };
              if (existingIdx >= 0) {
                cartItems[existingIdx] = cartEntry;
              } else {
                cartItems.push(cartEntry);
              }
            } else if (existingIdx >= 0) {
              cartItems.splice(existingIdx, 1);
            }

            renderCart();
            renderCatalog();

            if (window.showToast) {
              window.showToast(`Updated order cart for ${p.skuCode}!`, "success");
            }
          });
        });
      }

      renderCart();
      renderCatalog();
    }

    // ───────────────────────────────────────────────────────────────────────
    // 4. STEP 3: QUOTATION, DELIVERY MODE & DISCOUNT (quotation.html)
    // ───────────────────────────────────────────────────────────────────────
    const quoteSummaryTableBody = document.querySelector("#quote-summary-table tbody");
    const discInput = document.getElementById("sales-req-disc");
    const calcDiscInput = document.getElementById("sales-calc-disc");
    const deliveryModeSelect = document.getElementById("sales-delivery-mode");
    const deliveryChargeInput = document.getElementById("sales-delivery-charge");
    const btnSubmitQuoteApproval = document.getElementById("btn-submit-quote-approval");
    const quoteDiscWarn = document.getElementById("quote-disc-warn");
    const finalNetPayableText = document.getElementById("final-net-payable-text");
    const finalMarginText = document.getElementById("final-margin-text");
    const creditStatusBanner = document.getElementById("credit-status-banner");
    const creditStatusText = document.getElementById("credit-status-text");
    const creditStatusPill = document.getElementById("credit-status-pill");

    if (quoteSummaryTableBody && discInput && calcDiscInput) {
      let activeCustomer = null;
      let activeCart = [];

      try {
        activeCustomer = JSON.parse(localStorage.getItem("finlogix_active_customer"));
        activeCart = JSON.parse(localStorage.getItem("finlogix_cart")) || [];
      } catch (e) {}

      // Fallback customer
      if (!activeCustomer) {
        activeCustomer = db.getCustomers()[0];
      }

      // Step indicators
      const stepCustLabel = document.getElementById("step-cust-label");
      const stepItemsLabel = document.getElementById("step-items-label");
      const quoteHeaderTitle = document.getElementById("quote-header-title");
      const customerTypeBadge = document.getElementById("customer-type-badge");
      const salesQuotaInput = document.getElementById("sales-quota");
      const discPolicyBadge = document.getElementById("disc-policy-badge");

      if (stepCustLabel && activeCustomer) {
        stepCustLabel.textContent = `Customer: ${activeCustomer.companyName || activeCustomer.customerName}`;
      }
      if (quoteHeaderTitle && activeCustomer) {
        quoteHeaderTitle.innerHTML = `Commercial Quotation &bull; ${window.escapeHTML(activeCustomer.companyName || activeCustomer.customerName)}`;
      }
      if (customerTypeBadge && activeCustomer) {
        const isWalkIn = activeCustomer.customerType === "WALK_IN";
        customerTypeBadge.textContent = isWalkIn ? "Walk-In Retail" : "B2B Institution";
        customerTypeBadge.className = `badge ${isWalkIn ? "badge-muted" : "badge-success"}`;
      }

      // Max discount from shop policy
      const maxDiscountPct = policy.maxDiscountPct !== undefined ? policy.maxDiscountPct : 5.0;
      if (salesQuotaInput) {
        salesQuotaInput.value = `${maxDiscountPct.toFixed(1)}% (Store Policy Cap)`;
      }
      if (discPolicyBadge) {
        discPolicyBadge.textContent = `Store Policy Cap: ${maxDiscountPct.toFixed(1)}%`;
      }

      // Render summary items
      let materialSubtotal = 0;
      let totalUnits = 0;
      let totalCOGS = 0;

      quoteSummaryTableBody.innerHTML = activeCart
        .map(function (item) {
          const lineTotal = item.quantity * item.unitSellingPrice;
          materialSubtotal += lineTotal;
          totalUnits += item.quantity;
          totalCOGS += item.quantity * (item.landedCost || 0);

          return `
            <tr>
              <td><strong>${window.escapeHTML(item.skuCode)} &bull; ${window.escapeHTML(item.productName)}</strong></td>
              <td>${item.quantity} units</td>
              <td>${db.formatINR(item.unitSellingPrice)}</td>
              <td><strong>${db.formatINR(lineTotal)}</strong></td>
            </tr>
          `;
        })
        .join("") +
        `
          <tr style="background:#f8fafc;font-weight:700;">
            <td colspan="3">Material Goods Subtotal</td>
            <td><strong>${db.formatINR(materialSubtotal)}</strong></td>
          </tr>
        `;

      if (stepItemsLabel) {
        stepItemsLabel.textContent = `Items: ${totalUnits} Units Selected`;
      }

      // Handle Walk-In customer delivery mode constraints
      if (activeCustomer && activeCustomer.customerType === "WALK_IN" && deliveryModeSelect) {
        deliveryModeSelect.value = "SHOP_PICKUP";
        deliveryModeSelect.disabled = true;
        if (deliveryChargeInput) {
          deliveryChargeInput.value = "0";
          deliveryChargeInput.disabled = true;
        }
      } else if (deliveryModeSelect) {
        deliveryModeSelect.disabled = false;
      }

      // Delivery mode change handler
      if (deliveryModeSelect && deliveryChargeInput) {
        deliveryModeSelect.addEventListener("change", function () {
          if (deliveryModeSelect.value === "SHOP_PICKUP") {
            deliveryChargeInput.value = "0";
            deliveryChargeInput.disabled = true;
          } else {
            deliveryChargeInput.disabled = false;
            if (parseFloat(deliveryChargeInput.value) <= 0) {
              deliveryChargeInput.value = "350";
            }
          }
          updateQuotationMath();
        });
      }

      if (deliveryChargeInput) {
        deliveryChargeInput.addEventListener("input", updateQuotationMath);
      }
      discInput.addEventListener("input", updateQuotationMath);

      function updateQuotationMath() {
        const discPct = parseFloat(discInput.value) || 0;
        const discAmount = (materialSubtotal * discPct) / 100;
        const deliveryCharge =
          deliveryModeSelect?.value === "SHOP_PICKUP"
            ? 0
            : parseFloat(deliveryChargeInput?.value) || 0;

        const netPayable = Math.max(0, materialSubtotal - discAmount + deliveryCharge);
        calcDiscInput.value = db.formatINR(discAmount);

        // Realized margin
        const grossProfit = netPayable - totalCOGS;
        const marginPct = netPayable > 0 ? (grossProfit / netPayable) * 100 : 0;

        if (finalNetPayableText) {
          finalNetPayableText.textContent = `Net Payable: ${db.formatINR(netPayable)}`;
        }
        if (finalMarginText) {
          if (currentUser.level <= 2) {
            finalMarginText.innerHTML = `Material: ${db.formatINR(materialSubtotal)} &minus; Discount: ${db.formatINR(discAmount)} + Delivery: ${db.formatINR(deliveryCharge)} &bull; <strong>Projected Margin: ${marginPct.toFixed(1)}%</strong>`;
          } else {
            finalMarginText.innerHTML = `Material: ${db.formatINR(materialSubtotal)} &minus; Discount: ${db.formatINR(discAmount)} + Delivery: ${db.formatINR(deliveryCharge)} &bull; <strong>Projected Margin: [Confidential — L1/L2 Only]</strong>`;
          }
        }

        // Quota breach warning
        const exceedsCap = discPct > maxDiscountPct;
        discInput.style.color = exceedsCap ? "#b45309" : "#059669";

        if (quoteDiscWarn) {
          if (exceedsCap) {
            quoteDiscWarn.style.display = "block";
            const titleEl = document.getElementById("disc-warn-title");
            const textEl = document.getElementById("disc-warn-text");
            if (titleEl) {
              titleEl.textContent = `⚠ Manager Approval Required: ${discPct.toFixed(1)}% Discount Exceeds ${maxDiscountPct.toFixed(1)}% Store Cap`;
            }
            if (textEl) {
              const marginStr = currentUser.level <= 2 ? ` Realized Margin: <strong>${marginPct.toFixed(1)}%</strong>.` : "";
              textEl.innerHTML = `Offering a <strong>${discPct.toFixed(1)}% discount</strong> to <strong>${window.escapeHTML(activeCustomer.companyName || activeCustomer.customerName)}</strong> exceeds the store policy limit of <strong>${maxDiscountPct.toFixed(1)}%</strong>. This order will be routed to the Shop Owner's Approvals Queue (Trigger: <code>DISCOUNT_CAP_EXCEEDED</code>).${marginStr}`;
            }
          } else {
            quoteDiscWarn.style.display = "none";
          }
        }

        // B2B Credit check
        if (activeCustomer && activeCustomer.customerType === "B2B" && creditStatusBanner) {
          creditStatusBanner.style.display = "block";
          const exposure = db.getCustomerExposure(activeCustomer.customerId);
          const limit = activeCustomer.creditLimit || 0;
          const totalAfterOrder = exposure + netPayable;
          const isBreached = totalAfterOrder > limit;

          if (creditStatusText) {
            creditStatusText.innerHTML = `Existing open exposure: <strong>${db.formatINR(exposure)}</strong> + Order: <strong>${db.formatINR(netPayable)}</strong> = <strong>${db.formatINR(totalAfterOrder)}</strong> (Approved Credit Limit: <strong>${db.formatINR(limit)}</strong>)`;
          }

          if (creditStatusPill) {
            if (isBreached) {
              creditStatusPill.className = "badge badge-danger";
              creditStatusPill.textContent = "Credit Limit Exceeded";
            } else {
              creditStatusPill.className = "badge badge-success";
              creditStatusPill.textContent = "Within Credit Limit";
            }
          }
        } else if (creditStatusBanner) {
          creditStatusBanner.style.display = "none";
        }
      }

      updateQuotationMath();

      // Submit Quotation / Order
      if (btnSubmitQuoteApproval) {
        btnSubmitQuoteApproval.addEventListener("click", function () {
          if (activeCart.length === 0) {
            if (window.showToast) window.showToast("Cannot create quote with zero items.", "error");
            return;
          }

          const discPct = parseFloat(discInput.value) || 0;
          const deliveryMode = deliveryModeSelect ? deliveryModeSelect.value : "SHOP_PICKUP";
          const deliveryCharge =
            deliveryMode === "SHOP_PICKUP"
              ? 0
              : parseFloat(deliveryChargeInput?.value) || 0;

          const soItems = activeCart.map(function (it) {
            return {
              productId: it.productId,
              quantity: it.quantity,
              unitSellingPrice: it.unitSellingPrice,
            };
          });

          try {
            const newOrder = db.createSalesOrder({
              customerId: activeCustomer.customerId,
              deliveryMode: deliveryMode,
              deliveryCharge: deliveryCharge,
              discountPct: discPct,
              remarks: `Counter order for ${activeCustomer.companyName || activeCustomer.customerName}`,
              items: soItems,
            });

            // Clear cart
            localStorage.removeItem("finlogix_cart");

            if (window.showToast) {
              const isPending = newOrder.status === "PENDING_APPROVAL";
              const msg = isPending
                ? `Quotation ${newOrder.orderNumber} created (PENDING APPROVAL)! Discount exceeds ${maxDiscountPct.toFixed(1)}% cap; routed to Shop Owner.`
                : `Sales Order ${newOrder.orderNumber} created and AUTO-APPROVED!`;
              window.showToast(msg, isPending ? "warn" : "success");
            }

            setTimeout(function () {
              window.location.href = "quotes.html";
            }, 600);
          } catch (err) {
            console.error("Sales Order Error:", err);
            if (window.showToast) {
              window.showToast(err.message, "error");
            }
          }
        });
      }
    }

    // ───────────────────────────────────────────────────────────────────────
    // 5. SALES QUOTES PIPELINE TABLE (quotes.html)
    // ───────────────────────────────────────────────────────────────────────
    const quotesTableBody = document.querySelector("#quotes-table tbody");
    const quotesCountBadge = document.getElementById("quotes-count-badge");

    function renderQuotesTable() {
      if (!quotesTableBody) return;
      const orders = db.getSalesOrders();

      if (quotesCountBadge) {
        quotesCountBadge.textContent = `${orders.length} Order${orders.length !== 1 ? "s" : ""} on File`;
      }

      if (orders.length === 0) {
        quotesTableBody.innerHTML = `
          <tr>
            <td colspan="9" style="text-align:center;padding:28px;color:#64748b;font-weight:600;">
              No sales orders or quotations generated yet.
            </td>
          </tr>
        `;
        return;
      }

      quotesTableBody.innerHTML = orders
        .map(function (order) {
          const cust = db.getCustomer(order.customerId);
          const custName = cust ? (cust.companyName || cust.customerName) : (order.customerName || "Customer");

          const itemSummary = (order.items || [])
            .map(function (it) {
              const p = db.getProduct(it.productId);
              return `${p ? p.skuCode : "SKU"} (${it.quantity})`;
            })
            .join(", ");

          const totalUnits = (order.items || []).reduce(function (sum, it) {
            return sum + (it.quantity || 0);
          }, 0);

          let statusBadge = '<span class="badge badge-warn">Pending Approval</span>';
          if (order.status === "AUTO_APPROVED") {
            statusBadge = '<span class="badge badge-success">Auto-Approved</span>';
          } else if (order.status === "APPROVED") {
            statusBadge = '<span class="badge badge-success">Approved</span>';
          } else if (order.status === "COMPLETED") {
            statusBadge = '<span class="badge badge-muted">Completed &bull; Dispatched</span>';
          } else if (order.status === "REJECTED") {
            statusBadge = '<span class="badge badge-danger">Rejected</span>';
          }

          const deliveryText =
            order.deliveryMode === "LOCAL_DELIVERY"
              ? `Local (+${db.formatINR(order.deliveryCharge)})`
              : "Shop Pickup (₹0)";

          let actionsHtml = "";
          if (order.status === "AUTO_APPROVED" || order.status === "APPROVED") {
            actionsHtml = `
              <button type="button" class="btn btn-primary btn-sm btn-dispatch-so" data-order-id="${window.escapeHTML(order.orderId)}">
                Complete Sale &rarr;
              </button>
            `;
          } else if (order.status === "PENDING_APPROVAL") {
            actionsHtml = '<span style="font-size:11px;color:#d97706;">In Owner Approval Queue</span>';
          } else if (order.status === "COMPLETED") {
            actionsHtml = '<span class="badge badge-muted">Stock Deducted ✓</span>';
          } else {
            actionsHtml = '<span class="badge badge-danger">—</span>';
          }

          const policy = db.getShopPolicy() || {};
          const maxDisc = policy.maxDiscountPct !== undefined ? policy.maxDiscountPct : 5.0;

          return `
            <tr data-order-id="${window.escapeHTML(order.orderId)}">
              <td><strong>${window.escapeHTML(order.orderNumber)}</strong></td>
              <td>${window.escapeHTML(custName)}</td>
              <td><code>${window.escapeHTML(itemSummary)}</code></td>
              <td>${totalUnits}</td>
              <td><span class="badge badge-muted">${window.escapeHTML(deliveryText)}</span></td>
              <td><strong>${db.formatINR(order.netPayable)}</strong></td>
              <td><span class="badge ${order.discountPct > maxDisc ? "badge-warn" : "badge-success"}">${order.discountPct.toFixed(1)}%</span></td>
              <td>${statusBadge}</td>
              <td>${actionsHtml}</td>
            </tr>
          `;
        })
        .join("");

      // Wire Complete Sale button
      quotesTableBody.querySelectorAll(".btn-dispatch-so").forEach(function (btn) {
        btn.addEventListener("click", function () {
          const oid = btn.getAttribute("data-order-id");
          try {
            const completed = db.completeSalesOrder(oid);
            if (completed) {
              renderQuotesTable();
              if (window.showToast) {
                window.showToast(
                  `Order ${completed.orderNumber} completed! Inventory stock deducted from godown.`,
                  "success",
                );
              }
              if (window.refreshTopbarBadges) window.refreshTopbarBadges();
            }
          } catch (err) {
            console.error("Order Completion Error:", err);
            if (window.showToast) window.showToast(err.message, "error");
          }
        });
      });
    }

    if (quotesTableBody) renderQuotesTable();

    // ───────────────────────────────────────────────────────────────────────
    // 6. STOCK LOOKUP WITH RBAC CONFIDENTIALITY (stock.html)
    // ───────────────────────────────────────────────────────────────────────
    const salesStockTableBody = document.querySelector("#sales-stock-table tbody");

    if (salesStockTableBody) {
      const products = db.getProducts();
      const showConfidential = currentUser && currentUser.level <= 2;

      salesStockTableBody.innerHTML = products
        .map(function (p) {
          const margin =
            p.sellingPrice > 0
              ? (((p.sellingPrice - p.landedCost) / p.sellingPrice) * 100).toFixed(1)
              : 0;

          return `
            <tr>
              <td><strong>${window.escapeHTML(p.skuCode)}</strong></td>
              <td>${window.escapeHTML(p.productName)}</td>
              <td>${window.escapeHTML(p.brand || "")} &bull; ${window.escapeHTML(p.sportCategory || "")}</td>
              <td><strong>${p.availableQty} ${window.escapeHTML(p.unitOfMeasure || "units")}</strong></td>
              <td><strong>${db.formatINR(p.sellingPrice)}</strong></td>
              <td>${showConfidential ? `<strong>${db.formatINR(p.landedCost)}</strong>` : '<span class="badge badge-muted">Confidential (L1/L2 Only)</span>'}</td>
              <td>${showConfidential ? `<span class="badge badge-success">${margin}% Margin</span>` : '<span class="badge badge-muted">Confidential (L1/L2 Only)</span>'}</td>
            </tr>
          `;
        })
        .join("");
    }
  });
})();
