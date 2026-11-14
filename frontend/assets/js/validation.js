/**
 * FinLogix — Form & Password Validation Engine
 * Enforces alphanumeric 8+ character password complexity with special characters,
 * real-time requirement checklists, and interactive form handling.
 */
(function() {
  'use strict';

  // Password rule criteria
  const HAS_MIN_LENGTH = (val) => val.length >= 8;
  const HAS_ALPHANUMERIC = (val) => /[a-zA-Z]/.test(val) && /\d/.test(val);
  const HAS_SPECIAL_CHAR = (val) => /[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?]/.test(val);

  window.validatePassword = function(password) {
    return {
      minLength: HAS_MIN_LENGTH(password),
      alphanumeric: HAS_ALPHANUMERIC(password),
      specialChar: HAS_SPECIAL_CHAR(password),
      isValid: HAS_MIN_LENGTH(password) && HAS_ALPHANUMERIC(password) && HAS_SPECIAL_CHAR(password)
    };
  };

  document.addEventListener('DOMContentLoaded', () => {
    // 1. Password input real-time checklist feedback
    const passwordInputs = document.querySelectorAll('.password-field');
    passwordInputs.forEach(input => {
      const wrapper = input.closest('.form-group');
      if (!wrapper) return;

      const itemLength = wrapper.querySelector('.checklist-length');
      const itemAlpha = wrapper.querySelector('.checklist-alphanumeric');
      const itemSpecial = wrapper.querySelector('.checklist-special');

      input.addEventListener('input', () => {
        const val = input.value;
        const res = window.validatePassword(val);

        if (itemLength) itemLength.classList.toggle('met', res.minLength);
        if (itemAlpha) itemAlpha.classList.toggle('met', res.alphanumeric);
        if (itemSpecial) itemSpecial.classList.toggle('met', res.specialChar);

        if (val.length === 0) {
          input.classList.remove('is-valid', 'is-invalid');
        } else if (res.isValid) {
          input.classList.add('is-valid');
          input.classList.remove('is-invalid');
        } else {
          input.classList.add('is-invalid');
          input.classList.remove('is-valid');
        }
      });
    });

    // 2. Create User Form Handling in Access Module
    const createUserForm = document.getElementById('form-create-user');
    if (createUserForm) {
      createUserForm.addEventListener('submit', (e) => {
        e.preventDefault();

        const nameInput = document.getElementById('new-user-name');
        const emailInput = document.getElementById('new-user-email');
        const phoneInput = document.getElementById('new-user-phone');
        const deptSelect = document.getElementById('new-user-dept');
        const facilitySelect = document.getElementById('new-user-facility');
        const passwordInput = document.getElementById('new-user-password');
        const confirmInput = document.getElementById('new-user-confirm-password');

        let isValid = true;

        if (!nameInput || !nameInput.value.trim()) {
          if (nameInput) nameInput.classList.add('is-invalid');
          isValid = false;
        } else {
          nameInput.classList.remove('is-invalid');
          nameInput.classList.add('is-valid');
        }

        if (!emailInput || !emailInput.value.includes('@')) {
          if (emailInput) emailInput.classList.add('is-invalid');
          isValid = false;
        } else {
          emailInput.classList.remove('is-invalid');
          emailInput.classList.add('is-valid');
        }

        // Validate password
        if (passwordInput) {
          const passRes = window.validatePassword(passwordInput.value);
          if (!passRes.isValid) {
            passwordInput.classList.add('is-invalid');
            isValid = false;
            if (window.showToast) {
              window.showToast('Password must be at least 8 characters, alphanumeric, and contain a special symbol.', 'error');
            }
          } else {
            passwordInput.classList.remove('is-invalid');
            passwordInput.classList.add('is-valid');
          }
        }

        if (confirmInput && passwordInput && confirmInput.value !== passwordInput.value) {
          confirmInput.classList.add('is-invalid');
          isValid = false;
          if (window.showToast) {
            window.showToast('Password confirmation does not match.', 'error');
          }
        } else if (confirmInput) {
          confirmInput.classList.remove('is-invalid');
          confirmInput.classList.add('is-valid');
        }

        if (!isValid) return;

        // Gather assigned roles
        const checkedRoles = [];
        const roleCheckboxes = createUserForm.querySelectorAll('input[type="checkbox"]:checked');
        roleCheckboxes.forEach(cb => {
          const roleLabel = cb.closest('label');
          if (roleLabel) {
            checkedRoles.push(roleLabel.textContent.trim().split('(')[0].trim());
          }
        });
        if (checkedRoles.length === 0) checkedRoles.push('Inventory Manager');

        const newUser = {
          name: nameInput.value.trim(),
          email: emailInput.value.trim(),
          phone: phoneInput ? phoneInput.value.trim() : '+91 98000 00000',
          department: deptSelect ? deptSelect.value : 'Operations Management',
          roles: checkedRoles,
          authorityLevel: 'Level 3 (Operations)',
          facilities: [facilitySelect ? facilitySelect.value : 'All Facilities'],
          status: 'Active'
        };

        if (window.FinLogixDB) {
          window.FinLogixDB.addUser(newUser);
        }

        // Prepend to employee table if present
        const tableBody = document.querySelector('#employee-table tbody');
        if (tableBody) {
          const row = document.createElement('tr');
          row.style.background = '#f0fdf4';
          row.innerHTML = `
            <td><strong>${newUser.name}</strong></td>
            <td>${newUser.email}</td>
            <td>${newUser.department}</td>
            <td>${newUser.roles.map(r => `<span class="badge badge-success" style="margin-right:4px;">${r}</span>`).join('')}</td>
            <td><strong>${newUser.authorityLevel}</strong></td>
            <td>${newUser.facilities.join(', ')}</td>
            <td><span class="badge badge-success">Active</span></td>
            <td><a href="#update-mode" class="btn btn-secondary btn-sm">Edit &rarr;</a></td>
          `;
          tableBody.insertBefore(row, tableBody.firstChild);
        }

        if (window.showToast) {
          window.showToast(`User account for ${newUser.name} created successfully!`, 'success');
        }

        createUserForm.reset();
        createUserForm.querySelectorAll('.is-valid').forEach(el => el.classList.remove('is-valid'));
        createUserForm.querySelectorAll('.checklist-item.met').forEach(el => el.classList.remove('met'));
      });
    }

    // 3. Register Vendor Form Handling
    const registerVendorForm = document.getElementById('form-register-vendor');
    if (registerVendorForm) {
      registerVendorForm.addEventListener('submit', (e) => {
        e.preventDefault();
        const vendorNameInput = document.getElementById('vendor-legal-name');
        const gstinInput = document.getElementById('vendor-gstin');
        const categorySelect = document.getElementById('vendor-category');

        if (!vendorNameInput || !vendorNameInput.value.trim()) {
          if (vendorNameInput) vendorNameInput.classList.add('is-invalid');
          if (window.showToast) window.showToast('Please enter vendor enterprise name.', 'error');
          return;
        }

        const newVendor = {
          name: vendorNameInput.value.trim(),
          category: categorySelect ? categorySelect.value : 'Raw Materials & Metals',
          gstin: gstinInput ? gstinInput.value.trim() : '09AAACA0000A1Z0',
          contact: 'Office Rep',
          terms: 'Net 30 Days'
        };

        if (window.FinLogixDB) {
          window.FinLogixDB.addVendor(newVendor);
        }

        // Add option-btn to vendor bar if present
        const optionBar = document.querySelector('.vendor-option-bar');
        if (optionBar) {
          const btn = document.createElement('a');
          btn.href = '#';
          btn.className = 'option-btn';
          btn.innerHTML = `<span>${newVendor.name}</span><span class="badge badge-success">New</span>`;
          optionBar.appendChild(btn);
        }

        if (window.showToast) {
          window.showToast(`Vendor ${newVendor.name} registered and saved to directory!`, 'success');
        }

        // Close modal
        window.location.hash = '';
        registerVendorForm.reset();
      });
    }

    // 4. Generic toast hooks for submit buttons across pages
    document.querySelectorAll('.btn-toast-trigger').forEach(btn => {
      btn.addEventListener('click', (e) => {
        const msg = btn.getAttribute('data-toast-msg') || 'Action completed successfully.';
        const type = btn.getAttribute('data-toast-type') || 'success';
        if (window.showToast) {
          window.showToast(msg, type);
        }
      });
    });
  });
})();
