/**
 * FinLogix — Access Control & User Provisioning Controller
 * Module: access.js
 *
 * Responsibilities:
 * 1. User Provisioning & Rule 7 Manager Creation Enforcement (#form-create-user)
 * 2. Employee Directory Table Rendering (#employee-table tbody)
 * 3. User Role & Security Setting Updates (#form-update-user)
 * 4. User Deletion & Edit Mode Hydration (.btn-delete-user, .btn-edit-user)
 * 5. Platform Tenant Suspension & Restoration Toggle (#tenants-table tbody)
 */
(function () {
  "use strict";

  if (window.FinLogixAccessLoaded) return;
  window.FinLogixAccessLoaded = true;

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    const currentUser = db.getCurrentUser();
    const employeeTableBody = document.querySelector("#employee-table tbody");
    const updateSelectEl = document.getElementById("update-user-select");
    const tenantsTableBody = document.querySelector("#tenants-table tbody");
    const createUserForm = document.getElementById("form-create-user");
    const updateUserForm = document.getElementById("form-update-user");

    // Only run on views containing access elements
    if (
      !employeeTableBody &&
      !updateSelectEl &&
      !tenantsTableBody &&
      !createUserForm &&
      !updateUserForm
    ) {
      return;
    }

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
        "#update-mode .modal-header .badge-success",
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
        <option value="${window.escapeHTML(u.id)}">${window.escapeHTML(u.name)} • ${window.escapeHTML(u.department)} (Level ${u.level})</option>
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
        <tr data-user-id="${window.escapeHTML(u.id)}">
          <td><strong>${window.escapeHTML(u.name)}</strong></td>
          <td>${window.escapeHTML(u.email)}</td>
          <td>${window.escapeHTML(u.department)}</td>
          <td>${(u.roles || []).map((r) => `<span class="badge badge-success" style="margin-right:4px;">${window.escapeHTML(r)}</span>`).join("")}</td>
          <td><strong>${window.escapeHTML(u.authorityLevel)}</strong></td>
          <td>${window.escapeHTML((u.facilities || []).join(", "))}</td>
          <td><span class="badge ${u.status === "Active" ? "badge-success" : "badge-danger"}">${window.escapeHTML(u.status || "Active")}</span></td>
          <td>
            <div style="display:flex;gap:6px;align-items:center;">
              <a href="#update-user-modal" class="btn btn-secondary btn-sm btn-edit-user" data-user-id="${window.escapeHTML(u.id)}">Edit &rarr;</a>
              <button type="button" class="btn-table-del btn-delete-user" data-user-id="${window.escapeHTML(u.id)}">&times; Delete</button>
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

    function renderTenantsTable() {
      if (!tenantsTableBody) return;
      const tenants = db.getTenants();
      tenantsTableBody.innerHTML = tenants
        .map(
          (t) => `
        <tr>
          <td><strong>${window.escapeHTML(t.id)}</strong></td>
          <td>${window.escapeHTML(t.business)}</td>
          <td>${window.escapeHTML(t.owner)}</td>
          <td>${window.escapeHTML(String(t.usersCount))} Accounts</td>
          <td>${window.escapeHTML(String(t.facilitiesCount))} Facilities</td>
          <td><span class="badge ${t.status === "Optimal" ? "badge-success" : "badge-danger"}">${window.escapeHTML(t.status)}</span></td>
          <td><span class="badge ${t.compliance === "Compliant" ? "badge-success" : "badge-danger"}">${window.escapeHTML(t.compliance)}</span></td>
          <td>
            <button type="button" class="btn ${t.status === "Suspended" ? "btn-primary" : "btn-danger"} btn-sm btn-toggle-tenant" data-tenant-id="${window.escapeHTML(t.id)}">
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

    // Create User Form Submit (Enforces Indian Phone + Password Complexity + Rule 7)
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
          window.setFieldFeedback(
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
        window.location.hash = "";
      });
    }

    // Update User Form Submit (Also validates optional password reset)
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
        window.location.hash = "";
      });
    }
  });
})();
