/**
 * FinLogix — Core Common Utilities & Universal DOM Listeners
 * Module: common.js
 *
 * Responsibilities:
 * 1. Global Validators: Indian Mobile Phone, GSTIN, and Password Complexity
 * 2. Visual Field Feedback & HTML Escaping Helpers
 * 3. Strict Numeric & Decimal Input Filters (blocking alphabetic characters)
 * 4. Universal Topbar Active Session & Live Faculty Role Switcher
 * 5. Password Checklist Real-time Validation
 * 6. Global Demo Data Reset Controller
 * 7. Fallback Generic Toast Triggers
 */
(function () {
  "use strict";

  if (window.FinLogixCommonLoaded) return;
  window.FinLogixCommonLoaded = true;

  // --- 1. PASSWORD VALIDATION RULES ---
  const HAS_MIN_LENGTH = (val) => val.length >= 8;
  const HAS_ALPHANUMERIC = (val) => /[a-zA-Z]/.test(val) && /\d/.test(val);
  const HAS_SPECIAL_CHAR = (val) =>
    /[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(val);
  const HAS_NO_SPACES = (val) => !/\s/.test(val);

  window.validatePassword = function (password) {
    const val = String(password || "");
    return {
      minLength: HAS_MIN_LENGTH(val),
      alphanumeric: HAS_ALPHANUMERIC(val),
      specialChar: HAS_SPECIAL_CHAR(val),
      noSpaces: HAS_NO_SPACES(val),
      isValid:
        HAS_MIN_LENGTH(val) &&
        HAS_ALPHANUMERIC(val) &&
        HAS_SPECIAL_CHAR(val) &&
        HAS_NO_SPACES(val),
    };
  };

  // --- 2. INDIAN PHONE & GSTIN VALIDATION RULES ---
  // Strictly 10 digits starting with 6, 7, 8, or 9 (no +91 prefix)
  const INDIAN_PHONE_REGEX = /^[6-9]\d{9}$/;
  // Standard 15-character Indian GSTIN format (e.g. 07AAACB2041D1ZM)
  const GSTIN_REGEX =
    /^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$/;

  window.validateIndianPhone = function (rawPhone) {
    return INDIAN_PHONE_REGEX.test(String(rawPhone || "").trim());
  };

  window.validateGSTIN = function (rawGstin) {
    return GSTIN_REGEX.test(
      String(rawGstin || "")
        .trim()
        .toUpperCase(),
    );
  };

  // --- 3. UI FIELD FEEDBACK & ESCAPING HELPERS ---
  window.setFieldFeedback = function (input, isValid, errorMsg) {
    if (!input) return;
    input.classList.toggle("is-valid", isValid);
    input.classList.toggle("is-invalid", !isValid);
    const parent = input.closest(".form-group") || input.parentElement;
    if (!parent) return;
    let fb = parent.querySelector(".dynamic-feedback");
    if (!isValid && errorMsg) {
      if (!fb) {
        fb = document.createElement("div");
        fb.className = "invalid-feedback dynamic-feedback";
        parent.appendChild(fb);
      }
      fb.textContent = errorMsg;
      fb.style.display = "block";
    } else if (fb) {
      fb.style.display = "none";
    }
  };

  window.escapeHTML = function (str) {
    if (str === null || str === undefined) return "";
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  };

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();

    // 0A. STRICT 10-DIGIT INDIAN PHONE (Starts 6-9, Digits Only, No +91)
    ["new-user-phone", "vendor-phone", "cust-new-phone"].forEach((id) => {
      const phoneInput = document.getElementById(id);
      if (!phoneInput) return;
      phoneInput.setAttribute("maxlength", "10");
      phoneInput.setAttribute("inputmode", "numeric");
      phoneInput.setAttribute("placeholder", "e.g. 9876543210 (10 digits)");

      phoneInput.addEventListener("input", () => {
        phoneInput.value = phoneInput.value.replace(/\D/g, "").slice(0, 10);
        if (!phoneInput.value) {
          phoneInput.classList.remove("is-valid", "is-invalid");
          window.setFieldFeedback(phoneInput, true, "");
          return;
        }
        const ok = window.validateIndianPhone(phoneInput.value);
        window.setFieldFeedback(
          phoneInput,
          ok,
          "Phone must be exactly 10 digits starting with 6, 7, 8, or 9.",
        );
      });
    });

    // 0A-2. STRICT INDIAN GSTIN VALIDATION (15 chars: 22AAAAA0000A1Z5)
    ["vendor-gstin", "cust-new-gstin"].forEach((id) => {
      const gstInput = document.getElementById(id);
      if (!gstInput) return;
      gstInput.setAttribute("maxlength", "15");
      gstInput.addEventListener("input", () => {
        gstInput.value = gstInput.value
          .toUpperCase()
          .replace(/[^0-9A-Z]/g, "")
          .slice(0, 15);
        if (!gstInput.value) {
          gstInput.classList.remove("is-valid", "is-invalid");
          window.setFieldFeedback(gstInput, true, "");
          return;
        }
        const ok = window.validateGSTIN(gstInput.value);
        window.setFieldFeedback(
          gstInput,
          ok,
          "Invalid GSTIN: Must be 15 characters (e.g. 07AAACB2041D1ZM).",
        );
      });
    });

    // 0B. STRICT NUMERIC-ONLY FILTER ON ALL QUANTITY, PRICE & LIMIT FIELDS
    // Integer-only fields (quantities)
    const integerFieldIds = [
      "vi-qty",
      "vi-lead",
      "quote-crs-qty",
      "quote-pipe-qty",
      "quote-flng-qty",
      "item-qty-flng",
      "item-qty-valve",
      "item-qty-pipe",
      "item-qty-crs",
    ];
    integerFieldIds.forEach((id) => {
      const el = document.getElementById(id);
      if (!el) return;
      el.setAttribute("inputmode", "numeric");
      el.addEventListener("input", () => {
        const cleaned = el.value.replace(/\D/g, "");
        if (el.value !== cleaned) el.value = cleaned;
      });
    });

    // Decimal / Currency / Percentage fields (only digits and a single decimal point allowed)
    const decimalFieldIds = [
      "vi-baseline",
      "vi-quoted",
      "quote-crs-price",
      "quote-pipe-price",
      "quote-flng-price",
      "inv-gross-val",
      "freight-dist",
      "freight-weight",
      "freight-rate",
      "cust-new-limit",
      "sales-req-disc",
      "thresh-po-ggn",
      "thresh-spike-ggn",
      "thresh-disc-ggn",
      "thresh-po-noi",
      "thresh-spike-noi",
      "thresh-disc-noi",
      "thresh-po-mrt",
      "thresh-spike-mrt",
      "thresh-disc-mrt",
    ];
    decimalFieldIds.forEach((id) => {
      const el = document.getElementById(id);
      if (!el) return;
      el.setAttribute("inputmode", "decimal");
      el.addEventListener("input", () => {
        let val = el.value.replace(/[^0-9.]/g, "");
        const parts = val.split(".");
        if (parts.length > 2) {
          val = parts[0] + "." + parts.slice(1).join("");
        }
        if (el.value !== val) el.value = val;
      });
    });

    // 0C. TOPBAR ACTIVE SESSION + LIVE FACULTY ROLE SWITCHER DROPDOWN
    const povIndicator = document.querySelector(".pov-indicator");
    if (povIndicator && currentUser) {
      const allUsers = db.getUsers();
      povIndicator.innerHTML = `
        <span>Session:</span>
        <select id="topbar-role-switcher" style="background:#ffffff;border:1px solid #059669;border-radius:4px;padding:4px 10px;font-size:13px;font-weight:700;color:#064e3b;cursor:pointer;">
          ${allUsers
            .map(
              (u) => `
            <option value="${window.escapeHTML(u.id)}" ${u.id === currentUser.id ? "selected" : ""}>
              ${window.escapeHTML(u.name)} — ${(u.roles || []).join(" + ")} (L${u.level})
            </option>
          `,
            )
            .join("")}
        </select>
      `;
      const switcher = document.getElementById("topbar-role-switcher");

      // 0C-2. DYNAMIC RBAC SIDEBAR FILTERING (Enforces Role Visibility Matrix)
      if (currentUser && currentUser.roles) {
        const roles = currentUser.roles;
        const isExecutive = currentUser.level === 1;
        const isSrMgr = roles.includes("Senior Manager");
        const isAccountant = roles.includes("Accountant");

        const navAccessRules = {
          "dashboard/index.html": isExecutive || isSrMgr || isAccountant,
          "finance/index.html": isExecutive || isAccountant,
          "inventory/index.html":
            isExecutive || isSrMgr || roles.includes("Inventory Manager"),
          "procurement/index.html":
            isExecutive || isSrMgr || roles.includes("Procurement Officer"),
          "logistics/index.html":
            isExecutive || isSrMgr || roles.includes("Logistics Manager"),
          "sales/index.html":
            isExecutive || isSrMgr || roles.includes("Sales Officer"),
          "approvals/index.html": isExecutive || isSrMgr || isAccountant,
          "access/index.html": isExecutive || isSrMgr,
        };

        // Auto-inject Analytics link into sidebar if not already present
        const navList = document.querySelector(".sidebar .nav-list");
        if (
          navList &&
          !navList.querySelector('a[href*="analytics/index.html"]')
        ) {
          const dashLi = navList.querySelector("li");
          const analyticsLi = document.createElement("li");
          analyticsLi.innerHTML = `<a href="../analytics/index.html" class="nav-link"><span>Analytics</span><span class="nav-level-pill">L1 / L2</span></a>`;
          if (dashLi && dashLi.nextSibling) {
            navList.insertBefore(analyticsLi, dashLi.nextSibling);
          } else {
            navList.appendChild(analyticsLi);
          }
        }

        document.querySelectorAll(".sidebar .nav-list li").forEach((li) => {
          const link = li.querySelector("a.nav-link");
          if (!link) return;
          const href = link.getAttribute("href") || "";
          const matchedKey = Object.keys(navAccessRules).find((k) =>
            href.endsWith(k),
          );
          if (matchedKey && !navAccessRules[matchedKey]) {
            li.style.display = "none";
          }
        });
      }
      if (switcher) {
        switcher.addEventListener("change", () => {
          const picked = db.getUser(switcher.value);
          if (picked) {
            db.setCurrentUser(picked);
            if (window.showToast) {
              window.showToast(
                `Switched active session to ${picked.name} (${picked.roles.join(", ")})`,
                "info",
              );
            }
            setTimeout(() => window.location.reload(), 350);
          }
        });
      }
    }

    // 0C-3. TOPBAR LIVE ALERTS & PENDING APPROVALS NAVIGATION BUTTONS
    window.refreshTopbarBadges = function () {
      const topbarAlertBadge = document.querySelector(".topbar .badge-danger");
      if (topbarAlertBadge) {
        const activeAlertsCount = (db.getAll().alerts || []).length;
        topbarAlertBadge.textContent = `${activeAlertsCount} Active Alert${activeAlertsCount === 1 ? "" : "s"}`;

        const alertAnchor = topbarAlertBadge.closest("a");
        const topbarRightBox = alertAnchor ? alertAnchor.parentElement : null;

        if (topbarRightBox) {
          let approvalsLink = document.getElementById("topbar-approvals-link");
          if (!approvalsLink) {
            approvalsLink = document.createElement("a");
            approvalsLink.id = "topbar-approvals-link";
            approvalsLink.href = "../approvals/index.html";
            approvalsLink.style.textDecoration = "none";
            // Insert right beside the Active Alerts button
            topbarRightBox.insertBefore(approvalsLink, alertAnchor.nextSibling);
          }

          const pendingApprovalsCount = (db.getApprovals() || []).filter(
            (a) => a.state !== "Approved" && a.state !== "Rejected",
          ).length;

          approvalsLink.innerHTML = `
            <span class="badge ${pendingApprovalsCount > 0 ? "badge-warn" : "badge-success"}">
              ${pendingApprovalsCount} Pending Approval${pendingApprovalsCount === 1 ? "" : "s"}
            </span>
          `;
        }
      }
    };

    window.refreshTopbarBadges();

    // 0D. LIVE PASSWORD COMPLEXITY CHECKLIST & CONFIRM MATCH
    document.querySelectorAll(".password-field").forEach((input) => {
      const wrapper = input.closest(".form-group");
      if (!wrapper) return;
      const itemLength = wrapper.querySelector(".checklist-length");
      const itemAlpha = wrapper.querySelector(".checklist-alphanumeric");
      const itemSpecial = wrapper.querySelector(".checklist-special");

      input.addEventListener("input", () => {
        const val = input.value;
        const res = window.validatePassword(val);
        if (itemLength) itemLength.classList.toggle("met", res.minLength);
        if (itemAlpha) itemAlpha.classList.toggle("met", res.alphanumeric);
        if (itemSpecial) itemSpecial.classList.toggle("met", res.specialChar);
        if (val.length === 0) {
          input.classList.remove("is-valid", "is-invalid");
        } else {
          input.classList.toggle("is-valid", res.isValid);
          input.classList.toggle("is-invalid", !res.isValid);
        }
      });
    });

    const newPassEl = document.getElementById("new-user-password");
    const confirmPassEl = document.getElementById("new-user-confirm-password");
    if (newPassEl && confirmPassEl) {
      confirmPassEl.addEventListener("input", () => {
        if (!confirmPassEl.value) {
          confirmPassEl.classList.remove("is-valid", "is-invalid");
          return;
        }
        const matches =
          confirmPassEl.value === newPassEl.value &&
          window.validatePassword(newPassEl.value).isValid;
        window.setFieldFeedback(
          confirmPassEl,
          matches,
          "Confirm password must match the valid password.",
        );
      });
    }

    // 0E. RESET DEMO DATA BUTTON CONTROLLER
    const btnResetDb = document.getElementById("btn-reset-db");
    if (btnResetDb) {
      btnResetDb.addEventListener("click", (e) => {
        e.preventDefault();
        db.reset();
        if (window.showToast) {
          window.showToast(
            "Demo database successfully reset to factory seed values!",
            "success",
          );
        }
        setTimeout(() => window.location.reload(), 350);
      });
    }

    // 0F. FALLBACK TOAST TRIGGERS
    document.querySelectorAll(".btn-toast-trigger").forEach((btn) => {
      if (
        btn.classList.contains("btn-resolve-transfer") ||
        btn.classList.contains("btn-resolve-buy") ||
        btn.classList.contains("btn-save-threshold") ||
        btn.classList.contains("btn-submit-vendor-quote") ||
        btn.id === "btn-submit-quote-approval" ||
        btn.id === "btn-finalize-sales-order"
      ) {
        return;
      }
      btn.addEventListener("click", () => {
        const msg =
          btn.getAttribute("data-toast-msg") ||
          "Action completed successfully.";
        const type = btn.getAttribute("data-toast-type") || "success";
        if (window.showToast) window.showToast(msg, type);
      });
    });
  });
})();
