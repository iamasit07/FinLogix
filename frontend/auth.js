/**
 * FinLogix — Authentication & Login Controller
 * Module: auth.js
 *
 * Responsibilities:
 * 1. Enterprise Login Form Validation (#form-login)
 * 2. Strict Corporate Email & Password Complexity Checks
 * 3. Demo User Quick-Fill Pill Selection (.demo-user-pill)
 * 4. User Session Creation & Role-Based Redirection
 */
(function () {
  "use strict";

  if (window.FinLogixAuthLoaded) return;
  window.FinLogixAuthLoaded = true;

  document.addEventListener("DOMContentLoaded", () => {
    const db = window.FinLogixDB;
    if (!db) return;

    const loginForm = document.getElementById("form-login");
    if (!loginForm) return;

    const emailInput = document.getElementById("login-email");
    const passInput = document.getElementById("login-password");
    const passFeedback =
      passInput?.parentElement?.querySelector(".invalid-feedback");

    if (passFeedback) {
      passFeedback.textContent =
        "Password must be 8+ chars, include letters, numbers, and a special character (!@#$...).";
    }

    // Demo user pills for quick 1-click credential population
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

    // Real-time password complexity validation
    if (passInput) {
      passInput.addEventListener("input", () => {
        const check = window.validatePassword(passInput.value);
        passInput.classList.toggle("is-valid", check.isValid);
        passInput.classList.toggle("is-invalid", !check.isValid);
      });
    }

    // Login form submission handler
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
          `Signed in as ${user.fullName}! Redirecting...`,
          "success",
        );
      }

      setTimeout(() => {
        const roles = user.roles || [];
        const roleCodes = user.roleCodes || [];

        if (user.level <= 2 || roles.includes("Shop Owner") || roles.includes("Accountant")) {
          window.location.href = "dashboard/index.html";
        } else if (roles.includes("Storekeeper") || roleCodes.includes("ROLE_STOREKEEPER")) {
          window.location.href = "inventory/index.html";
        } else if (roles.includes("Procurement Clerk") || roleCodes.includes("ROLE_PROCUREMENT_CLERK")) {
          window.location.href = "procurement/index.html";
        } else if (roles.includes("Sales Officer") || roleCodes.includes("ROLE_SALES_OFFICER")) {
          window.location.href = "sales/index.html";
        } else {
          window.location.href = "dashboard/index.html";
        }
      }, 450);
    });
  });
})();