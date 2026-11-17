/**
 * FinLogix — Approvals Desk & Maker-Checker Controller
 * Module: approvals.js
 *
 * Responsibilities:
 * 1. Approvals Queue Dynamic Rendering (#approvals-queue-table tbody)
 * 2. Rule 5 Maker-Checker Segregation Enforcement (created_by != approved_by)
 * 3. Inline Approval & Rejection Handlers (.btn-approve-action, .btn-reject-action)
 * 4. Modal Preview Card State Synchronization (modal-po-402, modal-po-405, modal-sq-118)
 * 5. Full Detail Inspection Approval & Rejection Handlers (.btn-detail-approve, .btn-detail-reject)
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

    let selectedApprovalRef = null;

    function renderSelectedApprovalDetail(approvals) {
      if (!detailContainer) return;
      const item = approvals.find((a) => a.id === selectedApprovalRef);
      if (!item) {
        detailContainer.style.display = "none";
        detailContainer.innerHTML = "";
        return;
      }

      const check = db.canApprove(item, currentUser);
      const poRecord = db.getOrder(item.id);
      const sqRecord = db.getQuotations().find((q) => q.id === item.id);

      detailContainer.style.display = "block";
      detailContainer.innerHTML = `
        <div class="card" style="border-left: 5px solid ${check.isSelfApproval ? "var(--danger-border)" : "var(--primary)"};">
          <div class="card-header">
            <div>
              <span class="card-title">${window.escapeHTML(item.type)} &bull; ${window.escapeHTML(item.id)}</span>
              <span class="badge ${check.isSelfApproval ? "badge-danger" : "badge-success"}" style="margin-left: 8px;">
                ${check.isSelfApproval ? "Self-Approval Prohibited" : "Selected for Inspection"}
              </span>
            </div>
            <span class="badge badge-muted">Threshold: ${window.escapeHTML(item.thresholdText)}</span>
          </div>

          ${
            check.isSelfApproval
              ? `<div class="alert-box alert-danger" style="margin-bottom: 14px;">
                   <strong>Segregation of Duties Guardrail (Maker ≠ Checker)</strong>
                   <p style="margin-top: 4px;">${window.escapeHTML(check.reason)}</p>
                 </div>`
              : ""
          }

          <div class="table-wrap" style="margin-bottom: 14px;">
            <table>
              <thead>
                <tr>
                  <th>Reference</th>
                  <th>Counterparty / Entity</th>
                  <th>SKU &amp; Quantity</th>
                  <th>Total Value</th>
                  <th>Initiated By</th>
                  <th>Designated Reviewer</th>
                </tr>
              </thead>
              <tbody>
                <tr>
                  <td><strong>${window.escapeHTML(item.id)}</strong></td>
                  <td>${window.escapeHTML(poRecord ? poRecord.vendor : sqRecord ? sqRecord.customer : "Commercial Partner")}</td>
                  <td>${window.escapeHTML(poRecord ? `${poRecord.material} (${poRecord.units} units)` : sqRecord ? `${sqRecord.sku} (${sqRecord.units} units @ ${sqRecord.discountPct}% Disc)` : "Standard Lot")}</td>
                  <td><strong>${db.formatINR(item.value, false)}</strong></td>
                  <td>${window.escapeHTML(item.initiator)}</td>
                  <td>${window.escapeHTML(item.reviewer)}</td>
                </tr>
              </tbody>
            </table>
          </div>

          <div style="display: flex; justify-content: flex-end; gap: 10px;">
            <button type="button" class="btn btn-danger" id="btn-dyn-reject" ${!check.allowed ? "disabled" : ""}>
              &times; Reject ${window.escapeHTML(item.id)}
            </button>
            <button type="button" class="btn ${check.allowed ? "btn-primary" : "btn-disabled"}" id="btn-dyn-approve" ${!check.allowed ? "disabled" : ""}>
              ${check.allowed ? `Authorize & Approve ${window.escapeHTML(item.id)}` : "Blocked (Maker = Checker)"}
            </button>
          </div>
        </div>
      `;

      document
        .getElementById("btn-dyn-approve")
        ?.addEventListener("click", () => {
          try {
            db.updateApprovalStatus(item.id, "Approved", currentUser);
            selectedApprovalRef = null;
            renderApprovalsTable();
            if (window.showToast)
              window.showToast(
                `${item.id} approved by ${currentUser.name}!`,
                "success",
              );
          } catch (err) {
            if (window.showToast) window.showToast(err.message, "error");
          }
        });

      document
        .getElementById("btn-dyn-reject")
        ?.addEventListener("click", () => {
          db.updateApprovalStatus(item.id, "Rejected", currentUser);
          selectedApprovalRef = null;
          renderApprovalsTable();
          if (window.showToast)
            window.showToast(
              `${item.id} rejected by ${currentUser.name}.`,
              "warn",
            );
        });
    }

    function renderApprovalsTable() {
      if (window.refreshTopbarBadges) {
        window.refreshTopbarBadges();
      }
      const approvals = db
        .getApprovals()
        .filter((a) => a.state !== "Approved" && a.state !== "Rejected");

      if (approvals.length === 0) {
        approvalsTableBody.innerHTML = `
          <tr>
            <td colspan="8" style="text-align:center;padding:20px;color:#059669;font-weight:700;">
              All pending Purchase Orders and Customer Discounts have been processed!
            </td>
          </tr>
        `;
        if (detailContainer) detailContainer.style.display = "none";
        return;
      }

      approvalsTableBody.innerHTML = approvals
        .map((appr) => {
          const check = db.canApprove(appr, currentUser);
          const isSelected = selectedApprovalRef === appr.id;
          return `
            <tr class="clickable-row" data-ref="${window.escapeHTML(appr.id)}" style="${isSelected ? "background:#ecfdf5;outline:2px solid #059669;" : ""}">
              <td><strong>${window.escapeHTML(appr.id)}</strong></td>
              <td>${window.escapeHTML(appr.type)}</td>
              <td><strong>${db.formatINR(appr.value, false)}</strong></td>
              <td>${window.escapeHTML(appr.thresholdText || "")}</td>
              <td>${window.escapeHTML(appr.initiator)}</td>
              <td>${window.escapeHTML(appr.reviewer)}</td>
              <td>
                <span class="badge ${check.isSelfApproval ? "badge-danger" : "badge-success"}">
                  ${check.isSelfApproval ? "Self-Approval Prohibited" : window.escapeHTML(appr.status)}
                </span>
              </td>
              <td>
                <button type="button" class="btn ${isSelected ? "btn-primary" : "btn-secondary"} btn-sm">
                  ${isSelected ? "Viewing Details ↓" : "Inspect Details"}
                </button>
              </td>
            </tr>
          `;
        })
        .join("");

      approvalsTableBody.querySelectorAll("tr.clickable-row").forEach((row) => {
        row.addEventListener("click", () => {
          const ref = row.getAttribute("data-ref");
          selectedApprovalRef = selectedApprovalRef === ref ? null : ref;
          renderApprovalsTable();
        });
      });

      renderSelectedApprovalDetail(approvals);
    }

    renderApprovalsTable();
  });
})();
