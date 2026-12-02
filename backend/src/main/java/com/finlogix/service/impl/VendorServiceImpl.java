package com.finlogix.service.impl;

import com.finlogix.beans.Vendor;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.UserDao;
import com.finlogix.dao.VendorDao;
import com.finlogix.dto.CreateVendorRequest;
import com.finlogix.dto.UpdateVendorRequest;
import com.finlogix.dto.VendorResponse;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.service.VendorService;
import com.finlogix.util.ValidationUtils;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Constructor-injected supplier management service.
 */
public class VendorServiceImpl implements VendorService {

    private final VendorDao vendorDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public VendorServiceImpl(VendorDao vendorDao, UserDao userDao, TransactionManager transactionManager) {
        this.vendorDao = Objects.requireNonNull(vendorDao, "vendorDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public VendorResponse createVendor(CreateVendorRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(request, "createVendorRequest");

        String legalName = ValidationUtils.requireNonBlank(request.getLegalName(), "legalName");
        String gstin = ValidationUtils.requireValidGstin(request.getGstin(), "gstin");
        String contactPerson = normalizeOptionalText(request.getContactPerson());
        String phone = ValidationUtils.requireValidIndianPhone(request.getPhone(), "phone");
        String email = request.getEmail() == null
                ? null
                : ValidationUtils.requireValidEmail(request.getEmail(), "email").toLowerCase(Locale.ROOT);
        String paymentTerms = request.getPaymentTerms() == null
                ? "Net 15 Days"
                : ValidationUtils.requireNonBlank(request.getPaymentTerms(), "paymentTerms");

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK);

            if (vendorDao.findByGstin(gstin).isPresent()) {
                throw new DuplicateResourceException("A vendor already exists with GSTIN: " + gstin);
            }
            if (vendorDao.findByPhone(phone).isPresent()) {
                throw new DuplicateResourceException("A vendor already exists with phone: " + phone);
            }

            Vendor vendor = new Vendor();
            vendor.setLegalName(legalName);
            vendor.setGstin(gstin);
            vendor.setContactPerson(contactPerson);
            vendor.setPhone(phone);
            vendor.setEmail(email);
            vendor.setPaymentTerms(paymentTerms);
            vendor.setActive(true);

            return VendorResponse.from(vendorDao.create(vendor));
        });
    }

    @Override
    public VendorResponse updateVendor(UUID vendorId, UpdateVendorRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        ValidationUtils.requireNonNull(request, "updateVendorRequest");

        String legalName = ValidationUtils.requireNonBlank(request.getLegalName(), "legalName");
        String gstin = ValidationUtils.requireValidGstin(request.getGstin(), "gstin");
        String contactPerson = normalizeOptionalText(request.getContactPerson());
        String phone = ValidationUtils.requireValidIndianPhone(request.getPhone(), "phone");
        String email = request.getEmail() == null
                ? null
                : ValidationUtils.requireValidEmail(request.getEmail(), "email").toLowerCase(Locale.ROOT);
        String paymentTerms = request.getPaymentTerms() == null
                ? "Net 15 Days"
                : ValidationUtils.requireNonBlank(request.getPaymentTerms(), "paymentTerms");

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK);

            Vendor existing = vendorDao.findById(vendorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));

            Optional<Vendor> duplicateGstin = vendorDao.findByGstin(gstin);
            if (duplicateGstin.isPresent() && !duplicateGstin.get().getVendorId().equals(vendorId)) {
                throw new DuplicateResourceException("A vendor already exists with GSTIN: " + gstin);
            }

            Optional<Vendor> duplicatePhone = vendorDao.findByPhone(phone);
            if (duplicatePhone.isPresent() && !duplicatePhone.get().getVendorId().equals(vendorId)) {
                throw new DuplicateResourceException("A vendor already exists with phone: " + phone);
            }

            existing.setLegalName(legalName);
            existing.setGstin(gstin);
            existing.setContactPerson(contactPerson);
            existing.setPhone(phone);
            existing.setEmail(email);
            existing.setPaymentTerms(paymentTerms);

            return VendorResponse.from(vendorDao.update(existing));
        });
    }

    @Override
    public VendorResponse deactivateVendor(UUID vendorId, UUID actingUserId) {
        return toggleVendorActive(vendorId, false, actingUserId);
    }

    @Override
    public VendorResponse reactivateVendor(UUID vendorId, UUID actingUserId) {
        return toggleVendorActive(vendorId, true, actingUserId);
    }

    private VendorResponse toggleVendorActive(UUID vendorId, boolean targetActive, UUID actingUserId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER);
            Vendor existing = vendorDao.findById(vendorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));
            if (existing.isActive() == targetActive) {
                throw new InvalidStateTransitionException(
                        "Vendor " + vendorId + " is already " + (targetActive ? "active." : "inactive."));
            }
            existing.setActive(targetActive);
            return VendorResponse.from(vendorDao.update(existing));
        });
    }

    @Override
    public VendorResponse getVendorById(UUID vendorId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        return vendorDao.findById(vendorId)
                .map(VendorResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));
    }

    @Override
    public VendorResponse getVendorByGstin(String gstin) {
        String valid = ValidationUtils.requireValidGstin(gstin, "gstin");
        return vendorDao.findByGstin(valid)
                .map(VendorResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found for GSTIN: " + valid));
    }

    @Override
    public List<VendorResponse> getVendors(boolean activeOnly) {
        return vendorDao.findAll(activeOnly).stream()
                .map(VendorResponse::from)
                .toList();
    }

    private static String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
