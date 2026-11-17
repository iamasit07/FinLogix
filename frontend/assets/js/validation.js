/**
 * FinLogix — Legacy Unified Script Coordinator (Backward-Compatibility Wrapper)
 *
 * NOTE: The FinLogix JavaScript codebase has been modularized into domain-specific modules:
 *  - common.js      (Universal validators, Indian phone/GSTIN masks, topbar session, demo reset)
 *  - auth.js        (Login page authentication & password checks)
 *  - access.js      (User provisioning, Rule 7 manager creation, platform tenants)
 *  - procurement.js (Purchase orders, goods receipt, vendor quotations, price spike alerts)
 *  - logistics.js   (Transportation orders, freight cost calculator)
 *  - sales.js       (Customer directory, 3-step quotation wizard, stock lookup)
 *  - inventory.js   (Multi-warehouse stock tables, Buy vs Direct Transfer shortfall resolution)
 *  - approvals.js   (Approvals queue, Rule 5 Maker-Checker segregation)
 *  - finance.js     (Facility threshold persistence, price spike margin revision)
 *
 * This wrapper automatically ensures all modular scripts are loaded if a page includes validation.js.
 */
(function () {
  "use strict";

  // Prevent multiple executions if already loaded directly via script tags
  if (window.FinLogixCommonLoaded) return;

  const currentScript = document.currentScript;
  const scriptBase = currentScript
    ? currentScript.src.substring(0, currentScript.src.lastIndexOf("/") + 1)
    : "assets/js/";

  const modules = [
    "common.js",
    "auth.js",
    "access.js",
    "procurement.js",
    "logistics.js",
    "sales.js",
    "inventory.js",
    "approvals.js",
    "finance.js",
  ];

  modules.forEach((mod) => {
    const s = document.createElement("script");
    s.src = scriptBase + mod;
    s.defer = true;
    document.head.appendChild(s);
  });
})();
