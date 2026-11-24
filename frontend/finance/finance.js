/**
 * FinLogix — Financial Resilience & Store Governance Controller
 * Module: finance.js
 *
 * Responsibilities:
 * 1. Singleton Store Policy Hydration & Management (db.getShopPolicy / updateShopPolicy)
 * 2. RBAC Enforcement for Financial Thresholds (Level 1 Owner or Level 2 Accountant)
 * 3. Sports Supply Chain Shock Simulator (Supplier Inflation % & Vendor Defect/Damage Rate %)
 * 4. Raw Material / Sourcing Price Spike Resolution & Margin Protection
 * 5. Dynamic Financial Resilience KPIs
 */
(function () {
  "use strict";

  if (window.FinLogixFinanceLoaded) return;
  window.FinLogixFinanceLoaded = true;

  document.addEventListener("DOMContentLoaded", function () {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();
    const formShopPolicy = document.getElementById("form-shop-policy");
    const btnResolvePriceSpike = document.getElementById("btn-resolve-price-spike");
    const financePriceSpikeCard = document.getElementById("finance-price-spike-card");

    // ───────────────────────────────────────────────────────────────────────
    // 1. FINANCIAL RESILIENCE KPIS
    // ───────────────────────────────────────────────────────────────────────
    const kpiInventory = document.getElementById("fin-kpi-inventory");
    const kpiMargin = document.getElementById("fin-kpi-margin");
    const kpiMarginSub = document.getElementById("fin-kpi-margin-sub");
    const kpiAlerts = document.getElementById("fin-kpi-alerts");
    const kpiAlertBadge = document.getElementById("fin-kpi-alert-badge");

    function renderFinanceKPIs() {
      const products = db.getProducts();
      const policy = db.getShopPolicy();

      const totalLocked = products.reduce(function (sum, p) {
        return sum + (Number(p.availableQty) || 0) * (Number(p.landedCost) || 0);
      }, 0);

      let totalMarginPctSum = 0;
      let validProductCount = 0;
      products.forEach(function (p) {
        if (p.sellingPrice > 0) {
          const m = ((p.sellingPrice - p.landedCost) / p.sellingPrice) * 100;
          totalMarginPctSum += m;
          validProductCount++;
        }
      });
      const avgMargin = validProductCount > 0 ? totalMarginPctSum / validProductCount : 24.8;

      const activeAlerts = db.getActiveAlerts();

      if (kpiInventory) kpiInventory.textContent = db.formatINR(totalLocked);
      if (kpiMargin) kpiMargin.textContent = `${avgMargin.toFixed(1)}%`;
      if (kpiMarginSub) {
        kpiMarginSub.textContent = `Store Policy Target: ≥ ${policy.minAcceptableMarginPct.toFixed(1)}%`;
      }
      if (kpiAlerts) kpiAlerts.textContent = `${activeAlerts.length} Active`;
      if (kpiAlertBadge) {
        kpiAlertBadge.textContent = activeAlerts.length > 0 ? "Action Required" : "Optimal Condition";
        kpiAlertBadge.className = `badge ${activeAlerts.length > 0 ? "badge-danger" : "badge-success"}`;
      }
    }

    renderFinanceKPIs();

    // ───────────────────────────────────────────────────────────────────────
    // 2. SHOP-WIDE FINANCIAL POLICY GUARDRAILS (SINGLE STORE)
    // ───────────────────────────────────────────────────────────────────────
    const poLimitInput = document.getElementById("policy-po-limit");
    const maxDiscInput = document.getElementById("policy-max-disc");
    const spikeAlertInput = document.getElementById("policy-spike-alert");
    const minMarginInput = document.getElementById("policy-min-margin");
    const maxDefectInput = document.getElementById("policy-max-defect");
    const minOntimeInput = document.getElementById("policy-min-ontime");

    function hydrateShopPolicy() {
      const p = db.getShopPolicy();
      if (poLimitInput) poLimitInput.value = p.poApprovalLimit;
      if (maxDiscInput) maxDiscInput.value = p.maxDiscountPct;
      if (spikeAlertInput) spikeAlertInput.value = p.priceSpikeAlertPct;
      if (minMarginInput) minMarginInput.value = p.minAcceptableMarginPct;
      if (maxDefectInput) maxDefectInput.value = p.maxVendorDefectPct;
      if (minOntimeInput) minOntimeInput.value = p.minVendorOntimePct;
    }

    hydrateShopPolicy();

    if (formShopPolicy) {
      formShopPolicy.addEventListener("submit", function (e) {
        e.preventDefault();

        // RBAC Enforcement: Level 1 (Owner) or Level 2 (Accountant)
        if (currentUser && currentUser.level > 2) {
          if (window.showToast) {
            window.showToast(
              "RBAC Restriction: Only Level 1 (Shop Owner) or Level 2 (Accountant) can modify store financial policies.",
              "error",
            );
          }
          return;
        }

        function parseNum(val, defaultVal) {
          const n = parseFloat(val);
          return Number.isFinite(n) ? n : defaultVal;
        }

        const updates = {
          poApprovalLimit: parseNum(poLimitInput?.value, 50000),
          maxDiscountPct: parseNum(maxDiscInput?.value, 5.0),
          priceSpikeAlertPct: parseNum(spikeAlertInput?.value, 10.0),
          minAcceptableMarginPct: parseNum(minMarginInput?.value, 15.0),
          maxVendorDefectPct: parseNum(maxDefectInput?.value, 5.0),
          minVendorOntimePct: parseNum(minOntimeInput?.value, 80.0),
        };

        const updated = db.updateShopPolicy(updates);
        hydrateShopPolicy();
        renderFinanceKPIs();

        if (window.showToast) {
          window.showToast(
            `Store policy guardrails updated! PO limit set to ${db.formatINR(updated.poApprovalLimit, false)}, discount cap set to ${updated.maxDiscountPct.toFixed(1)}%.`,
            "success",
          );
        }
      });
    }

    // ───────────────────────────────────────────────────────────────────────
    // 3. PRICE SPIKE RESOLUTION & MARGIN RESTORATION
    // ───────────────────────────────────────────────────────────────────────
    function renderPriceSpikeAlert() {
      if (!financePriceSpikeCard) return;
      const alerts = db.getActiveAlerts();
      const spikeAlert = alerts.find(function (a) {
        return a.alertType === "PRICE_SPIKE_ALERT";
      });

      if (!spikeAlert) {
        financePriceSpikeCard.style.display = "none";
        return;
      }

      financePriceSpikeCard.style.display = "block";
      const targetProduct = db.getProduct(spikeAlert.productId) || db.getProducts()[0];
      const baseCost = spikeAlert.oldValue || targetProduct.landedCost;
      const spikeCost = spikeAlert.newValue || (baseCost * 1.172);
      const currentSelling = targetProduct.sellingPrice;
      const baseMargin = currentSelling > baseCost ? (currentSelling - baseCost) / currentSelling : 0.25;
      const targetPrice = Math.max(currentSelling, Math.round(spikeCost / (1 - baseMargin)));
      const protMarginPct = (baseMargin * 100).toFixed(1);

      const titleEl = document.getElementById("price-spike-title");
      const descEl = document.getElementById("price-spike-desc");
      if (titleEl) {
        titleEl.innerHTML = `⚠ Sourcing Price Spike Alert &bull; ${window.escapeHTML(targetProduct.skuCode)}`;
      }
      if (descEl) {
        const spikePct = (((spikeCost - baseCost) / baseCost) * 100).toFixed(1);
        descEl.innerHTML = `
          Supplier quotation for <strong>${window.escapeHTML(targetProduct.productName)}</strong> quoted unit cost of
          <strong>${db.formatINR(spikeCost)}</strong> vs baseline cost of <strong>${db.formatINR(baseCost)}</strong> (+${spikePct}% surge).
          This breaches the 10.0% alert tolerance and depresses unit margin from
          <strong>${(((currentSelling - baseCost) / currentSelling) * 100).toFixed(1)}%</strong> to
          <strong>${(((currentSelling - spikeCost) / currentSelling) * 100).toFixed(1)}%</strong>.
        `;
      }

      const rowBaseCost = document.getElementById("sim-row-base-cost");
      const rowSpikeCost = document.getElementById("sim-row-spike-cost");
      const rowProtCost = document.getElementById("sim-row-prot-cost");
      const rowBaseSell = document.getElementById("sim-row-base-sell");
      const rowSpikeSell = document.getElementById("sim-row-spike-sell");
      const rowTargetSell = document.getElementById("sim-row-target-sell");
      const rowBaseMargin = document.getElementById("sim-row-base-margin");
      const rowSpikeMargin = document.getElementById("sim-row-spike-margin");
      const rowProtMargin = document.getElementById("sim-row-prot-margin");

      if (rowBaseCost) rowBaseCost.textContent = db.formatINR(baseCost);
      if (rowSpikeCost) rowSpikeCost.textContent = db.formatINR(spikeCost);
      if (rowProtCost) rowProtCost.textContent = db.formatINR(spikeCost);
      if (rowBaseSell) rowBaseSell.textContent = db.formatINR(currentSelling);
      if (rowSpikeSell) rowSpikeSell.textContent = db.formatINR(currentSelling);
      if (rowTargetSell) rowTargetSell.textContent = db.formatINR(targetPrice);
      if (rowBaseMargin) {
        rowBaseMargin.textContent = `${(((currentSelling - baseCost) / currentSelling) * 100).toFixed(1)}%`;
      }
      if (rowSpikeMargin) {
        rowSpikeMargin.textContent = `${(((currentSelling - spikeCost) / currentSelling) * 100).toFixed(1)}% (Compressed)`;
      }
      if (rowProtMargin) rowProtMargin.textContent = `${protMarginPct}% (Protected)`;

      if (btnResolvePriceSpike) {
        btnResolvePriceSpike.textContent = `Update Catalog Price to ${db.formatINR(targetPrice)} to Safeguard ${protMarginPct}% Margin`;
        btnResolvePriceSpike.onclick = function () {
          db.resolvePriceSpike(targetProduct.productId, targetPrice);
          renderFinanceKPIs();
          renderPriceSpikeAlert();

          if (window.showToast) {
            window.showToast(
              `Catalog price for ${targetProduct.skuCode} updated to ${db.formatINR(targetPrice)}! Alert resolved & ${protMarginPct}% margin restored.`,
              "success",
            );
          }
          if (window.refreshTopbarBadges) window.refreshTopbarBadges();
        };
      }
    }

    renderPriceSpikeAlert();

    // ───────────────────────────────────────────────────────────────────────
    // 4. SPORTS SUPPLY CHAIN SHOCK SIMULATOR
    // ───────────────────────────────────────────────────────────────────────
    const supplierSlider = document.getElementById("sim-supplier-shock");
    const damageSlider = document.getElementById("sim-damage-shock");

    if (supplierSlider && damageSlider) {
      const runStressTest = function () {
        const infPct = parseFloat(supplierSlider.value) || 0;
        const defectPct = parseFloat(damageSlider.value) || 0;

        const supplierValEl = document.getElementById("sim-supplier-val");
        const damageValEl = document.getElementById("sim-damage-val");
        if (supplierValEl) supplierValEl.textContent = `+${infPct.toFixed(1)}%`;
        if (damageValEl) damageValEl.textContent = `+${defectPct.toFixed(1)}%`;

        const batProduct = (db.getProducts() || []).find(function (p) {
          return p.skuCode === "SPT-BAT-KW01" || p.sku === "SPT-BAT-KW01";
        });
        const baseCost = batProduct ? Number(batProduct.landedCost || 1450) : 1450.0;
        const currentSell = batProduct ? Number(batProduct.sellingPrice || 2450) : 2450.0;

        // Quality-adjusted effective cost formula:
        // effective_cost = (base_cost * (1 + inflation)) / (1 - defect_rate)
        const inflatedCost = baseCost * (1 + infPct / 100);
        const effectiveCost =
          defectPct < 99 ? inflatedCost / (1 - defectPct / 100) : inflatedCost;

        const erodedMargin =
          currentSell > 0 ? ((currentSell - effectiveCost) / currentSell) * 100 : 0;
        const targetMargin = (batProduct && currentSell > baseCost)
          ? (currentSell - baseCost) / currentSell
          : 0.25;
        const recommendedPrice = effectiveCost / (1 - targetMargin);

        const recPriceEl = document.getElementById("sim-rec-price");
        const erodedMarginEl = document.getElementById("sim-eroded-margin");
        const effCostEl = document.getElementById("sim-eff-cost");

        if (recPriceEl) recPriceEl.textContent = db.formatINR(recommendedPrice);
        if (erodedMarginEl) {
          erodedMarginEl.textContent = `${erodedMargin.toFixed(1)}%`;
          erodedMarginEl.style.color = erodedMargin < 15 ? "#be123c" : "#059669";
        }
        if (effCostEl) effCostEl.textContent = db.formatINR(effectiveCost);
      };

      supplierSlider.addEventListener("input", runStressTest);
      damageSlider.addEventListener("input", runStressTest);
      runStressTest();
    }
  });
})();
