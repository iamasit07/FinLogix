/**
 * FinLogix — Financial Governance & Threshold Controller
 * Module: finance.js
 *
 * Responsibilities:
 * 1. Facility Financial Threshold Hydration (#thresh-po-*, #thresh-spike-*, #thresh-disc-*)
 * 2. RBAC Enforcement for Modifying Financial Thresholds (Level 1 Owner or Level 2 Accountant)
 * 3. Save Facility Thresholds (.btn-save-threshold)
 * 4. Raw Material Price Spike Selling Price Revision & 18% Margin Protection
 */
(function () {
  "use strict";

  if (window.FinLogixFinanceLoaded) return;
  window.FinLogixFinanceLoaded = true;

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();
    const saveThresholdBtns = document.querySelectorAll(".btn-save-threshold");
    const financeAlertBox = document.querySelector(
      ".alert-box.alert-danger button.btn-danger",
    );

    // Only run if finance elements exist on current page
    if (saveThresholdBtns.length === 0 && !financeAlertBox) {
      return;
    }

    // --- 1. THRESHOLD SETTINGS HYDRATION ---
    function hydrateThresholds() {
      const thresholds = db.getThresholds();
      thresholds.forEach((t) => {
        const shortCode = t.code.toLowerCase().replace("wh-", "").split("-")[0];
        const poLimitInput = document.getElementById(`thresh-po-${shortCode}`);
        const spikeInput = document.getElementById(`thresh-spike-${shortCode}`);
        const discInput = document.getElementById(`thresh-disc-${shortCode}`);
        if (poLimitInput) poLimitInput.value = String(t.poLimit);
        if (spikeInput) spikeInput.value = String(t.spikeAlertPct.toFixed(1));
        if (discInput) discInput.value = String(t.maxDiscountPct.toFixed(1));
      });
    }
    hydrateThresholds();

    // --- 2. SAVE THRESHOLD SETTINGS ---
    saveThresholdBtns.forEach((btn) => {
      btn.addEventListener("click", (e) => {
        e.preventDefault();
        if (currentUser.level > 2) {
          if (window.showToast)
            window.showToast(
              "RBAC Restriction: Only Level 1 (Owner) or Level 2 (Accountant) can modify financial thresholds.",
              "error",
            );
          return;
        }
        const code = btn.getAttribute("data-wh-code");
        const shortCode = code.toLowerCase().replace("wh-", "").split("-")[0];
        const poLimitInput = document.getElementById(`thresh-po-${shortCode}`);
        const spikeInput = document.getElementById(`thresh-spike-${shortCode}`);
        const discInput = document.getElementById(`thresh-disc-${shortCode}`);

        db.updateThreshold(code, {
          poLimit: poLimitInput ? poLimitInput.value : undefined,
          spikeAlertPct: spikeInput ? spikeInput.value : undefined,
          maxDiscountPct: discInput ? discInput.value : undefined,
        });
        hydrateThresholds();
        if (window.showToast) {
          window.showToast(
            `Saved financial thresholds for ${code}! Future POs and Sales Quotes will enforce these limits.`,
            "success",
          );
        }
      });
    });

    // --- 3. PRICE SPIKE REVISION BANNER ---
    if (financeAlertBox && window.location.pathname.includes("finance")) {
      financeAlertBox.classList.remove("btn-toast-trigger");
      financeAlertBox.addEventListener("click", () => {
        db.resolvePriceSpike("IND-CRS-200", 2195.0);
        financeAlertBox.textContent =
          "Selling Price Revised to ₹2,195 (18% Margin Protected ✓)";
        financeAlertBox.className = "btn btn-primary";
        if (window.showToast) {
          window.showToast(
            "Catalog selling price for IND-CRS-200 updated to ₹2,195 in database! Target 18% margin restored.",
            "success",
          );
        }
      });
    }

    // --- 4. LIVE LOCKED INVENTORY KPI & MARKET SHOCK SIMULATOR ---
    const invItems = db.getInventory();
    const lockedCapital = invItems.reduce(
      (sum, item) =>
        sum + Number(item.available || 0) * Number(item.landedCost || 0),
      0,
    );
    document.querySelectorAll(".kpi-grid .card").forEach((card) => {
      const label = card.querySelector(".kpi-label")?.textContent || "";
      const valEl = card.querySelector(".kpi-value");
      if (label.includes("Locked Inventory") && valEl) {
        valEl.textContent = db.formatINR(lockedCapital, false);
      }
      if (label.includes("Price Alerts") && valEl) {
        const alertCount = (db.getAll().alerts || []).length;
        valEl.textContent = `${alertCount} Active`;
      }
    });

    const matSlider = document.getElementById("sim-material-shock");
    const frtSlider = document.getElementById("sim-freight-shock");
    if (matSlider && frtSlider) {
      const runStressTest = () => {
        const matPct = parseFloat(matSlider.value) || 0;
        const frtPct = parseFloat(frtSlider.value) || 0;
        document.getElementById("sim-mat-val").textContent =
          `+${matPct.toFixed(1)}%`;
        document.getElementById("sim-frt-val").textContent =
          `+${frtPct.toFixed(1)}%`;

        const baseMat = 1240;
        const baseHandling = 380;
        const currentSell = 1975;
        const stressedCost =
          baseMat * (1 + matPct / 100) + baseHandling * (1 + frtPct / 100);
        const erodedMargin = ((currentSell - stressedCost) / currentSell) * 100;
        const protectedPrice = stressedCost / (1 - 0.18); // Protects 18% target margin

        document.getElementById("sim-eroded-margin").textContent =
          `${erodedMargin.toFixed(1)}%`;
        document.getElementById("sim-rec-price").textContent =
          db.formatINR(protectedPrice);
      };
      matSlider.addEventListener("input", runStressTest);
      frtSlider.addEventListener("input", runStressTest);
      runStressTest();
    }
  });
})();
