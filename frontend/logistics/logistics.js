/**
 * FinLogix — Logistics & Transportation Controller
 * Module: logistics.js
 *
 * Responsibilities:
 * 1. Transportation Orders Table Rendering & Status Badges (#transport-table tbody)
 * 2. Delete Transport Order (.btn-delete-to)
 * 3. Real-time Freight Cost Calculator (#freight-dist, #freight-weight, #freight-rate, #freight-result)
 * 4. Issue Transportation Order with Rule 3 Mandatory Origin Warehouse Enforcement
 */
(function () {
  "use strict";

  if (window.FinLogixLogisticsLoaded) return;
  window.FinLogixLogisticsLoaded = true;

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    const transportTableBody = document.querySelector("#transport-table tbody");
    const formEditTransport = document.getElementById("form-edit-transport");
    const distInput = document.getElementById("freight-dist");
    const weightInput = document.getElementById("freight-weight");
    const rateInput = document.getElementById("freight-rate");
    const resultInput = document.getElementById("freight-result");

    if (!transportTableBody && !(distInput && weightInput && resultInput)) {
      return;
    }

    function renderTransportTable() {
      if (!transportTableBody) return;
      const orders = db.getTransportOrders();
      transportTableBody.innerHTML = orders
        .map(
          (order) => `
        <tr data-to-id="${window.escapeHTML(order.id)}">
          <td><strong>${window.escapeHTML(order.id)}</strong></td>
          <td><span class="badge ${order.category === "Inter-Warehouse" ? "badge-muted" : "badge-success"}">${window.escapeHTML(order.category)}</span></td>
          <td><strong>${window.escapeHTML(order.origin)}</strong></td>
          <td>${window.escapeHTML(order.destination)}</td>
          <td><code>${window.escapeHTML(order.sku)}</code></td>
          <td>${window.escapeHTML(String(order.units))}</td>
          <td><strong>${db.formatINR(order.freight, false)}</strong></td>
          <td>${window.escapeHTML(order.carrier)}</td>
          <td>
            <span class="badge ${
              order.status === "Delivered" ||
              order.status === "Reached Destination Hub"
                ? "badge-success"
                : order.status === "In Transit" || order.status === "Dispatched"
                  ? "badge-warn"
                  : "badge-muted"
            }">${window.escapeHTML(order.status)}</span>
          </td>
          <td>
            <button type="button" class="btn btn-secondary btn-sm btn-edit-to" data-to-id="${window.escapeHTML(order.id)}">
              Edit Status
            </button>
          </td>
        </tr>
      `,
        )
        .join("");

      transportTableBody.querySelectorAll(".btn-edit-to").forEach((btn) => {
        btn.addEventListener("click", () => {
          const toId = btn.getAttribute("data-to-id");
          const order = db.getTransportOrders().find((o) => o.id === toId);
          if (!order) return;
          const idInput = document.getElementById("edit-to-id");
          const badge = document.getElementById("edit-to-badge");
          const statusSel = document.getElementById("edit-to-status");
          const carrierSel = document.getElementById("edit-to-carrier");
          if (idInput) idInput.value = order.id;
          if (badge) badge.textContent = order.id;
          if (statusSel) statusSel.value = order.status;
          if (carrierSel) carrierSel.value = order.carrier;
          window.location.hash = "modal-edit-transport";
        });
      });
    }

    if (transportTableBody) renderTransportTable();

    if (formEditTransport) {
      formEditTransport.addEventListener("submit", (e) => {
        e.preventDefault();
        const toId = document.getElementById("edit-to-id")?.value;
        const newStatus = document.getElementById("edit-to-status")?.value;
        const newCarrier = document.getElementById("edit-to-carrier")?.value;
        if (db.updateTransportOrderStatus(toId, newStatus, newCarrier)) {
          renderTransportTable();
          window.location.hash = "";
          if (window.showToast) {
            window.showToast(
              `Transport Order ${toId} status updated to "${newStatus}"!`,
              "success",
            );
          }
        }
      });
    }

    if (distInput && weightInput && resultInput) {
      const computeFreightLive = () => {
        const dist = db.parseINR(distInput.value);
        const weight = db.parseINR(weightInput.value);
        const rate = rateInput ? db.parseINR(rateInput.value) : 12.5;
        const total = dist * weight * rate;
        resultInput.value = db.formatINR(total);
        return total;
      };
      distInput.addEventListener("input", computeFreightLive);
      weightInput.addEventListener("input", computeFreightLive);
      if (rateInput) rateInput.addEventListener("input", computeFreightLive);

      const calcBtn = resultInput.closest(".card")?.querySelector("button");
      if (calcBtn) {
        calcBtn.classList.remove("btn-toast-trigger");
        calcBtn.addEventListener("click", (e) => {
          e.preventDefault();
          const originSelect = document.getElementById("freight-origin");
          const destInput = document.getElementById("freight-dest");
          const totalFreight = computeFreightLive();
          if (totalFreight <= 0) {
            if (window.showToast)
              window.showToast(
                "Distance, weight, and rate must be valid positive numbers.",
                "error",
              );
            return;
          }
          try {
            const created = db.addTransportOrder({
              category: "Customer Consignment",
              origin: originSelect
                ? originSelect.value
                : "WH-GGN-01 (Gurugram Regional Hub)",
              originCode: originSelect
                ? originSelect.value.split(" ")[0]
                : "WH-GGN-01",
              destination: destInput
                ? destInput.value
                : "Jaipur Industrial Zone (RJ)",
              sku: "IND-PIPE-100",
              units: 120,
              freight: totalFreight,
              carrier: "Delhivery Freight",
              status: "Pending Dispatch",
            });
            if (window.showToast) {
              window.showToast(
                `Transport Order ${created.id} created (${db.formatINR(totalFreight)})!`,
                "success",
              );
            }
          } catch (err) {
            if (window.showToast) window.showToast(err.message, "error");
          }
        });
      }
    }
  });
})();
