/**
 * FinLogix — Core Common Utilities & Universal DOM Listeners
 * Victory Sports Emporium — Single-Shop Staff RBAC
 *
 * Responsibilities:
 * 1. Global Validators: Indian Mobile Phone, GSTIN, and Password Complexity
 * 2. Visual Field Feedback & HTML Escaping Helpers
 * 3. Strict Numeric & Decimal Input Filters (blocking alphabetic characters)
 * 4. Universal Topbar Active Session & Live Faculty Role Switcher (5 VSE users)
 * 5. Dynamic RBAC Sidebar Filtering (Victory Sports Emporium roles)
 * 6. Analytics sidebar auto-inject
 * 7. Live Active Alerts + Pending Approvals topbar badges
 * 8. Password Checklist Real-time Validation
 * 9. Global Demo Data Reset Controller
 * 10. Fallback Generic Toast Triggers
 */
(function () {
  "use strict";

  if (window.FinLogixCommonLoaded) return;
  window.FinLogixCommonLoaded = true;

  // --- 1. PASSWORD VALIDATION RULES ---
  var HAS_MIN_LENGTH = function (val) {
    return val.length >= 8;
  };
  var HAS_ALPHANUMERIC = function (val) {
    return /[a-zA-Z]/.test(val) && /\d/.test(val);
  };
  var HAS_SPECIAL_CHAR = function (val) {
    return /[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(val);
  };
  var HAS_NO_SPACES = function (val) {
    return !/\s/.test(val);
  };

  window.validatePassword = function (password) {
    var val = String(password || "");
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
  var INDIAN_PHONE_REGEX = /^[6-9]\d{9}$/;
  var GSTIN_REGEX =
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
    var parent = input.closest(".form-group") || input.parentElement;
    if (!parent) return;
    var fb = parent.querySelector(".dynamic-feedback");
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

  document.addEventListener("DOMContentLoaded", function () {
    var db = window.FinLogixDB;
    if (!db) return;

    var currentUser = db.getCurrentUser();

    // 0A. STRICT 10-DIGIT INDIAN PHONE
    ["new-user-phone", "vendor-phone", "cust-new-phone"].forEach(
      function (id) {
        var phoneInput = document.getElementById(id);
        if (!phoneInput) return;
        phoneInput.setAttribute("maxlength", "10");
        phoneInput.setAttribute("inputmode", "numeric");
        phoneInput.setAttribute(
          "placeholder",
          "e.g. 9876543210 (10 digits)",
        );

        phoneInput.addEventListener("input", function () {
          phoneInput.value = phoneInput.value
            .replace(/\D/g, "")
            .slice(0, 10);
          if (!phoneInput.value) {
            phoneInput.classList.remove("is-valid", "is-invalid");
            window.setFieldFeedback(phoneInput, true, "");
            return;
          }
          var ok = window.validateIndianPhone(phoneInput.value);
          window.setFieldFeedback(
            phoneInput,
            ok,
            "Phone must be exactly 10 digits starting with 6, 7, 8, or 9.",
          );
        });
      },
    );

    // 0A-2. STRICT INDIAN GSTIN VALIDATION
    ["vendor-gstin", "cust-new-gstin"].forEach(function (id) {
      var gstInput = document.getElementById(id);
      if (!gstInput) return;
      gstInput.setAttribute("maxlength", "15");
      gstInput.addEventListener("input", function () {
        gstInput.value = gstInput.value
          .toUpperCase()
          .replace(/[^0-9A-Z]/g, "")
          .slice(0, 15);
        if (!gstInput.value) {
          gstInput.classList.remove("is-valid", "is-invalid");
          window.setFieldFeedback(gstInput, true, "");
          return;
        }
        var ok = window.validateGSTIN(gstInput.value);
        window.setFieldFeedback(
          gstInput,
          ok,
          "Invalid GSTIN: Must be 15 characters (e.g. 07AAACB2041D1ZM).",
        );
      });
    });

    // 0B. STRICT NUMERIC-ONLY FILTER ON QUANTITY, PRICE & LIMIT FIELDS
    var integerFieldIds = [
      "vi-qty",
      "vi-lead",
      "quote-qty",
      "item-qty",
    ];
    integerFieldIds.forEach(function (id) {
      var el = document.getElementById(id);
      if (!el) return;
      el.setAttribute("inputmode", "numeric");
      el.addEventListener("input", function () {
        var cleaned = el.value.replace(/\D/g, "");
        if (el.value !== cleaned) el.value = cleaned;
      });
    });

    var decimalFieldIds = [
      "vi-baseline",
      "vi-quoted",
      "quote-price",
      "cust-new-limit",
      "sales-req-disc",
      "policy-po-limit",
      "policy-spike-pct",
      "policy-disc-pct",
      "policy-defect-pct",
      "policy-ontime-pct",
      "delivery-charge",
    ];
    decimalFieldIds.forEach(function (id) {
      var el = document.getElementById(id);
      if (!el) return;
      el.setAttribute("inputmode", "decimal");
      el.addEventListener("input", function () {
        var val = el.value.replace(/[^0-9.]/g, "");
        var parts = val.split(".");
        if (parts.length > 2) {
          val = parts[0] + "." + parts.slice(1).join("");
        }
        if (el.value !== val) el.value = val;
      });
    });

    // ═════════════════════════════════════════════════════════════════════
    // 0C. TOPBAR ACTIVE SESSION + LIVE ROLE SWITCHER (5 Victory Sports Emporium users)
    // ═════════════════════════════════════════════════════════════════════
    var povIndicator = document.querySelector(".pov-indicator");
    if (povIndicator && currentUser) {
      var allUsers = db.getUsers();
      povIndicator.innerHTML =
        '<span>Session:</span>' +
        '<select id="topbar-role-switcher" style="background:#ffffff;border:1px solid #059669;border-radius:4px;padding:4px 10px;font-size:13px;font-weight:700;color:#064e3b;cursor:pointer;">' +
        allUsers
          .map(function (u) {
            var selected =
              u.userId === currentUser.userId ? " selected" : "";
            return (
              '<option value="' +
              window.escapeHTML(u.userId) +
              '"' +
              selected +
              ">" +
              window.escapeHTML(u.fullName) +
              " — " +
              (u.roles || []).join(" + ") +
              " (L" +
              u.level +
              ")" +
              "</option>"
            );
          })
          .join("") +
        "</select>";

      var switcher = document.getElementById("topbar-role-switcher");

      // Helper to determine default module route per role
      function getDefaultRoute(user) {
        var isSubdir = window.location.pathname.indexOf("/dashboard/") !== -1 ||
                       window.location.pathname.indexOf("/analytics/") !== -1 ||
                       window.location.pathname.indexOf("/finance/") !== -1 ||
                       window.location.pathname.indexOf("/inventory/") !== -1 ||
                       window.location.pathname.indexOf("/procurement/") !== -1 ||
                       window.location.pathname.indexOf("/sales/") !== -1 ||
                       window.location.pathname.indexOf("/approvals/") !== -1 ||
                       window.location.pathname.indexOf("/access/") !== -1;
        var prefix = isSubdir ? "../" : "";
        var roles = user.roles || [];
        var roleCodes = user.roleCodes || [];
        if (user.level <= 2 || roles.indexOf("Shop Owner") !== -1 || roles.indexOf("Accountant") !== -1) {
          return prefix + "dashboard/index.html";
        }
        if (roles.indexOf("Storekeeper") !== -1 || roleCodes.indexOf("ROLE_STOREKEEPER") !== -1) {
          return prefix + "inventory/index.html";
        }
        if (roles.indexOf("Procurement Clerk") !== -1 || roleCodes.indexOf("ROLE_PROCUREMENT_CLERK") !== -1) {
          return prefix + "procurement/index.html";
        }
        if (roles.indexOf("Sales Officer") !== -1 || roleCodes.indexOf("ROLE_SALES_OFFICER") !== -1) {
          return prefix + "sales/index.html";
        }
        return prefix + "dashboard/index.html";
      }

      function isPageAllowed(user) {
        if (!user) return true;
        var roles = user.roles || [];
        var roleCodes = user.roleCodes || [];
        var isOwner = user.level === 1;
        var isAccountant = roles.indexOf("Accountant") !== -1 || roleCodes.indexOf("ROLE_ACCOUNTANT") !== -1;
        var isStorekeeper = roles.indexOf("Storekeeper") !== -1 || roleCodes.indexOf("ROLE_STOREKEEPER") !== -1;
        var isProcurementClerk = roles.indexOf("Procurement Clerk") !== -1 || roleCodes.indexOf("ROLE_PROCUREMENT_CLERK") !== -1;
        var isSalesOfficer = roles.indexOf("Sales Officer") !== -1 || roleCodes.indexOf("ROLE_SALES_OFFICER") !== -1;

        var navRules = {
          "dashboard/": isOwner || isAccountant,
          "analytics/": isOwner || isAccountant,
          "finance/": isOwner || isAccountant,
          "inventory/": isOwner || isStorekeeper || isProcurementClerk || isSalesOfficer,
          "procurement/": isOwner || isStorekeeper || isProcurementClerk,
          "sales/": isOwner || isSalesOfficer,
          "approvals/": isOwner || isAccountant,
          "access/": isOwner
        };

        var path = window.location.pathname;
        for (var key in navRules) {
          if (path.indexOf("/" + key) !== -1) {
            return !!navRules[key];
          }
        }
        return true;
      }

      // Check access on initial page load
      if (currentUser && !isPageAllowed(currentUser)) {
        window.location.href = getDefaultRoute(currentUser);
        return;
      }

      // Auto-inject Analytics link into sidebar if not already present
      var navList = document.querySelector(".sidebar .nav-list");
      if (
        navList &&
        !navList.querySelector('a[href*="analytics/index.html"]')
      ) {
        var dashLi = navList.querySelector("li");
        var analyticsLi = document.createElement("li");
        analyticsLi.innerHTML =
          '<a href="../analytics/index.html" class="nav-link">' +
          "<span>Analytics</span>" +
          '<span class="nav-level-pill">L1 / L2</span>' +
          "</a>";
        if (dashLi && dashLi.nextSibling) {
          navList.insertBefore(analyticsLi, dashLi.nextSibling);
        } else if (navList) {
          navList.appendChild(analyticsLi);
        }
      }

      // Filter sidebar links based on RBAC
      if (currentUser && currentUser.roles) {
        var roles = currentUser.roles;
        var roleCodes = currentUser.roleCodes || [];
        var isOwner = currentUser.level === 1;
        var isAccountant = roles.indexOf("Accountant") !== -1 || roleCodes.indexOf("ROLE_ACCOUNTANT") !== -1;
        var isStorekeeper = roles.indexOf("Storekeeper") !== -1 || roleCodes.indexOf("ROLE_STOREKEEPER") !== -1;
        var isProcurementClerk = roles.indexOf("Procurement Clerk") !== -1 || roleCodes.indexOf("ROLE_PROCUREMENT_CLERK") !== -1;
        var isSalesOfficer = roles.indexOf("Sales Officer") !== -1 || roleCodes.indexOf("ROLE_SALES_OFFICER") !== -1;

        var navAccessRules = {
          "dashboard/index.html": isOwner || isAccountant,
          "analytics/index.html": isOwner || isAccountant,
          "finance/index.html": isOwner || isAccountant,
          "inventory/index.html":
            isOwner || isStorekeeper || isProcurementClerk || isSalesOfficer,
          "procurement/index.html":
            isOwner || isStorekeeper || isProcurementClerk,
          "sales/index.html": isOwner || isSalesOfficer,
          "approvals/index.html": isOwner || isAccountant,
          "access/index.html": isOwner,
        };

        document
          .querySelectorAll(".sidebar .nav-list li")
          .forEach(function (li) {
            var link = li.querySelector("a.nav-link");
            if (!link) return;
            var href = link.getAttribute("href") || "";
            var matchedKey = Object.keys(navAccessRules).find(function (k) {
              return href.indexOf(k) !== -1;
            });
            if (matchedKey && !navAccessRules[matchedKey]) {
              li.style.display = "none";
            }
          });
      }

      if (switcher) {
        switcher.addEventListener("change", function () {
          var picked = db.getUser(switcher.value);
          if (picked) {
            db.setCurrentUser(picked);
            if (window.showToast) {
              window.showToast(
                "Switched active session to " +
                  picked.fullName +
                  " (" +
                  (picked.roles || []).join(", ") +
                  ")",
                "info",
              );
            }
            setTimeout(function () {
              if (!isPageAllowed(picked)) {
                window.location.href = getDefaultRoute(picked);
              } else {
                window.location.reload();
              }
            }, 350);
          }
        });
      }
    }

    // ═════════════════════════════════════════════════════════════════════
    // 0C-3. TOPBAR LIVE ALERTS & PENDING APPROVALS BADGES (Hidden for L3)
    // ═════════════════════════════════════════════════════════════════════
    window.refreshTopbarBadges = function () {
      var topbarAlertBadge = document.querySelector(".topbar .badge-danger");
      var alertAnchor = topbarAlertBadge ? topbarAlertBadge.closest("a") : null;
      var approvalsLink = document.getElementById("topbar-approvals-link");

      var user = db.getCurrentUser();
      var isLevel3 = user && user.level > 2;

      // Hide topbar alerts and approvals badges for Level 3 operational users
      if (isLevel3) {
        if (alertAnchor) alertAnchor.style.display = "none";
        else if (topbarAlertBadge) topbarAlertBadge.style.display = "none";
        if (approvalsLink) approvalsLink.style.display = "none";
        return;
      } else {
        if (alertAnchor) alertAnchor.style.display = "";
        else if (topbarAlertBadge) topbarAlertBadge.style.display = "";
        if (approvalsLink) approvalsLink.style.display = "";
      }

      if (topbarAlertBadge) {
        var activeAlertsCount = (db.getActiveAlerts
          ? db.getActiveAlerts()
          : (db.getAlerts ? db.getAlerts() : []).filter(function (a) {
              return a.status === "OPEN";
            })
        ).length;

        topbarAlertBadge.textContent =
          activeAlertsCount +
          " Active Alert" +
          (activeAlertsCount === 1 ? "" : "s");

        var topbarRightBox = alertAnchor
          ? alertAnchor.parentElement
          : null;

        if (topbarRightBox) {
          if (!approvalsLink) {
            approvalsLink = document.createElement("a");
            approvalsLink.id = "topbar-approvals-link";
            approvalsLink.href = "../approvals/index.html";
            approvalsLink.style.textDecoration = "none";
            topbarRightBox.insertBefore(
              approvalsLink,
              alertAnchor.nextSibling,
            );
          }

          var pendingApprovalsCount = (db.getApprovals() || []).filter(
            function (a) {
              return a.status === "PENDING";
            },
          ).length;

          approvalsLink.innerHTML =
            '<span class="badge ' +
            (pendingApprovalsCount > 0
              ? "badge-warn"
              : "badge-success") +
            '">' +
            pendingApprovalsCount +
            " Pending Approval" +
            (pendingApprovalsCount === 1 ? "" : "s") +
            "</span>";
        }
      }
    };

    window.refreshTopbarBadges();

    // ═════════════════════════════════════════════════════════════════════
    // 0D. LIVE PASSWORD COMPLEXITY CHECKLIST & CONFIRM MATCH
    // ═════════════════════════════════════════════════════════════════════
    document.querySelectorAll(".password-field").forEach(function (input) {
      var wrapper = input.closest(".form-group");
      if (!wrapper) return;
      var itemLength = wrapper.querySelector(".checklist-length");
      var itemAlpha = wrapper.querySelector(".checklist-alphanumeric");
      var itemSpecial = wrapper.querySelector(".checklist-special");

      input.addEventListener("input", function () {
        var val = input.value;
        var res = window.validatePassword(val);
        if (itemLength)
          itemLength.classList.toggle("met", res.minLength);
        if (itemAlpha)
          itemAlpha.classList.toggle("met", res.alphanumeric);
        if (itemSpecial)
          itemSpecial.classList.toggle("met", res.specialChar);
        if (val.length === 0) {
          input.classList.remove("is-valid", "is-invalid");
        } else {
          input.classList.toggle("is-valid", res.isValid);
          input.classList.toggle("is-invalid", !res.isValid);
        }
      });
    });

    var newPassEl = document.getElementById("new-user-password");
    var confirmPassEl = document.getElementById(
      "new-user-confirm-password",
    );
    if (newPassEl && confirmPassEl) {
      confirmPassEl.addEventListener("input", function () {
        if (!confirmPassEl.value) {
          confirmPassEl.classList.remove("is-valid", "is-invalid");
          return;
        }
        var matches =
          confirmPassEl.value === newPassEl.value &&
          window.validatePassword(newPassEl.value).isValid;
        window.setFieldFeedback(
          confirmPassEl,
          matches,
          "Confirm password must match the valid password.",
        );
      });
    }



    // ═════════════════════════════════════════════════════════════════════
    // 0F. FALLBACK TOAST TRIGGERS
    // ═════════════════════════════════════════════════════════════════════
    document
      .querySelectorAll(".btn-toast-trigger")
      .forEach(function (btn) {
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
        btn.addEventListener("click", function () {
          var msg =
            btn.getAttribute("data-toast-msg") ||
            "Action completed successfully.";
          var type =
            btn.getAttribute("data-toast-type") || "success";
          if (window.showToast) window.showToast(msg, type);
        });
      });
  });
})();
