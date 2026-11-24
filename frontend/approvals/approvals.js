/**
 * FinLogix — Approvals Desk & Maker-Checker Controller
 * Module: approvals.js
 *
 * Single-warehouse architecture for Victory Sports Emporium.
 * Enforces Rule 5 Maker ≠ Checker segregation and Rule 2 Approval Gates.
 * Aligned with seed_data.json v2.0.0 schema truth.
 */
(function () {
  "use strict";

  if (window.FinLogixApprovalsLoaded) return;
  window.FinLogixApprovalsLoaded = true;

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();
    const approvalsTableBody = document.querySelector(
      "#approvals-queue-table tbody",
    );
    const detailContainer = document.getElementById("approval-selected-detail");

    if (!approvalsTableBody) return;

    let selectedApprovalId = null;

    function getTriggerBadge(triggerReason) {
      switch (triggerReason) {
        case "RISKY_VENDOR":
          return '<span class="badge badge-danger">Risky Vendor</span>';
        case "PRICE_SPIKE":
          return '<span class="badge badge-danger">Price Spike</span>';
        case "PO_LIMIT_EXCEEDED":
          return '<span class="badge badge-warn">PO Limit Exceeded</span>';
        case "DISCOUNT_CAP_EXCEEDED":
          return '<span class="badge badge-warn">Discount Cap Exceeded</span>';
        default:
          return `<span class="badge badge-muted">${window.escapeHTML(triggerReason || "Policy Threshold")}</span>`;
      }
    }

    function renderKPIs(allApprovals) {
      const pending = allApprovals.filter(
        (a) => a.status === "PENDING" || a.status === "Pending",
      );
      const blocked = pending.filter((a) => {
        const check = db.canApprove(a, currentUser);
        return check.isSelfApproval;
      });
      const pendingVal = pending.reduce((sum, a) => sum + Number(a.value || 0), 0);
      const processed = allApprovals.filter(
        (a) => a.status === "APPROVED" || a.status === "REJECTED" || a.status === "Approved" || a.status === "Rejected",
      );

      const elPending = document.getElementById("kpi-pending-count");
      const elActionable = document.getElementById("kpi-actionable-badge");
      const elBlocked = document.getElementById("kpi-blocked-count");
      const elValue = document.getElementById("kpi-pending-value");
      const elProcessed = document.getElementById("kpi-processed-count");

      if (elPending) elPending.textContent = `${pending.length} Request${pending.length === 1 ? "" : "s"}`;
      if (elActionable) {
        const actionableCount = pending.length - blocked.length;
        elActionable.textContent = `${actionableCount} Actionable`;
        elActionable.className = `badge ${actionableCount > 0 ? "badge-danger" : "badge-muted"}`;
      }
      if (elBlocked) elBlocked.textContent = `${blocked.length} Blocked (Self)`;
      if (elValue) elValue.textContent = db.formatINR(pendingVal, false);
      if (elProcessed) elProcessed.textContent = `${processed.length} Decision${processed.length === 1 ? "" : "s"}`;
    }

    function renderSelectedApprovalDetail(allApprovals) {
      if (!detailContainer) return;
      const item = allApprovals.find(
        (a) => a.approvalId === selectedApprovalId || a.displayRef === selectedApprovalId,
      );
      if (!item) {
        detailContainer.style.display = "none";
        detailContainer.innerHTML = "";
        return;
      }

      const policy = db.getShopPolicy() || {};
      const check = db.canApprove(item, currentUser);
      const initiator = db.getUser(item.requestedBy) || { fullName: "Store Staff" };
      const reviewer = item.reviewedBy
        ? db.getUser(item.reviewedBy)?.fullName || "Reviewed"
        : currentUser.level <= 2
          ? currentUser.fullName
          : "Shop Owner / Accountant";

      let entityHtml = "";
      let riskBannerHtml = "";

      if (item.entityType === "PURCHASE_ORDER") {
        const po = db.getOrder(item.entityId) || db.getOrders().find((p) => p.poId === item.entityId || p.poNumber === item.displayRef);
        const vendor = po ? db.getVendors().find((v) => v.vendorId === po.vendorId) : null;
        const scorecard = vendor ? db.getVendorScorecard(vendor.vendorId) : null;
        const vendorName = vendor?.legalName || vendor?.vendorName || "Supplier";

        if (item.triggerReason === "RISKY_VENDOR" || (scorecard && scorecard.reliabilityStatus === "HIGH_RISK")) {
          const maxDefect = policy.maxVendorDefectPct !== undefined ? policy.maxVendorDefectPct : 5.0;
          const minOnTime = policy.minVendorOntimePct !== undefined ? policy.minVendorOntimePct : 80.0;
          const poUnitPrice = po?.items?.[0]?.unitPrice || 1320;
          const effectiveCost = scorecard && scorecard.defectRatePct < 100
            ? (Number(poUnitPrice) / (1 - scorecard.defectRatePct / 100)).toFixed(2)
            : "1,534.88";

          riskBannerHtml = `
            <div class="alert-box alert-danger" style="margin-bottom: 16px;">
              <div style="display:flex; justify-content:space-between; align-items:center;">
                <strong>⚠ HIGH-RISK VENDOR APPROVAL GATE (Defect &amp; Delay Alert)</strong>
                <span class="badge badge-danger">HIGH_RISK</span>
              </div>
              <p style="margin-top:6px; font-size:13px; line-height:1.5;">
                Vendor <strong>${window.escapeHTML(vendorName)}</strong> has a rolling defect rate of 
                <strong>${scorecard ? scorecard.defectRatePct.toFixed(1) : "14.0"}%</strong> (policy limit: ${maxDefect.toFixed(1)}%) and on-time rate of 
                <strong>${scorecard ? scorecard.onTimeRatePct.toFixed(1) : "60.0"}%</strong> (policy target: ${minOnTime.toFixed(1)}%). Cumulative breakage loss: 
                <strong>${db.formatINR(scorecard ? scorecard.totalDamageLoss : 20310, false)}</strong>.
              </p>
              <div style="margin-top:8px; font-size:12px; background:#fee2e2; padding:6px 10px; border-radius:4px; color:#991b1b;">
                <strong>Effective Cost Analysis:</strong> Quoted price ₹${poUnitPrice} yields an effective usable unit cost of 
                <strong>₹${effectiveCost}</strong>, making it more expensive than higher-grade reliable suppliers.
              </div>
            </div>
          `;
        } else if (item.triggerReason === "PRICE_SPIKE") {
          riskBannerHtml = `
            <div class="alert-box alert-danger" style="margin-bottom: 16px;">
              <strong>⚠ COMMODITY PRICE SPIKE WARNING</strong>
              <p style="margin-top:6px; font-size:13px;">
                ${window.escapeHTML(item.remarks || "Supplier quotation jumped beyond shop policy price tolerance threshold.")}
              </p>
            </div>
          `;
        } else if (item.triggerReason === "PO_LIMIT_EXCEEDED") {
          const poLimit = policy.poApprovalLimit || 50000;
          riskBannerHtml = `
            <div class="alert-box alert-warn" style="margin-bottom: 16px;">
              <strong>🛡 SINGLE PURCHASE ORDER VALUE THRESHOLD EXCEEDED</strong>
              <p style="margin-top:6px; font-size:13px;">
                Total order commitment (${db.formatINR(item.value, false)}) exceeds the store policy limit of ${db.formatINR(poLimit, false)}. Requires Shop Owner or Senior Accountant review.
              </p>
            </div>
          `;
        }

        const items = po?.items || [];
        entityHtml = `
          <div class="table-wrap" style="margin-bottom: 16px;">
            <table>
              <thead>
                <tr>
                  <th>PO Reference</th>
                  <th>Vendor</th>
                  <th>Item / Spec</th>
                  <th>Quantity</th>
                  <th>Quoted Unit Price</th>
                  <th>Line Total</th>
                </tr>
              </thead>
              <tbody>
                ${items.length > 0 ? items.map((it) => {
                  const product = db.getProduct(it.productId);
                  const prodName = product ? product.productName : (it.productName || it.skuCode || it.sku || "Sports Gear");
                  const qty = it.orderedQty !== undefined ? it.orderedQty : (it.quantity || 0);
                  const lineTot = it.lineTotal !== undefined ? it.lineTotal : (qty * it.unitPrice);
                  return `
                    <tr>
                      <td><strong>${window.escapeHTML(po?.poNumber || item.displayRef)}</strong></td>
                      <td>${window.escapeHTML(vendorName)}</td>
                      <td>${window.escapeHTML(prodName)}</td>
                      <td><strong>${qty} units</strong></td>
                      <td>${db.formatINR(it.unitPrice)}</td>
                      <td><strong>${db.formatINR(lineTot, false)}</strong></td>
                    </tr>
                  `;
                }).join("") : `
                  <tr>
                    <td><strong>${window.escapeHTML(item.displayRef)}</strong></td>
                    <td>${window.escapeHTML(vendorName)}</td>
                    <td>Sports Inventory Goods</td>
                    <td>—</td>
                    <td>—</td>
                    <td><strong>${db.formatINR(item.value, false)}</strong></td>
                  </tr>
                `}
              </tbody>
            </table>
          </div>
        `;
      } else if (item.entityType === "SALES_ORDER") {
        const so = db.getSalesOrders().find((o) => o.orderId === item.entityId || o.orderNumber === item.displayRef);
        const customer = so ? db.getCustomers().find((c) => c.customerId === so.customerId) : null;
        const custName = customer?.companyName || customer?.customerName || so?.customerName || "B2B Client";
        const maxDisc = policy.maxDiscountPct !== undefined ? policy.maxDiscountPct : 5.0;
        const isB2B = customer?.customerType === "B2B";

        riskBannerHtml = `
          <div class="alert-box alert-warn" style="margin-bottom: 16px;">
            <strong>🏷 COMMERCIAL SALES DISCOUNT CAP EXCEEDED</strong>
            <p style="margin-top:6px; font-size:13px;">
              Quoted discount of <strong>${so?.discountPct || 8.0}%</strong> exceeds the store policy cap of ${maxDisc.toFixed(1)}%. 
              Customer Account: <strong>${window.escapeHTML(custName)}</strong> 
              (${isB2B ? `GSTIN: ${customer.gstin || "Available"} | Credit Limit: ${db.formatINR(customer.creditLimit, false)}` : "Walk-In Cash Customer"}).
            </p>
          </div>
        `;

        const items = so?.items || [];
        entityHtml = `
          <div class="table-wrap" style="margin-bottom: 16px;">
            <table>
              <thead>
                <tr>
                  <th>SO Reference</th>
                  <th>Customer</th>
                  <th>Item / Spec</th>
                  <th>Qty</th>
                  <th>Unit Price</th>
                  <th>Material Subtotal</th>
                  <th>Discount</th>
                  <th>Delivery</th>
                  <th>Net Payable</th>
                </tr>
              </thead>
              <tbody>
                ${items.length > 0 ? items.map((it) => {
                  const product = db.getProduct(it.productId);
                  const prodName = product ? product.productName : (it.productName || it.skuCode || it.sku || "Sports Item");
                  const unitPrice = it.unitSellingPrice !== undefined ? it.unitSellingPrice : (it.unitPrice || 0);
                  const matSub = so?.materialSubtotal || so?.subtotal || (it.quantity * unitPrice);

                  return `
                    <tr>
                      <td><strong>${window.escapeHTML(so?.orderNumber || item.displayRef)}</strong></td>
                      <td>${window.escapeHTML(custName)}</td>
                      <td>${window.escapeHTML(prodName)}</td>
                      <td><strong>${it.quantity} units</strong></td>
                      <td>${db.formatINR(unitPrice)}</td>
                      <td>${db.formatINR(matSub, false)}</td>
                      <td><span class="badge badge-warn">${so?.discountPct || 8}% (-${db.formatINR(so?.discountAmount || 0, false)})</span></td>
                      <td>${so?.deliveryMode === "LOCAL_DELIVERY" ? `Local Delivery (${db.formatINR(so?.deliveryCharge || 0, false)})` : "Shop Pickup (₹0)"}</td>
                      <td><strong>${db.formatINR(so?.netPayable || item.value, false)}</strong></td>
                    </tr>
                  `;
                }).join("") : `
                  <tr>
                    <td><strong>${window.escapeHTML(item.displayRef)}</strong></td>
                    <td>${window.escapeHTML(custName)}</td>
                    <td>Commercial Sports Lot</td>
                    <td>—</td>
                    <td>—</td>
                    <td>${db.formatINR(item.value, false)}</td>
                    <td><span class="badge badge-warn">${item.thresholdText}</span></td>
                    <td>Local Delivery</td>
                    <td><strong>${db.formatINR(item.value, false)}</strong></td>
                  </tr>
                `}
              </tbody>
            </table>
          </div>
        `;
      }

      detailContainer.style.display = "block";
      detailContainer.innerHTML = `
        <div class="card" style="border-left: 5px solid ${check.isSelfApproval ? "#dc2626" : "#059669"};">
          <div class="card-header">
            <div>
              <span class="card-title">${window.escapeHTML(item.displayRef || item.approvalId)} &bull; ${window.escapeHTML(item.entityType.replace(/_/g, " "))}</span>
              ${getTriggerBadge(item.triggerReason)}
              <span class="badge ${check.isSelfApproval ? "badge-danger" : "badge-success"}" style="margin-left: 6px;">
                ${check.isSelfApproval ? "Self-Approval Prohibited" : "Inspection Active"}
              </span>
            </div>
            <span class="badge badge-muted">${window.escapeHTML(item.thresholdText || "")}</span>
          </div>

          ${check.isSelfApproval ? `
            <div class="alert-box alert-danger" style="margin-bottom: 14px;">
              <strong>Segregation of Duties Guardrail (Maker ≠ Checker Rule)</strong>
              <p style="margin-top: 4px; font-size: 13px;">${window.escapeHTML(check.reason)}</p>
            </div>
          ` : ""}

          ${riskBannerHtml}
          ${entityHtml}

          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px; border-top:1px solid #e2e8f0; padding-top:14px;">
            <div style="font-size:13px; color:#475569;">
              <span>Initiated By: <strong>${window.escapeHTML(initiator.fullName)}</strong></span>
              <span style="margin: 0 8px;">&bull;</span>
              <span>Reviewer: <strong>${window.escapeHTML(reviewer)}</strong></span>
              <span style="margin: 0 8px;">&bull;</span>
              <span>Maker-Checker Check: <strong style="color:${check.allowed ? "#059669" : "#dc2626"};">${check.reason}</strong></span>
            </div>
            <div style="display: flex; gap: 10px;">
              <button type="button" class="btn btn-danger" id="btn-dyn-reject" ${!check.allowed ? "disabled" : ""}>
                &times; Reject ${window.escapeHTML(item.displayRef || "Request")}
              </button>
              <button type="button" class="btn ${check.allowed ? "btn-primary" : "btn-disabled"}" id="btn-dyn-approve" ${!check.allowed ? "disabled" : ""}>
                ${check.allowed ? `Authorize & Approve ${window.escapeHTML(item.displayRef || "Request")}` : "Blocked (Maker = Checker)"}
              </button>
            </div>
          </div>
        </div>
      `;

      document.getElementById("btn-dyn-approve")?.addEventListener("click", () => {
        try {
          db.updateApprovalStatus(
            item.approvalId,
            "APPROVED",
            currentUser,
            `Authorized by ${currentUser.fullName} (${(currentUser.roles || []).join(", ") || "Executive"})`,
          );
          selectedApprovalId = null;
          renderApprovalsTable();
          if (window.showToast) {
            window.showToast(
              `Order ${item.displayRef || item.approvalId} approved successfully by ${currentUser.fullName}!`,
              "success",
            );
          }
        } catch (err) {
          if (window.showToast) window.showToast(err.message, "error");
        }
      });

      document.getElementById("btn-dyn-reject")?.addEventListener("click", () => {
        try {
          db.updateApprovalStatus(
            item.approvalId,
            "REJECTED",
            currentUser,
            `Declined by ${currentUser.fullName}`,
          );
          selectedApprovalId = null;
          renderApprovalsTable();
          if (window.showToast) {
            window.showToast(
              `Order ${item.displayRef || item.approvalId} rejected by ${currentUser.fullName}.`,
              "warn",
            );
          }
        } catch (err) {
          if (window.showToast) window.showToast(err.message, "error");
        }
      });
    }

    function renderApprovalsTable() {
      if (window.refreshTopbarBadges) {
        window.refreshTopbarBadges();
      }

      const allApprovals = db.getApprovals();
      renderKPIs(allApprovals);

      const pending = allApprovals.filter(
        (a) => a.status === "PENDING" || a.status === "Pending",
      );

      if (pending.length === 0) {
        approvalsTableBody.innerHTML = `
          <tr>
            <td colspan="8" style="text-align:center;padding:28px;color:#059669;font-weight:700;font-size:15px;">
              ✓ All pending Purchase Orders and Customer Discounts have been authorized or resolved!
            </td>
          </tr>
        `;
        if (detailContainer) {
          detailContainer.style.display = "none";
          detailContainer.innerHTML = "";
        }
        return;
      }

      approvalsTableBody.innerHTML = pending
        .map((appr) => {
          const check = db.canApprove(appr, currentUser);
          const isSelected = selectedApprovalId === appr.approvalId || selectedApprovalId === appr.displayRef;
          const initiator = db.getUser(appr.requestedBy) || { fullName: "Store Staff" };
          const designated = currentUser.level <= 2 ? currentUser.fullName : "Shop Owner / Accountant";

          return `
            <tr class="clickable-row" data-ref="${window.escapeHTML(appr.approvalId)}" style="${isSelected ? "background:#ecfdf5;outline:2px solid #059669;" : ""}">
              <td><strong>${window.escapeHTML(appr.displayRef || appr.approvalId)}</strong></td>
              <td>${window.escapeHTML(appr.entityType.replace(/_/g, " "))}</td>
              <td><strong>${db.formatINR(appr.value, false)}</strong></td>
              <td>${getTriggerBadge(appr.triggerReason)}</td>
              <td>${window.escapeHTML(initiator.fullName)}</td>
              <td>${window.escapeHTML(designated)}</td>
              <td>
                <span class="badge ${check.isSelfApproval ? "badge-danger" : check.allowed ? "badge-success" : "badge-warn"}">
                  ${check.isSelfApproval ? "Self-Approval Prohibited" : check.allowed ? "Ready for Sign-Off" : "Requires L1/L2"}
                </span>
              </td>
              <td>
                <button type="button" class="btn ${isSelected ? "btn-primary" : "btn-secondary"} btn-sm">
                  ${isSelected ? "Inspecting ↓" : "Inspect Details"}
                </button>
              </td>
            </tr>
          `;
        })
        .join("");

      approvalsTableBody.querySelectorAll("tr.clickable-row").forEach((row) => {
        row.addEventListener("click", () => {
          const ref = row.getAttribute("data-ref");
          selectedApprovalId = selectedApprovalId === ref ? null : ref;
          renderApprovalsTable();
        });
      });

      renderSelectedApprovalDetail(allApprovals);
    }

    renderApprovalsTable();
  });
})();