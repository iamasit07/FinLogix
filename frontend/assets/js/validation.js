/**
 * FinLogix — Complete DOM-to-LocalStorage Synchronization & Strict Validation Controller
 * Enforces:
 * 1. Strict 10-digit Indian Mobile Number validation (starts with 6-9, digits-only input)
 * 2. Strict numeric-only input blocking on all quantity, currency, distance, weight & % fields
 * 3. Full password complexity rules (8+ chars, alphanumeric, special character) across Login, Create & Update
 * 4. All 7 SGB Business Rules + Maker-Checker Segregation of Duties
 */
(function () {
  "use strict";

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

  // --- 2. INDIAN PHONE NUMBER VALIDATION RULE ---
  // Strictly 10 digits starting with 6, 7, 8, or 9 (no +91)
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

  function setFieldFeedback(input, isValid, errorMsg) {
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
  }

  function escapeHTML(str) {
    if (str === null || str === undefined) return "";
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    let currentUser = db.getCurrentUser();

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
          setFieldFeedback(phoneInput, true, "");
          return;
        }
        const ok = window.validateIndianPhone(phoneInput.value);
        setFieldFeedback(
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
          setFieldFeedback(gstInput, true, "");
          return;
        }
        const ok = window.validateGSTIN(gstInput.value);
        setFieldFeedback(
          gstInput,
          ok,
          "Invalid GSTIN: Must be 15 characters (e.g. 07AAACB2041D1ZM).",
        );
      });
    });

    // =========================================================================
    // 0B. STRICT NUMERIC-ONLY FILTER ON ALL QUANTITY, PRICE & LIMIT FIELDS
    // =========================================================================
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
        // Strip letters and unauthorized symbols; allow only digits and one '.'
        let val = el.value.replace(/[^0-9.]/g, "");
        const parts = val.split(".");
        if (parts.length > 2) {
          val = parts[0] + "." + parts.slice(1).join("");
        }
        if (el.value !== val) el.value = val;
      });
    });

    // =========================================================================
    // 0C. TOPBAR ACTIVE SESSION + LIVE FACULTY ROLE SWITCHER DROPDOWN
    // =========================================================================
    const povIndicator = document.querySelector(".pov-indicator");
    if (povIndicator && currentUser) {
      const allUsers = db.getUsers();
      povIndicator.innerHTML = `
        <span>Session:</span>
        <select id="topbar-role-switcher" style="background:#ffffff;border:1px solid #059669;border-radius:4px;padding:4px 10px;font-size:13px;font-weight:700;color:#064e3b;cursor:pointer;">
          ${allUsers
            .map(
              (u) => `
            <option value="${escapeHTML(u.id)}" ${u.id === currentUser.id ? "selected" : ""}>
              ${escapeHTML(u.name)} — ${(u.roles || []).join(" + ")} (L${u.level})
            </option>
          `,
            )
            .join("")}
        </select>
      `;
      const switcher = document.getElementById("topbar-role-switcher");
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

    const topbarAlertBadge = document.querySelector(".topbar .badge-danger");
    if (topbarAlertBadge) {
      const activeAlertsCount = (db.getAll().alerts || []).length;
      topbarAlertBadge.textContent = `${activeAlertsCount} Active Alert${activeAlertsCount === 1 ? "" : "s"}`;
    }

    // =========================================================================
    // 1. LOGIN PAGE HANDLER WITH STRICT PASSWORD CHECK (frontend/index.html)
    // =========================================================================
    const loginForm = document.getElementById("form-login");
    if (loginForm) {
      const emailInput = document.getElementById("login-email");
      const passInput = document.getElementById("login-password");
      const passFeedback =
        passInput?.parentElement?.querySelector(".invalid-feedback");
      if (passFeedback) {
        passFeedback.textContent =
          "Password must be 8+ chars, include letters, numbers, and a special character (!@#$...).";
      }

      document.querySelectorAll(".demo-user-pill").forEach((pill) => {
        pill.addEventListener("click", () => {
          const email = pill.getAttribute("data-email");
          const pass = pill.getAttribute("data-pass") || "FinLogix@2026";
          if (emailInput) {
            emailInput.value = email;
            emailInput.classList.remove("is-invalid");
            emailInput.classList.add("is-valid");
          }
          if (passInput) {
            passInput.value = pass;
            passInput.classList.remove("is-invalid");
            passInput.classList.add("is-valid");
          }
        });
      });

      if (passInput) {
        passInput.addEventListener("input", () => {
          const check = window.validatePassword(passInput.value);
          passInput.classList.toggle("is-valid", check.isValid);
          passInput.classList.toggle("is-invalid", !check.isValid);
        });
      }

      loginForm.addEventListener("submit", (e) => {
        e.preventDefault();
        const emailVal = emailInput ? emailInput.value.trim() : "";
        const passVal = passInput ? passInput.value : "";
        const emailOk = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailVal);
        const passCheck = window.validatePassword(passVal);

        if (emailInput) {
          emailInput.classList.toggle("is-valid", emailOk);
          emailInput.classList.toggle("is-invalid", !emailOk);
        }
        if (passInput) {
          passInput.classList.toggle("is-valid", passCheck.isValid);
          passInput.classList.toggle("is-invalid", !passCheck.isValid);
        }

        if (!emailOk || !passCheck.isValid) {
          if (window.showToast) {
            window.showToast(
              !emailOk
                ? "Please enter a valid corporate email address."
                : "Invalid password: Must be 8+ characters with letters, numbers & a special character (!@#$...).",
              "error",
            );
          }
          return;
        }

        let user = db.getUser(emailVal);
        if (!user) {
          user = db.getUsers()[0];
        }
        db.setCurrentUser(user);
        if (window.showToast) {
          window.showToast(
            `Signed in as ${user.name}! Redirecting...`,
            "success",
          );
        }
        setTimeout(() => {
          window.location.href = "dashboard/index.html";
        }, 450);
      });
    }

    // =========================================================================
    // 2. LIVE PASSWORD COMPLEXITY CHECKLIST & CONFIRM MATCH
    // =========================================================================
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
        setFieldFeedback(
          confirmPassEl,
          matches,
          "Confirm password must match the valid password.",
        );
      });
    }

    // =========================================================================
    // 3. ACCESS MODULE: USER PROVISIONING, EDIT & RULE 7 (access/index.html)
    // =========================================================================
    const employeeTableBody = document.querySelector("#employee-table tbody");
    const updateSelectEl = document.getElementById("update-user-select");

    const cbNewSen = document.getElementById("cb-new-sen");
    const cbNewAcc = document.getElementById("cb-new-acc");
    if (cbNewSen && cbNewAcc) {
      const isOwner = currentUser && currentUser.level === 1;
      cbNewSen.disabled = !isOwner;
      cbNewAcc.disabled = !isOwner;
    }

    function populateUpdateUserForm(userId) {
      const u = db.getUser(userId);
      if (!u) return;
      if (updateSelectEl) updateSelectEl.value = u.id;
      const emailInput = document.getElementById("update-user-email");
      const authInput = document.getElementById("update-user-authority");
      const facSelect = document.getElementById("update-user-facilities");
      const statusSelect = document.getElementById("update-user-status");
      const selectedBadge = document.querySelector(
        "#update-mode .card-header .badge-success",
      );

      if (emailInput) emailInput.value = u.email || "";
      if (authInput) authInput.value = u.authorityLevel || `Level ${u.level}`;
      if (selectedBadge) selectedBadge.textContent = `User Selected: ${u.name}`;

      if (statusSelect) {
        statusSelect.value =
          u.status === "Suspended"
            ? "Suspended (Access Paused)"
            : u.status === "Revoked"
              ? "Revoked (Departed Personnel)"
              : "Active (Unrestricted)";
      }
      if (facSelect && u.facilities && u.facilities.length) {
        Array.from(facSelect.options).forEach((opt) => {
          if (opt.text.includes(u.facilities[0])) facSelect.value = opt.value;
        });
      }

      const roles = u.roles || [];
      const roleMap = {
        "cb-up-proc": "Procurement Officer",
        "cb-up-inv": "Inventory Manager",
        "cb-up-log": "Logistics Manager",
        "cb-up-sales": "Sales Officer",
        "cb-up-sen": "Senior Manager",
        "cb-up-acc": "Accountant",
      };
      Object.entries(roleMap).forEach(([cbId, roleName]) => {
        const cb = document.getElementById(cbId);
        if (cb) {
          cb.checked = roles.includes(roleName);
          cb.disabled =
            (roleName === "Senior Manager" || roleName === "Accountant") &&
            currentUser.level !== 1;
        }
      });
    }

    function renderUpdateDropdown() {
      if (!updateSelectEl) return;
      const users = db.getUsers();
      const prevVal = updateSelectEl.value;
      updateSelectEl.innerHTML = users
        .map(
          (u) => `
        <option value="${escapeHTML(u.id)}">${escapeHTML(u.name)} • ${escapeHTML(u.department)} (Level ${u.level})</option>
      `,
        )
        .join("");
      const targetId = users.some((u) => u.id === prevVal)
        ? prevVal
        : users[1]
          ? users[1].id
          : users[0]?.id;
      if (targetId) populateUpdateUserForm(targetId);
    }

    if (updateSelectEl) {
      updateSelectEl.addEventListener("change", () => {
        populateUpdateUserForm(updateSelectEl.value);
      });
    }

    function renderEmployeeTable() {
      if (!employeeTableBody) return;
      const users = db.getUsers();
      employeeTableBody.innerHTML = users
        .map(
          (u) => `
        <tr data-user-id="${escapeHTML(u.id)}">
          <td><strong>${escapeHTML(u.name)}</strong></td>
          <td>${escapeHTML(u.email)}</td>
          <td>${escapeHTML(u.department)}</td>
          <td>${(u.roles || []).map((r) => `<span class="badge badge-success" style="margin-right:4px;">${escapeHTML(r)}</span>`).join("")}</td>
          <td><strong>${escapeHTML(u.authorityLevel)}</strong></td>
          <td>${escapeHTML((u.facilities || []).join(", "))}</td>
          <td><span class="badge ${u.status === "Active" ? "badge-success" : "badge-danger"}">${escapeHTML(u.status || "Active")}</span></td>
          <td>
            <div style="display:flex;gap:6px;align-items:center;">
              <a href="#update-mode" class="btn btn-secondary btn-sm btn-edit-user" data-user-id="${escapeHTML(u.id)}">Edit &rarr;</a>
              <button type="button" class="btn-table-del btn-delete-user" data-user-id="${escapeHTML(u.id)}">&times; Delete</button>
            </div>
          </td>
        </tr>
      `,
        )
        .join("");

      employeeTableBody.querySelectorAll(".btn-delete-user").forEach((btn) => {
        btn.addEventListener("click", (e) => {
          e.preventDefault();
          const userId = btn.getAttribute("data-user-id");
          const u = db.getUser(userId);
          if (db.deleteUser(userId)) {
            renderEmployeeTable();
            renderUpdateDropdown();
            if (window.showToast)
              window.showToast(
                `User account ${u ? u.name : userId} removed.`,
                "info",
              );
          }
        });
      });

      employeeTableBody.querySelectorAll(".btn-edit-user").forEach((btn) => {
        btn.addEventListener("click", () => {
          const userId = btn.getAttribute("data-user-id");
          populateUpdateUserForm(userId);
        });
      });
    }

    if (employeeTableBody) {
      renderEmployeeTable();
      renderUpdateDropdown();
    }

    const tenantsTableBody = document.querySelector("#tenants-table tbody");
    function renderTenantsTable() {
      if (!tenantsTableBody) return;
      const tenants = db.getTenants();
      tenantsTableBody.innerHTML = tenants
        .map(
          (t) => `
        <tr>
          <td><strong>${escapeHTML(t.id)}</strong></td>
          <td>${escapeHTML(t.business)}</td>
          <td>${escapeHTML(t.owner)}</td>
          <td>${escapeHTML(String(t.usersCount))} Accounts</td>
          <td>${escapeHTML(String(t.facilitiesCount))} Facilities</td>
          <td><span class="badge ${t.status === "Optimal" ? "badge-success" : "badge-danger"}">${escapeHTML(t.status)}</span></td>
          <td><span class="badge ${t.compliance === "Compliant" ? "badge-success" : "badge-danger"}">${escapeHTML(t.compliance)}</span></td>
          <td>
            <button type="button" class="btn ${t.status === "Suspended" ? "btn-primary" : "btn-danger"} btn-sm btn-toggle-tenant" data-tenant-id="${escapeHTML(t.id)}">
              ${t.status === "Suspended" ? "Restore Access" : "Suspend Access"}
            </button>
          </td>
        </tr>
      `,
        )
        .join("");

      tenantsTableBody.querySelectorAll(".btn-toggle-tenant").forEach((btn) => {
        btn.addEventListener("click", () => {
          const tid = btn.getAttribute("data-tenant-id");
          const updated = db.toggleTenantStatus(tid);
          if (updated) {
            renderTenantsTable();
            if (window.showToast) {
              window.showToast(
                `Tenant ${updated.business} status updated to ${updated.status}.`,
                updated.status === "Suspended" ? "warn" : "success",
              );
            }
          }
        });
      });
    }
    if (tenantsTableBody) renderTenantsTable();

    // Create User Form Submit (Enforces Indian Phone + Password Complexity)
    const createUserForm = document.getElementById("form-create-user");
    if (createUserForm) {
      createUserForm.addEventListener("submit", (e) => {
        e.preventDefault();
        const nameInput = document.getElementById("new-user-name");
        const emailInput = document.getElementById("new-user-email");
        const phoneInput = document.getElementById("new-user-phone");
        const deptSelect = document.getElementById("new-user-dept");
        const facilitySelect = document.getElementById("new-user-facility");
        const passwordInput = document.getElementById("new-user-password");
        const confirmInput = document.getElementById(
          "new-user-confirm-password",
        );

        if (!nameInput?.value.trim() || !emailInput?.value.includes("@")) {
          if (window.showToast)
            window.showToast(
              "Please enter a valid employee name and corporate email.",
              "error",
            );
          return;
        }

        // Strict Indian Phone Validation
        if (!phoneInput || !window.validateIndianPhone(phoneInput.value)) {
          setFieldFeedback(
            phoneInput,
            false,
            "Enter a valid 10-digit Indian mobile number starting with 6, 7, 8, or 9.",
          );
          if (window.showToast) {
            window.showToast(
              "Invalid Phone Number: Must follow Indian 10-digit mobile format (starts with 6, 7, 8, or 9).",
              "error",
            );
          }
          return;
        }

        // Strict Password Validation
        if (
          passwordInput &&
          !window.validatePassword(passwordInput.value).isValid
        ) {
          passwordInput.classList.add("is-invalid");
          if (window.showToast) {
            window.showToast(
              "Password must be 8+ characters, contain letters & numbers, and at least 1 special character.",
              "error",
            );
          }
          return;
        }
        if (
          confirmInput &&
          passwordInput &&
          confirmInput.value !== passwordInput.value
        ) {
          confirmInput.classList.add("is-invalid");
          if (window.showToast)
            window.showToast("Password confirmation does not match.", "error");
          return;
        }

        const roleMap = {
          "cb-new-proc": "Procurement Officer",
          "cb-new-inv": "Inventory Manager",
          "cb-new-log": "Logistics Manager",
          "cb-new-sales": "Sales Officer",
          "cb-new-sen": "Senior Manager",
          "cb-new-acc": "Accountant",
        };
        const checkedRoles = [];
        Object.entries(roleMap).forEach(([id, rName]) => {
          const cb = document.getElementById(id);
          if (cb && cb.checked) checkedRoles.push(rName);
        });
        if (checkedRoles.length === 0) checkedRoles.push("Inventory Manager");

        const hasLevel2 =
          checkedRoles.includes("Senior Manager") ||
          checkedRoles.includes("Accountant");
        if (hasLevel2 && currentUser.level !== 1) {
          if (window.showToast)
            window.showToast(
              "Rule 7 Violation: Only Business Owner (Level 1) can create Level 2 Managers.",
              "error",
            );
          return;
        }

        const newUser = {
          name: nameInput.value.trim(),
          email: emailInput.value.trim(),
          phone: phoneInput.value.trim(),
          department: deptSelect ? deptSelect.value : "Operations Management",
          roles: checkedRoles,
          authorityLevel: hasLevel2
            ? "Level 2 (Managerial)"
            : "Level 3 (Operations)",
          level: hasLevel2 ? 2 : 3,
          facilities: [
            facilitySelect ? facilitySelect.value : "All Facilities",
          ],
          status: "Active",
        };

        db.addUser(newUser);
        renderEmployeeTable();
        renderUpdateDropdown();
        if (window.showToast) {
          window.showToast(
            `User ${newUser.name} created with roles: ${checkedRoles.join(", ")}!`,
            "success",
          );
        }
        createUserForm.reset();
        createUserForm
          .querySelectorAll(".is-valid, .is-invalid")
          .forEach((el) => el.classList.remove("is-valid", "is-invalid"));
        createUserForm
          .querySelectorAll(".checklist-item.met")
          .forEach((el) => el.classList.remove("met"));
      });
    }

    // Update User Form Submit (Also validates optional password reset)
    const updateUserForm = document.getElementById("form-update-user");
    if (updateUserForm) {
      updateUserForm.addEventListener("submit", (e) => {
        e.preventDefault();
        if (!updateSelectEl) return;
        const userId = updateSelectEl.value;
        const emailInput = document.getElementById("update-user-email");
        const statusSelect = document.getElementById("update-user-status");
        const facilitySelect = document.getElementById(
          "update-user-facilities",
        );
        const updatePassInput = document.getElementById("update-user-password");

        // If user entered a new password in Reset Password, enforce full complexity rules
        if (updatePassInput && updatePassInput.value.trim().length > 0) {
          if (!window.validatePassword(updatePassInput.value).isValid) {
            updatePassInput.classList.add("is-invalid");
            if (window.showToast) {
              window.showToast(
                "Reset Password failed: Must be at least 8 characters with letters, numbers & special symbol.",
                "error",
              );
            }
            return;
          }
        }

        const roleMap = {
          "cb-up-proc": "Procurement Officer",
          "cb-up-inv": "Inventory Manager",
          "cb-up-log": "Logistics Manager",
          "cb-up-sales": "Sales Officer",
          "cb-up-sen": "Senior Manager",
          "cb-up-acc": "Accountant",
        };
        const updatedRoles = [];
        Object.entries(roleMap).forEach(([id, rName]) => {
          const cb = document.getElementById(id);
          if (cb && cb.checked) updatedRoles.push(rName);
        });
        if (updatedRoles.length === 0) updatedRoles.push("Inventory Manager");

        const hasLevel2 =
          updatedRoles.includes("Senior Manager") ||
          updatedRoles.includes("Accountant");
        const existingUser = db.getUser(userId);
        const isOwner = existingUser && existingUser.level === 1;

        const updates = {
          email: emailInput ? emailInput.value.trim() : existingUser.email,
          roles: isOwner ? ["Business Owner"] : updatedRoles,
          level: isOwner ? 1 : hasLevel2 ? 2 : 3,
          authorityLevel: isOwner
            ? "Level 1 (Full Owner)"
            : hasLevel2
              ? "Level 2 (Managerial)"
              : "Level 3 (Operations)",
          status: statusSelect?.value.includes("Suspended")
            ? "Suspended"
            : statusSelect?.value.includes("Revoked")
              ? "Revoked"
              : "Active",
          facilities: facilitySelect
            ? [facilitySelect.value]
            : ["All Facilities"],
        };

        const saved = db.updateUser(userId, updates);
        if (saved) {
          renderEmployeeTable();
          renderUpdateDropdown();
          populateUpdateUserForm(saved.id);
          if (updatePassInput) updatePassInput.value = "";
          if (window.showToast) {
            window.showToast(
              `Updated permissions and security settings for ${saved.name}!`,
              "success",
            );
          }
        }
      });
    }

    // =========================================================================
    // 4. PROCUREMENT: VENDOR QUOTES & PURCHASE ORDERS (procurement/)
    // =========================================================================
    const poTableBody =
      document.querySelector("#orders-table tbody") ||
      document.querySelector("#po-table tbody");
    function renderOrdersTable() {
      if (!poTableBody) return;
      const orders = db.getOrders();
      poTableBody.innerHTML = orders
        .map(
          (order) => `
        <tr data-po-id="${escapeHTML(order.id)}">
          <td><strong>${escapeHTML(order.id)}</strong></td>
          <td>${escapeHTML(order.vendor)}</td>
          <td><code>${escapeHTML(order.material)}</code></td>
          <td>${escapeHTML(String(order.units))}</td>
          <td><strong>${db.formatINR(order.total, false)}</strong></td>
          <td>
            <span class="badge ${
              order.status === "Approved"
                ? "badge-success"
                : order.status === "Received"
                  ? "badge-muted"
                  : order.status === "Escalated" || order.status === "Rejected"
                    ? "badge-danger"
                    : "badge-warn"
            }">${escapeHTML(order.status)}</span>
          </td>
          <td>${escapeHTML(order.invoice || "Pending")}</td>
          <td>${escapeHTML(order.carrier || "TBD")}</td>
          <td>${escapeHTML(order.estArrival || "TBD")}</td>
          <td>
            <div style="display:flex;gap:4px;align-items:center;">
              ${
                order.status === "Approved"
                  ? `
                <button type="button" class="btn btn-primary btn-sm btn-receive-po" data-po-id="${escapeHTML(order.id)}">Receive Goods</button>
              `
                  : ""
              }
              <button type="button" class="btn-table-del btn-cancel-po" data-po-id="${escapeHTML(order.id)}">&times; Cancel</button>
            </div>
          </td>
        </tr>
      `,
        )
        .join("");

      poTableBody.querySelectorAll(".btn-receive-po").forEach((btn) => {
        btn.addEventListener("click", () => {
          const poId = btn.getAttribute("data-po-id");
          if (db.receivePO(poId)) {
            renderOrdersTable();
            if (window.showToast)
              window.showToast(
                `Goods for ${poId} received and added to warehouse inventory!`,
                "success",
              );
          }
        });
      });

      poTableBody.querySelectorAll(".btn-cancel-po").forEach((btn) => {
        btn.addEventListener("click", () => {
          const poId = btn.getAttribute("data-po-id");
          if (db.deleteOrder(poId)) {
            renderOrdersTable();
            if (window.showToast)
              window.showToast(`Purchase Order ${poId} cancelled.`, "info");
          }
        });
      });
    }
    if (poTableBody) renderOrdersTable();

    const vendorOptionBar = document.querySelector(".vendor-option-bar");
    const quoteTableBody = document.querySelector(".workspace table tbody");
    let selectedVendorName = "Bharat Steel Corp";

    // Default items only for Bharat Steel Corp; new vendors start with []
    const DEFAULT_BHARAT_ITEMS = [
      {
        sku: "IND-CRS-200",
        desc: "Cold Rolled Steel Coil",
        baseline: 1240,
        quoted: 1420,
        qty: 500,
        leadDays: 5,
      },
      {
        sku: "IND-PIPE-100",
        desc: "Seamless Steel Pipe 100mm",
        baseline: 560,
        quoted: 565,
        qty: 150,
        leadDays: 4,
      },
      {
        sku: "IND-FLNG-50",
        desc: "Flange Coupling 50mm",
        baseline: 160,
        quoted: 160,
        qty: 400,
        leadDays: 3,
      },
    ];

    function getVendorItems(vendorName) {
      const store = JSON.parse(
        localStorage.getItem("finlogix_vendor_items") || "{}",
      );
      if (store[vendorName]) return store[vendorName];
      if (vendorName === "Bharat Steel Corp") {
        store[vendorName] = DEFAULT_BHARAT_ITEMS;
        localStorage.setItem("finlogix_vendor_items", JSON.stringify(store));
        return store[vendorName];
      }
      return []; // New or other vendors start empty so officer adds items manually
    }

    function saveVendorItems(vendorName, items) {
      const store = JSON.parse(
        localStorage.getItem("finlogix_vendor_items") || "{}",
      );
      store[vendorName] = items;
      localStorage.setItem("finlogix_vendor_items", JSON.stringify(store));
    }

    function renderVendorItemsTable() {
      if (!quoteTableBody || !window.location.pathname.includes("quote.html"))
        return;
      const items = getVendorItems(selectedVendorName);

      if (items.length === 0) {
        quoteTableBody.innerHTML = `
          <tr>
            <td colspan="9" style="text-align:center;padding:24px;color:#64748b;">
              No catalog items recorded for <strong>${escapeHTML(selectedVendorName)}</strong> yet. Click <strong>"+ Add Item"</strong> below to add items manually.
            </td>
          </tr>
        `;
        const grossInput = document.getElementById("inv-gross-val");
        if (grossInput) grossInput.value = db.formatINR(0);
        return;
      }

      let totalUnits = 0;
      let grandTotal = 0;
      let spikesCount = 0;

      const rowsHtml = items
        .map((item, idx) => {
          const lineTotal = item.quoted * item.qty;
          totalUnits += item.qty;
          grandTotal += lineTotal;
          const variancePct =
            item.baseline > 0
              ? ((item.quoted - item.baseline) / item.baseline) * 100
              : 0;
          const isSpike = variancePct > 10.0;
          if (isSpike) spikesCount++;

          return `
          <tr style="${isSpike ? "background:#fff1f2;" : ""}">
            <td>${idx + 1}</td>
            <td><strong>${escapeHTML(item.sku)}</strong></td>
            <td>${escapeHTML(item.desc)}</td>
            <td>${db.formatINR(item.baseline)}</td>
            <td><input class="form-control vi-live-price" data-idx="${idx}" type="text" value="${item.quoted}" style="width:95px;font-weight:700;${isSpike ? "color:#be123c;" : ""}" /></td>
            <td><input class="form-control vi-live-qty" data-idx="${idx}" type="text" value="${item.qty}" style="width:75px;" /></td>
            <td>${item.leadDays} Days</td>
            <td><strong>${db.formatINR(lineTotal)}</strong></td>
            <td>
              <span class="badge ${isSpike ? "badge-danger" : "badge-success"}">
                ${variancePct >= 0 ? "+" : ""}${variancePct.toFixed(1)}% (${isSpike ? "Spike Alert" : "Normal"})
              </span>
            </td>
          </tr>
        `;
        })
        .join("");

      quoteTableBody.innerHTML =
        rowsHtml +
        `
        <tr style="background:#f0fdf4;font-weight:700;">
          <td colspan="4"><strong>Quotation Total for ${escapeHTML(selectedVendorName)}</strong></td>
          <td>—</td>
          <td><strong>${totalUnits} units</strong></td>
          <td>—</td>
          <td><strong style="color:#059669;font-size:16px;">${db.formatINR(grandTotal)}</strong></td>
          <td><span class="badge ${spikesCount > 0 ? "badge-danger" : "badge-success"}">${spikesCount > 0 ? spikesCount + " Spike Detected" : "Within Limit"}</span></td>
        </tr>
      `;

      const grossInput = document.getElementById("inv-gross-val");
      if (grossInput) grossInput.value = db.formatINR(grandTotal);

      // Live edits inside rendered rows
      quoteTableBody
        .querySelectorAll(".vi-live-price, .vi-live-qty")
        .forEach((inp) => {
          inp.addEventListener("change", () => {
            const idx = parseInt(inp.getAttribute("data-idx"), 10);
            const currentItems = getVendorItems(selectedVendorName);
            if (!currentItems[idx]) return;
            if (inp.classList.contains("vi-live-price")) {
              currentItems[idx].quoted = db.parseINR(inp.value);
            } else {
              currentItems[idx].qty =
                parseInt(inp.value.replace(/\D/g, ""), 10) || 0;
            }
            saveVendorItems(selectedVendorName, currentItems);
            renderVendorItemsTable();
          });
        });
    }

    function selectVendorInUI(vendor) {
      if (!vendor) return;
      selectedVendorName = vendor.name;
      document.querySelectorAll(".card-header .card-title").forEach((el) => {
        if (el.textContent.includes("Vendor Profile"))
          el.textContent = `Vendor Profile • ${vendor.name}`;
      });
      const gstinEl = document.getElementById("vp-gstin");
      const catEl = document.getElementById("vp-cat");
      const contactEl = document.getElementById("vp-contact");
      const emailEl = document.getElementById("vp-email");
      const termsEl = document.getElementById("vp-terms");
      if (gstinEl) gstinEl.value = vendor.gstin || "";
      if (catEl) catEl.value = vendor.category || "";
      if (contactEl) contactEl.value = vendor.contact || "";
      if (emailEl) emailEl.value = vendor.email || "";
      if (termsEl) termsEl.value = vendor.terms || "";
      renderVendorItemsTable();
    }

    function renderVendorBar() {
      if (!vendorOptionBar) return;
      const vendors = db.getVendors();
      vendorOptionBar.innerHTML = vendors
        .map(
          (v) => `
        <a href="#" class="option-btn ${v.name === selectedVendorName ? "active" : ""}" data-vendor-id="${escapeHTML(v.id)}">
          <span>${escapeHTML(v.name)}</span>
          ${v.name === selectedVendorName ? '<span class="badge badge-success">Selected</span>' : ""}
        </a>
      `,
        )
        .join("");

      vendorOptionBar.querySelectorAll(".option-btn").forEach((btn) => {
        btn.addEventListener("click", (e) => {
          e.preventDefault();
          const v = db
            .getVendors()
            .find((item) => item.id === btn.getAttribute("data-vendor-id"));
          if (v) {
            selectVendorInUI(v);
            renderVendorBar();
          }
        });
      });
    }
    if (vendorOptionBar) {
      renderVendorBar();
      renderVendorItemsTable();
    }

    // Handle "+ Add Item" Modal Form Submission
    const formAddVendorItem = document.getElementById("form-add-vendor-item");
    if (formAddVendorItem) {
      formAddVendorItem.addEventListener("submit", (e) => {
        e.preventDefault();
        const sku = document
          .getElementById("vi-sku")
          ?.value.trim()
          .toUpperCase();
        const desc = document.getElementById("vi-desc")?.value.trim();
        const baseline = db.parseINR(
          document.getElementById("vi-baseline")?.value,
        );
        const quoted = db.parseINR(document.getElementById("vi-quoted")?.value);
        const qty = parseInt(document.getElementById("vi-qty")?.value, 10) || 0;
        const leadDays =
          parseInt(document.getElementById("vi-lead")?.value, 10) || 3;

        if (!sku || !desc || baseline <= 0 || quoted <= 0 || qty <= 0) {
          if (window.showToast)
            window.showToast(
              "Please enter valid SKU, description, prices, and quantity.",
              "error",
            );
          return;
        }

        const items = getVendorItems(selectedVendorName);
        items.push({ sku, desc, baseline, quoted, qty, leadDays });
        saveVendorItems(selectedVendorName, items);
        renderVendorItemsTable();
        formAddVendorItem.reset();
        window.location.hash = "";
        if (window.showToast)
          window.showToast(
            `Added ${sku} to ${selectedVendorName}'s quotation!`,
            "success",
          );
      });
    }

    // Submit Vendor Quotation Button
    const btnSubmitVendorQuote = document.querySelector(
      ".btn-submit-vendor-quote",
    );
    if (btnSubmitVendorQuote) {
      btnSubmitVendorQuote.addEventListener("click", () => {
        const items = getVendorItems(selectedVendorName);
        if (items.length === 0) {
          if (window.showToast)
            window.showToast(
              "Cannot submit an empty quotation. Please add at least 1 item.",
              "error",
            );
          return;
        }
        const firstItem = items[0];
        const refInput = document.getElementById("inv-ref-num");
        const whSelect = document.getElementById("vp-wh");
        const whCode = whSelect ? whSelect.value.split(" ")[0] : "WH-NOI-03";

        const newPO = db.createPO(
          {
            vendor: selectedVendorName,
            material: firstItem.sku,
            units: firstItem.qty,
            unitPrice: firstItem.quoted,
            facility: whCode,
            invoice: refInput ? refInput.value : "BSC-Q-2026-881",
          },
          currentUser,
        );

        if (window.showToast) {
          window.showToast(
            `Quotation submitted! Created ${newPO.id} (${db.formatINR(newPO.total, false)}) — ${newPO.status}.`,
            "success",
          );
        }
      });
    }

    // Register Vendor Form (Enforces 10-digit Phone + 15-char GSTIN + Empty Item List)
    const registerVendorForm = document.getElementById("form-register-vendor");
    if (registerVendorForm) {
      registerVendorForm.addEventListener("submit", (e) => {
        e.preventDefault();
        const vendorNameInput = document.getElementById("vendor-legal-name");
        const gstinInput = document.getElementById("vendor-gstin");
        const categorySelect = document.getElementById("vendor-category");
        const contactInput = document.getElementById("vendor-contact-person");
        const vendorPhoneInput = document.getElementById("vendor-phone");
        const termsSelect = document.getElementById("vendor-terms");

        if (!vendorNameInput?.value.trim()) {
          if (window.showToast)
            window.showToast(
              "Please enter vendor legal enterprise name.",
              "error",
            );
          return;
        }
        if (!gstinInput || !window.validateGSTIN(gstinInput.value)) {
          setFieldFeedback(
            gstinInput,
            false,
            "Enter a valid 15-character GSTIN (e.g. 07AAACB2041D1ZM).",
          );
          if (window.showToast)
            window.showToast("Invalid GSTIN format.", "error");
          return;
        }
        if (
          !vendorPhoneInput ||
          !window.validateIndianPhone(vendorPhoneInput.value)
        ) {
          setFieldFeedback(
            vendorPhoneInput,
            false,
            "Phone must be 10 digits starting with 6, 7, 8, or 9.",
          );
          if (window.showToast)
            window.showToast("Invalid 10-digit Indian phone number.", "error");
          return;
        }

        const vName = vendorNameInput.value.trim();
        const newVendor = db.addVendor({
          name: vName,
          category: categorySelect ? categorySelect.value : "Raw Materials",
          gstin: gstinInput.value.trim().toUpperCase(),
          contact: `${contactInput?.value.trim() || "Manager"} (${vendorPhoneInput.value.trim()})`,
          email:
            "sales@" + vName.toLowerCase().replace(/[^a-z0-9]/g, "") + ".in",
          terms: termsSelect ? termsSelect.value : "Net 30 Days",
        });

        saveVendorItems(vName, []); // Explicitly initialize empty item list for new vendor
        selectVendorInUI(newVendor);
        renderVendorBar();
        if (window.showToast) {
          window.showToast(
            `Vendor ${newVendor.name} registered with an empty catalog! Click "+ Add Item" to add materials.`,
            "success",
          );
        }
        window.location.hash = "";
        registerVendorForm.reset();
      });
    }

    // =========================================================================
    // 5. LOGISTICS: TRANSPORT ORDERS & FREIGHT CALCULATOR (logistics/)
    // =========================================================================
    const transportTableBody = document.querySelector("#transport-table tbody");
    function renderTransportTable() {
      if (!transportTableBody) return;
      const orders = db.getTransportOrders();
      transportTableBody.innerHTML = orders
        .map(
          (order) => `
        <tr data-to-id="${escapeHTML(order.id)}">
          <td><strong>${escapeHTML(order.id)}</strong></td>
          <td><span class="badge ${order.category === "Inter-Warehouse" ? "badge-muted" : "badge-success"}">${escapeHTML(order.category)}</span></td>
          <td><strong>${escapeHTML(order.origin)}</strong></td>
          <td>${escapeHTML(order.destination)}</td>
          <td><code>${escapeHTML(order.sku)}</code></td>
          <td>${escapeHTML(String(order.units))}</td>
          <td><strong>${db.formatINR(order.freight, false)}</strong></td>
          <td>${escapeHTML(order.carrier)}</td>
          <td>
            <span class="badge ${
              order.status === "Delivered"
                ? "badge-success"
                : order.status === "In Transit" || order.status === "Dispatched"
                  ? "badge-warn"
                  : "badge-muted"
            }">${escapeHTML(order.status)}</span>
          </td>
          <td>
            <button type="button" class="btn-table-del btn-delete-to" data-to-id="${escapeHTML(order.id)}">&times; Delete</button>
          </td>
        </tr>
      `,
        )
        .join("");

      transportTableBody.querySelectorAll(".btn-delete-to").forEach((btn) => {
        btn.addEventListener("click", () => {
          const toId = btn.getAttribute("data-to-id");
          if (db.deleteTransportOrder(toId)) {
            renderTransportTable();
            if (window.showToast)
              window.showToast(`Transportation Order ${toId} removed.`, "info");
          }
        });
      });
    }
    if (transportTableBody) renderTransportTable();

    const distInput = document.getElementById("freight-dist");
    const weightInput = document.getElementById("freight-weight");
    const rateInput = document.getElementById("freight-rate");
    const resultInput = document.getElementById("freight-result");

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
                `Transport Order ${created.id} created (${db.formatINR(totalFreight)}) with mandatory origin ${created.originCode}!`,
                "success",
              );
            }
          } catch (err) {
            if (window.showToast) window.showToast(err.message, "error");
          }
        });
      }
    }

    // =========================================================================
    // 6. SALES: 3-STEP WIZARD & QUOTATION PIPELINE (sales/)
    // =========================================================================
    const customerTableBody = document.querySelector("#customer-table tbody");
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
          <tr class="clickable-row" style="${isSelected ? "background:#ecfdf5;" : ""}" data-cust-id="${escapeHTML(c.id)}">
            <td>
              <input type="radio" name="customer-radio" ${isSelected ? "checked" : ""} />
            </td>
            <td><strong>${escapeHTML(c.name)}</strong></td>
            <td>${escapeHTML(c.contact)}</td>
            <td>${escapeHTML(c.city)}</td>
            <td>${escapeHTML(c.gstin)}</td>
            <td>${db.formatINR(c.creditLimit, false)}</td>
            <td><span class="badge badge-success">${escapeHTML(c.status || "Verified Active")}</span></td>
          </tr>
        `;
        })
        .join("");

      const summaryEl = document.getElementById("selected-customer-summary");
      if (summaryEl && activeCust) {
        summaryEl.innerHTML = `Selected: <strong>${escapeHTML(activeCust.name)}, ${escapeHTML(activeCust.city)}</strong>`;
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

    // Add Customer Form (Enforces Indian Phone Validation on #cust-new-phone)
    const formAddCustomer = document.getElementById("form-add-customer");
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
          setFieldFeedback(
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
          setFieldFeedback(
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
        if (window.showToast)
          window.showToast(
            `Customer ${newCust.name} added and selected!`,
            "success",
          );
      });
    }

    const catalogTable = document.getElementById("catalog-items-table");
    const cartTableBody = document.querySelector("#cart-items-table tbody");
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
            <td><strong>${escapeHTML(activeCart.sku)}</strong></td>
            <td>${escapeHTML(activeCart.description)}</td>
            <td>${escapeHTML(activeCart.originLabel)}</td>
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

    const discInput = document.getElementById("sales-req-disc");
    const calcDiscInput = document.getElementById("sales-calc-disc");
    if (discInput && calcDiscInput) {
      let activeCust = { name: "Rajesh Traders", city: "Lucknow, UP" };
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

      const thresh = db.getFacilityThreshold(activeCart.originCode) || {
        maxDiscountPct: 4.0,
      };
      const quotaInput = document.getElementById("sales-quota");
      if (quotaInput)
        quotaInput.value = `${thresh.maxDiscountPct.toFixed(1)}% (Auto-Approved Cap for ${activeCart.originCode})`;

      const materialSubtotal = activeCart.units * activeCart.unitPrice;
      const freightCharge = 5520.0;
      const grossTotal = materialSubtotal + freightCharge;

      const updateDiscountPreview = () => {
        const discPct =
          parseFloat(String(discInput.value).replace("%", "")) || 0;
        const discAmt = (materialSubtotal * discPct) / 100;
        calcDiscInput.value = db.formatINR(discAmt);
      };
      discInput.addEventListener("input", updateDiscountPreview);
      updateDiscountPreview();

      const btnSubmitQuoteApproval = document.getElementById(
        "btn-submit-quote-approval",
      );
      if (btnSubmitQuoteApproval) {
        btnSubmitQuoteApproval.addEventListener("click", () => {
          const discPct =
            parseFloat(String(discInput.value).replace("%", "")) || 8.0;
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

    const quotesTableBody = document.querySelector("#quotes-table tbody");
    function renderQuotesTable() {
      if (!quotesTableBody) return;
      const quotes = db.getQuotations();
      quotesTableBody.innerHTML = quotes
        .map(
          (quote) => `
        <tr data-sq-id="${escapeHTML(quote.id)}">
          <td><strong>${escapeHTML(quote.id)}</strong></td>
          <td>${escapeHTML(quote.customer)}</td>
          <td><code>${escapeHTML(quote.sku)}</code></td>
          <td>${escapeHTML(String(quote.units))} units</td>
          <td><strong>${db.formatINR(quote.netValue || quote.grossValue, false)}</strong></td>
          <td><span class="badge ${parseFloat(quote.discountPct) > 5 ? "badge-warn" : "badge-success"}">${escapeHTML(String(quote.discountPct))}%</span></td>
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
            }">${escapeHTML(quote.status)}</span>
          </td>
          <td>
            <div style="display:flex;gap:4px;align-items:center;">
              ${
                quote.status.includes("Auto-Approved") ||
                quote.status === "Approved"
                  ? `
                <button type="button" class="btn btn-primary btn-sm btn-dispatch-quote" data-sq-id="${escapeHTML(quote.id)}">Dispatch</button>
              `
                  : `
                <a href="quotation.html" class="btn btn-secondary btn-sm">Inspect &rarr;</a>
              `
              }
              <button type="button" class="btn-table-del btn-delete-quote" data-sq-id="${escapeHTML(quote.id)}">&times; Delete</button>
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

    const salesStockTableBody = document.querySelector(
      "#sales-stock-table tbody",
    );
    if (salesStockTableBody) {
      const inv = db.getInventory();
      const showConfidential = currentUser && currentUser.level <= 2;
      salesStockTableBody.innerHTML = inv
        .map(
          (i) => `
        <tr>
          <td><strong>${escapeHTML(i.sku)}</strong></td>
          <td>${escapeHTML(i.description)}</td>
          <td>${escapeHTML(i.facility)} (${escapeHTML(i.facilityCode)})</td>
          <td><strong>${escapeHTML(String(i.available))} units</strong></td>
          <td>${showConfidential ? `<strong>${db.formatINR(i.landedCost)}</strong>` : '<span class="badge badge-muted">Confidential (Finance Only)</span>'}</td>
          <td>${showConfidential ? '<span class="badge badge-success">~22.4% Margin</span>' : '<span class="badge badge-muted">Confidential (Finance Only)</span>'}</td>
        </tr>
      `,
        )
        .join("");
    }

    // =========================================================================
    // 7. INVENTORY MODULE: WAREHOUSE & SHORTFALLS (inventory/)
    // =========================================================================
    const ggnTableBody = document.querySelector("#warehouse-ggn-table tbody");
    const noiTableBody = document.querySelector("#warehouse-noi-table tbody");
    function renderWarehouseStock() {
      if (ggnTableBody) {
        const ggnItems = db.getInventory("WH-GGN-01");
        ggnTableBody.innerHTML = ggnItems
          .map(
            (i) => `
          <tr>
            <td><strong>${escapeHTML(i.sku)}</strong></td>
            <td>${escapeHTML(i.description)}</td>
            <td>${escapeHTML(i.category)}</td>
            <td><strong style="color:#059669;">${escapeHTML(String(i.available))} units</strong></td>
            <td>${escapeHTML(String(i.buffer))}</td>
            <td>${escapeHTML(String(i.reorderPoint))}</td>
            <td>${db.formatINR(i.landedCost)} / unit</td>
            <td><span class="badge badge-success">${escapeHTML(i.status)}</span></td>
          </tr>
        `,
          )
          .join("");
      }
      if (noiTableBody) {
        const noiItems = db.getInventory("WH-NOI-03");
        noiTableBody.innerHTML = noiItems
          .map(
            (i) => `
          <tr style="${i.available < i.reorderPoint ? "background:#fff1f2;" : ""}">
            <td><strong>${escapeHTML(i.sku)}</strong></td>
            <td>${escapeHTML(i.description)}</td>
            <td>${escapeHTML(i.category)}</td>
            <td><strong style="${i.available < i.reorderPoint ? "color:#be123c;" : "color:#059669;"}">${escapeHTML(String(i.available))} units</strong></td>
            <td>${escapeHTML(String(i.buffer))}</td>
            <td>${escapeHTML(String(i.reorderPoint))}</td>
            <td><span class="badge ${i.available < i.reorderPoint ? "badge-danger" : "badge-success"}">${escapeHTML(i.status)}</span></td>
            <td><a href="shortfall.html" class="btn btn-secondary btn-sm">Resolve Shortfall &rarr;</a></td>
          </tr>
        `,
          )
          .join("");
      }
    }
    if (ggnTableBody || noiTableBody) renderWarehouseStock();

    const btnResolveTransfer = document.querySelector(".btn-resolve-transfer");
    const btnResolveBuy = document.querySelector(".btn-resolve-buy");
    if (btnResolveTransfer || btnResolveBuy) {
      const shortfallTableBody = document.querySelector(
        ".workspace table tbody",
      );
      const renderShortfallRows = () => {
        if (!shortfallTableBody) return;
        const mrtItem = db
          .getInventory("WH-MRT-02")
          .find((i) => i.sku === "IND-FLNG-50");
        const noiItems = db.getInventory("WH-NOI-03");
        const isResolved = mrtItem && mrtItem.status !== "Order Shortfall";
        shortfallTableBody.innerHTML = `
          <tr class="clickable-row" style="${isResolved ? "background:#f0fdf4;" : ""}">
            <td><strong>IND-FLNG-50</strong></td>
            <td>Flange Coupling 50mm (Order #SO-904)</td>
            <td>WH-MRT-02 (Meerut)</td>
            <td>${mrtItem ? mrtItem.available : 600} units (Req: 1,000)</td>
            <td>100</td>
            <td>200</td>
            <td><strong style="color:${isResolved ? "#059669" : "#be123c"};">${isResolved ? "0 Deficit (Resolved)" : "-400 units"}</strong></td>
            <td><span class="badge ${isResolved ? "badge-success" : "badge-danger"}">${escapeHTML(mrtItem ? mrtItem.status : "Order Shortfall")}</span></td>
            <td><span class="badge badge-success">${isResolved ? "Fulfilled ✓" : "Selected Below ↓"}</span></td>
          </tr>
          ${noiItems
            .map(
              (i) => `
            <tr class="clickable-row">
              <td><strong>${escapeHTML(i.sku)}</strong></td>
              <td>${escapeHTML(i.description)}</td>
              <td>WH-NOI-03 (Noida)</td>
              <td>${i.available} units</td>
              <td>${i.buffer}</td>
              <td>${i.reorderPoint}</td>
              <td><strong style="color:#b45309;">${i.available - i.reorderPoint} units</strong></td>
              <td><span class="badge badge-warn">${escapeHTML(i.status)}</span></td>
              <td><span class="badge badge-muted">ROP Auto-Draft</span></td>
            </tr>
          `,
            )
            .join("")}
        `;
      };
      renderShortfallRows();

      if (btnResolveTransfer) {
        btnResolveTransfer.addEventListener("click", () => {
          try {
            const order = db.resolveShortfall(
              "IND-FLNG-50",
              "WH-MRT-02",
              "transfer",
              400,
            );
            renderShortfallRows();
            if (window.showToast) {
              window.showToast(
                `Direct Transfer ${order.id} created! 400 units moved from Gurugram (WH-GGN-01) to Meerut.`,
                "success",
              );
            }
          } catch (err) {
            if (window.showToast) window.showToast(err.message, "error");
          }
        });
      }
      if (btnResolveBuy) {
        btnResolveBuy.addEventListener("click", () => {
          const po = db.resolveShortfall(
            "IND-FLNG-50",
            "WH-MRT-02",
            "buy",
            400,
          );
          renderShortfallRows();
          if (window.showToast) {
            window.showToast(
              `Fresh Procurement ${po.id} issued to Patel Industrial Supplies for 400 units!`,
              "success",
            );
          }
        });
      }
    }

    // =========================================================================
    // 8. APPROVALS DESK & MAKER-CHECKER ENFORCEMENT (approvals/index.html)
    // =========================================================================
    const approvalsTableBody = document.querySelector(
      "#approvals-queue-table tbody",
    );
    function renderApprovalsTable() {
      if (!approvalsTableBody) return;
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
      } else {
        approvalsTableBody.innerHTML = approvals
          .map((appr) => {
            const check = db.canApprove(appr, currentUser);
            return `
            <tr data-ref="${escapeHTML(appr.id)}">
              <td><strong>${escapeHTML(appr.id)}</strong></td>
              <td>${escapeHTML(appr.type)}</td>
              <td><strong>${db.formatINR(appr.value, false)}</strong></td>
              <td>${escapeHTML(appr.thresholdText || "")}</td>
              <td>${escapeHTML(appr.initiator)}</td>
              <td>${escapeHTML(appr.reviewer)}</td>
              <td>
                <span class="badge ${check.isSelfApproval ? "badge-danger" : "badge-success"}">
                  ${check.isSelfApproval ? "Self-Approval Prohibited" : escapeHTML(appr.status)}
                </span>
              </td>
              <td>
                <div style="display:flex;gap:4px;align-items:center;">
                  ${
                    check.allowed
                      ? `
                    <button type="button" class="btn btn-primary btn-sm btn-approve-action" data-ref="${escapeHTML(appr.id)}" title="${escapeHTML(check.reason)}">Approve</button>
                    <button type="button" class="btn btn-danger btn-sm btn-reject-action" data-ref="${escapeHTML(appr.id)}">&times; Reject</button>
                  `
                      : `
                    <button type="button" class="btn btn-disabled btn-sm" disabled title="${escapeHTML(check.reason)}">Blocked (Maker=Checker)</button>
                  `
                  }
                </div>
              </td>
            </tr>
          `;
          })
          .join("");
      }

      ["#PO-402", "#PO-405", "#SQ-118"].forEach((ref) => {
        const cardId = "modal-" + ref.replace("#", "").toLowerCase();
        const cardEl = document.getElementById(cardId);
        if (!cardEl) return;
        const item = db.getApprovals().find((a) => a.id === ref);
        if (!item || item.state === "Approved" || item.state === "Rejected") {
          cardEl.style.opacity = "0.55";
          const badge = cardEl.querySelector(".card-header .badge");
          if (badge) {
            badge.className = "badge badge-muted";
            badge.textContent = item ? `Processed: ${item.state}` : "Removed";
          }
          cardEl.querySelectorAll("button").forEach((b) => {
            b.disabled = true;
            b.className = "btn btn-disabled";
          });
        }
      });

      approvalsTableBody
        .querySelectorAll(".btn-approve-action")
        .forEach((btn) => {
          btn.addEventListener("click", () => {
            const ref = btn.getAttribute("data-ref");
            try {
              db.updateApprovalStatus(ref, "Approved", currentUser);
              renderApprovalsTable();
              if (window.showToast)
                window.showToast(
                  `${ref} approved by ${currentUser.name}!`,
                  "success",
                );
            } catch (err) {
              if (window.showToast) window.showToast(err.message, "error");
            }
          });
        });

      approvalsTableBody
        .querySelectorAll(".btn-reject-action")
        .forEach((btn) => {
          btn.addEventListener("click", () => {
            const ref = btn.getAttribute("data-ref");
            db.updateApprovalStatus(ref, "Rejected", currentUser);
            renderApprovalsTable();
            if (window.showToast)
              window.showToast(
                `${ref} rejected by ${currentUser.name}.`,
                "warn",
              );
          });
        });
    }
    if (approvalsTableBody) renderApprovalsTable();

    document.querySelectorAll(".btn-detail-approve").forEach((btn) => {
      btn.addEventListener("click", () => {
        const ref = btn.getAttribute("data-ref");
        try {
          db.updateApprovalStatus(ref, "Approved", currentUser);
          renderApprovalsTable();
          if (window.showToast)
            window.showToast(
              `${ref} authorized by ${currentUser.name}!`,
              "success",
            );
        } catch (err) {
          if (window.showToast) window.showToast(err.message, "error");
        }
      });
    });

    document.querySelectorAll(".btn-detail-reject").forEach((btn) => {
      btn.addEventListener("click", () => {
        const ref = btn.getAttribute("data-ref");
        db.updateApprovalStatus(ref, "Rejected", currentUser);
        renderApprovalsTable();
        if (window.showToast) window.showToast(`${ref} rejected.`, "warn");
      });
    });

    // =========================================================================
    // 9. FINANCE: THRESHOLD PERSISTENCE & PRICE SPIKE REVISION (finance/index.html)
    // =========================================================================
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

    document.querySelectorAll(".btn-save-threshold").forEach((btn) => {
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

    const financeAlertBox = document.querySelector(
      ".alert-box.alert-danger button.btn-danger",
    );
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

    // =========================================================================
    // 10. FALLBACK TOAST TRIGGERS
    // =========================================================================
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
