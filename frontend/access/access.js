/**
 * FinLogix — Access Control & Single-Shop User Provisioning Controller
 * Module: access.js
 *
 * Single-warehouse architecture for Victory Sports Emporium.
 * Enforces Rule 7 Restricted Manager Provisioning and Single-Shop 5-role RBAC.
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
    const createUserForm = document.getElementById("form-create-user");
    const updateUserForm = document.getElementById("form-update-user");

    if (
      !employeeTableBody &&
      !updateSelectEl &&
      !createUserForm &&
      !updateUserForm
    ) {
      return;
    }

    const cbNewAcc = document.getElementById("cb-new-acc");
    if (cbNewAcc) {
      const isOwner = currentUser && currentUser.level === 1;
      cbNewAcc.disabled = !isOwner;
    }

    function getUserRolesText(u) {
      if (!u) return "Staff";
      if (Array.isArray(u.roles) && u.roles.length > 0)
        return u.roles.join(", ");
      return u.role || "Staff";
    }

    function renderKPIs(users) {
      const elTotal = document.getElementById("kpi-total-users");
      const elL1 = document.getElementById("kpi-l1-users");
      const elL2 = document.getElementById("kpi-l2-users");
      const elL3 = document.getElementById("kpi-l3-users");

      const l1Count = users.filter((u) => u.level === 1).length;
      const l2Count = users.filter((u) => u.level === 2).length;
      const l3Count = users.filter((u) => u.level === 3).length;

      if (elTotal) elTotal.textContent = `${users.length} Staff`;
      if (elL1) elL1.textContent = `${l1Count} Owner`;
      if (elL2) elL2.textContent = `${l2Count} Accountant`;
      if (elL3) elL3.textContent = `${l3Count} Staff`;
    }

    function populateUpdateUserForm(userId) {
      const u = db.getUser(userId);
      if (!u) return;
      if (updateSelectEl) updateSelectEl.value = u.userId || u.id;

      const emailInput = document.getElementById("update-user-email");
      const authInput = document.getElementById("update-user-authority");
      const statusSelect = document.getElementById("update-user-status");
      const selectedBadge = document.getElementById("update-selected-badge");

      if (emailInput) emailInput.value = u.email || "";
      if (authInput)
        authInput.value = `Level ${u.level} (${getUserRolesText(u)})`;
      if (selectedBadge)
        selectedBadge.textContent = `User Selected: ${u.fullName || u.name}`;

      if (statusSelect) {
        statusSelect.value =
          u.status === "SUSPENDED"
            ? "SUSPENDED"
            : u.status === "REVOKED"
              ? "REVOKED"
              : "ACTIVE";
      }

      const roleCodes = u.roleCodes || [];
      const roles = u.roles || (u.role ? [u.role] : []);
      const hasRole = function (code, title) {
        return (
          roleCodes.includes(code) ||
          roles.some(function (r) {
            return String(r)
              .toLowerCase()
              .includes(String(title).toLowerCase());
          })
        );
      };
      const isOwner = u.level === 1;

      const cbInv = document.getElementById("cb-up-inv");
      const cbProc = document.getElementById("cb-up-proc");
      const cbSales = document.getElementById("cb-up-sales");
      const cbAcc = document.getElementById("cb-up-acc");

      if (cbInv) {
        cbInv.checked =
          hasRole("ROLE_STOREKEEPER", "Storekeeper") ||
          hasRole("ROLE_INVENTORY_MANAGER", "Inventory");
        cbInv.disabled = isOwner;
      }
      if (cbProc) {
        cbProc.checked =
          hasRole("ROLE_PROCUREMENT_OFFICER", "Procurement") ||
          hasRole("ROLE_PROCUREMENT_CLERK", "Procurement");
        cbProc.disabled = isOwner;
      }
      if (cbSales) {
        cbSales.checked = hasRole("ROLE_SALES_OFFICER", "Sales");
        cbSales.disabled = isOwner;
      }
      if (cbAcc) {
        cbAcc.checked = hasRole("ROLE_ACCOUNTANT", "Accountant");
        cbAcc.disabled = isOwner || (currentUser && currentUser.level !== 1);
      }
    }

    function renderUpdateDropdown() {
      if (!updateSelectEl) return;
      const users = db.getUsers();
      const prevVal = updateSelectEl.value;

      updateSelectEl.innerHTML = users
        .map(
          (u) => `
        <option value="${window.escapeHTML(u.userId || u.id)}">${window.escapeHTML(u.fullName || u.name)} &bull; ${window.escapeHTML(getUserRolesText(u))} (Level ${u.level})</option>
      `,
        )
        .join("");

      const targetId = users.some((u) => (u.userId || u.id) === prevVal)
        ? prevVal
        : users[1]?.userId || users[1]?.id || users[0]?.userId || users[0]?.id;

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
      renderKPIs(users);

      employeeTableBody.innerHTML = users
        .map((u) => {
          const uid = u.userId || u.id;
          const isOwner = u.level === 1;
          const roleBadgeClass =
            u.level === 1
              ? "badge-primary"
              : u.level === 2
                ? "badge-warn"
                : "badge-success";
          const statusClass =
            u.status === "ACTIVE" || u.status === "Active"
              ? "badge-success"
              : "badge-danger";

          return `
              <tr data-user-id="${window.escapeHTML(uid)}">
                <td><strong>${window.escapeHTML(u.fullName || u.name)}</strong></td>
                <td>${window.escapeHTML(u.email)}</td>
                <td>${window.escapeHTML(u.department || "Operations")}</td>
                <td><span class="badge ${roleBadgeClass}">${window.escapeHTML(getUserRolesText(u))}</span></td>
                <td><strong>Level ${u.level} (${u.level === 1 ? "Executive" : u.level === 2 ? "Managerial" : "Operational"})</strong></td>
                <td><span class="badge ${statusClass}">${window.escapeHTML(u.status || "ACTIVE")}</span></td>
                <td>
                  <div style="display:flex;gap:6px;align-items:center;">
                    <a href="#update-user-modal" class="btn btn-secondary btn-sm btn-edit-user" data-user-id="${window.escapeHTML(uid)}">Edit &rarr;</a>
                    ${!isOwner ? `<button type="button" class="btn-table-del btn-delete-user" data-user-id="${window.escapeHTML(uid)}">&times; Delete</button>` : `<span class="badge badge-muted" style="font-size:11px;">Owner</span>`}
                  </div>
                </td>
              </tr>
            `;
        })
        .join("");

      employeeTableBody.querySelectorAll(".btn-delete-user").forEach((btn) => {
        btn.addEventListener("click", (e) => {
          e.preventDefault();
          const userId = btn.getAttribute("data-user-id");
          const u = db.getUser(userId);
          if (u && u.level === 1) {
            if (window.showToast)
              window.showToast(
                "Cannot delete the Shop Owner account.",
                "error",
              );
            return;
          }
          if (
            confirm(
              `Are you sure you want to remove user ${u ? u.fullName || u.name : userId}?`,
            )
          ) {
            if (db.deleteUser(userId)) {
              renderEmployeeTable();
              renderUpdateDropdown();
              if (window.showToast) {
                window.showToast(
                  `User account ${u ? u.fullName || u.name : userId} removed.`,
                  "info",
                );
              }
            }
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

    // Create User Form Submit
    if (createUserForm) {
      createUserForm.addEventListener("submit", (e) => {
        e.preventDefault();
        const nameInput = document.getElementById("new-user-name");
        const emailInput = document.getElementById("new-user-email");
        const phoneInput = document.getElementById("new-user-phone");
        const deptSelect = document.getElementById("new-user-dept");
        const passwordInput = document.getElementById("new-user-password");
        const confirmInput = document.getElementById(
          "new-user-confirm-password",
        );

        if (!nameInput?.value.trim() || !emailInput?.value.includes("@")) {
          if (window.showToast) {
            window.showToast(
              "Please enter a valid employee name and corporate email.",
              "error",
            );
          }
          return;
        }

        // Strict Phone Validation (if entered)
        if (
          phoneInput &&
          phoneInput.value.trim() &&
          window.validateIndianPhone &&
          !window.validateIndianPhone(phoneInput.value)
        ) {
          if (window.showToast) {
            window.showToast(
              "Invalid Phone: Must follow Indian 10-digit mobile format (starts with 6, 7, 8, or 9).",
              "error",
            );
          }
          return;
        }

        // Strict Password Validation
        if (
          passwordInput &&
          window.validatePassword &&
          !window.validatePassword(passwordInput.value).isValid
        ) {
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
          if (window.showToast)
            window.showToast("Password confirmation does not match.", "error");
          return;
        }

        const isAcc = document.getElementById("cb-new-acc")?.checked;
        const isProc = document.getElementById("cb-new-proc")?.checked;
        const isSales = document.getElementById("cb-new-sales")?.checked;
        const isInv = document.getElementById("cb-new-inv")?.checked;

        if (isAcc && currentUser && currentUser.level !== 1) {
          if (window.showToast) {
            window.showToast(
              "Rule 7 Violation: Only Shop Owner (Level 1) can provision Level 2 Accountant.",
              "error",
            );
          }
          return;
        }

        const assignedRoles = [];
        const assignedRoleCodes = [];
        let assignedLevel = 3;

        if (isAcc) {
          assignedRoles.push("Accountant");
          assignedRoleCodes.push("ROLE_ACCOUNTANT");
          assignedLevel = 2;
        }
        if (isInv) {
          assignedRoles.push("Storekeeper");
          assignedRoleCodes.push("ROLE_STOREKEEPER");
        }
        if (isProc) {
          assignedRoles.push("Procurement Clerk");
          assignedRoleCodes.push("ROLE_PROCUREMENT_CLERK");
        }
        if (isSales) {
          assignedRoles.push("Sales Officer");
          assignedRoleCodes.push("ROLE_SALES_OFFICER");
        }

        if (assignedRoles.length === 0) {
          assignedRoles.push("Storekeeper");
          assignedRoleCodes.push("ROLE_STOREKEEPER");
        }

        const newUser = {
          fullName: nameInput.value.trim(),
          name: nameInput.value.trim(),
          email: emailInput.value.trim(),
          phone: phoneInput?.value.trim() || "",
          department: deptSelect ? deptSelect.value : "Godown & Stock Handling",
          role: assignedRoles[0],
          roles: assignedRoles,
          roleCodes: assignedRoleCodes,
          level: assignedLevel,
          status: "ACTIVE",
        };

        db.addUser(newUser);
        renderEmployeeTable();
        renderUpdateDropdown();
        if (window.showToast) {
          window.showToast(
            `Staff member ${newUser.fullName} onboarded as ${assignedRoles.join(", ")} (Level ${newUser.level})!`,
            "success",
          );
        }

        createUserForm.reset();
        window.location.hash = "";
      });
    }

    // Update User Form Submit
    if (updateUserForm) {
      updateUserForm.addEventListener("submit", (e) => {
        e.preventDefault();
        if (!updateSelectEl) return;
        const userId = updateSelectEl.value;
        const existingUser = db.getUser(userId);
        if (!existingUser) return;

        const statusSelect = document.getElementById("update-user-status");
        const updatePassInput = document.getElementById("update-user-password");

        if (
          updatePassInput &&
          updatePassInput.value.trim().length > 0 &&
          window.validatePassword
        ) {
          if (!window.validatePassword(updatePassInput.value).isValid) {
            if (window.showToast) {
              window.showToast(
                "Reset Password failed: Must be 8+ chars with letters, numbers & symbol.",
                "error",
              );
            }
            return;
          }
        }

        const isOwner = existingUser.level === 1;
        let assignedRoles =
          existingUser.roles || (existingUser.role ? [existingUser.role] : []);
        let assignedRoleCodes = existingUser.roleCodes || [];
        let assignedLevel = existingUser.level;

        if (!isOwner) {
          const isAcc = document.getElementById("cb-up-acc")?.checked;
          const isProc = document.getElementById("cb-up-proc")?.checked;
          const isSales = document.getElementById("cb-up-sales")?.checked;
          const isInv = document.getElementById("cb-up-inv")?.checked;

          if (
            isAcc &&
            currentUser &&
            currentUser.level !== 1 &&
            !assignedRoleCodes.includes("ROLE_ACCOUNTANT")
          ) {
            if (window.showToast) {
              window.showToast(
                "Rule 7 Violation: Only Shop Owner (Level 1) can provision Level 2 Accountant.",
                "error",
              );
            }
            return;
          }

          assignedRoles = [];
          assignedRoleCodes = [];
          assignedLevel = 3;

          if (isAcc) {
            assignedRoles.push("Accountant");
            assignedRoleCodes.push("ROLE_ACCOUNTANT");
            assignedLevel = 2;
          }
          if (isInv) {
            assignedRoles.push("Storekeeper");
            assignedRoleCodes.push("ROLE_STOREKEEPER");
          }
          if (isProc) {
            assignedRoles.push("Procurement Clerk");
            assignedRoleCodes.push("ROLE_PROCUREMENT_CLERK");
          }
          if (isSales) {
            assignedRoles.push("Sales Officer");
            assignedRoleCodes.push("ROLE_SALES_OFFICER");
          }

          if (assignedRoles.length === 0) {
            assignedRoles.push("Storekeeper");
            assignedRoleCodes.push("ROLE_STOREKEEPER");
          }
        }

        const updates = {
          role: assignedRoles[0],
          roles: assignedRoles,
          roleCodes: assignedRoleCodes,
          level: assignedLevel,
          status: statusSelect ? statusSelect.value : "ACTIVE",
        };

        const saved = db.updateUser(userId, updates);
        if (saved) {
          renderEmployeeTable();
          renderUpdateDropdown();
          populateUpdateUserForm(saved.userId || saved.id);
          if (updatePassInput) updatePassInput.value = "";
          if (window.showToast) {
            window.showToast(
              `Updated permissions for ${saved.fullName || saved.name}!`,
              "success",
            );
          }
        }
        window.location.hash = "";
      });
    }
  });
})();
