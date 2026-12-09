package com.finlogix.procurement.service.impl;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.ValidationUtils;
import com.finlogix.procurement.dto.CreateVendorRequest;
import com.finlogix.procurement.dto.UpdateVendorRequest;
import com.finlogix.procurement.dto.VendorReliabilityDto;
import com.finlogix.procurement.dto.VendorResponse;
import com.finlogix.procurement.entity.VendorEntity;
import com.finlogix.procurement.repository.VendorReliabilityRepository;
import com.finlogix.procurement.repository.VendorRepository;
import com.finlogix.procurement.service.VendorService;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Supplier registration, validation, and reliability enrichment service.
 */
@Service
public class VendorServiceImpl implements VendorService {

    private final VendorRepository vendorRepository;
    private final VendorReliabilityRepository vendorReliabilityRepository;

    public VendorServiceImpl(VendorRepository vendorRepository,
            VendorReliabilityRepository vendorReliabilityRepository) {
        this.vendorRepository = Objects.requireNonNull(vendorRepository, "vendorRepository must not be null");
        this.vendorReliabilityRepository = Objects.requireNonNull(vendorReliabilityRepository,
                "vendorReliabilityRepository must not be null");
    }

    @Override
    @Transactional
    public VendorResponse createVendor(CreateVendorRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(request, "createVendorRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK);

        String legalName = ValidationUtils.requireNonBlank(request.legalName(), "legalName");
        String gstin = ValidationUtils.requireValidGstin(request.gstin(), "gstin");
        String contactPerson = normalizeOptionalText(request.contactPerson());
        String phone = ValidationUtils.requireValidIndianPhone(request.phone(), "phone");
        String email = request.email() == null
                ? null
                : ValidationUtils.requireValidEmail(request.email(), "email").toLowerCase(Locale.ROOT);
        String paymentTerms = request.paymentTerms() == null
                ? "Net 15 Days"
                : ValidationUtils.requireNonBlank(request.paymentTerms(), "paymentTerms");

        if (vendorRepository.findByGstin(gstin).isPresent()) {
            throw new DuplicateResourceException("A vendor already exists with GSTIN: " + gstin);
        }
        if (vendorRepository.findByPhone(phone).isPresent()) {
            throw new DuplicateResourceException("A vendor already exists with phone: " + phone);
        }

        VendorEntity vendor = new VendorEntity();
        vendor.setLegalName(legalName);
        vendor.setGstin(gstin);
        vendor.setContactPerson(contactPerson);
        vendor.setPhone(phone);
        vendor.setEmail(email);
        vendor.setPaymentTerms(paymentTerms);
        vendor.setActive(true);

        VendorEntity saved = vendorRepository.saveAndFlush(vendor);
        return VendorResponse.from(saved,
                vendorReliabilityRepository.findByVendorId(saved.getVendorId()).orElse(null));
    }

    @Override
    @Transactional
    public VendorResponse updateVendor(UUID vendorId, UpdateVendorRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        ValidationUtils.requireNonNull(request, "updateVendorRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK);

        String legalName = ValidationUtils.requireNonBlank(request.legalName(), "legalName");
        String gstin = ValidationUtils.requireValidGstin(request.gstin(), "gstin");
        String contactPerson = normalizeOptionalText(request.contactPerson());
        String phone = ValidationUtils.requireValidIndianPhone(request.phone(), "phone");
        String email = request.email() == null
                ? null
                : ValidationUtils.requireValidEmail(request.email(), "email").toLowerCase(Locale.ROOT);
        String paymentTerms = request.paymentTerms() == null
                ? "Net 15 Days"
                : ValidationUtils.requireNonBlank(request.paymentTerms(), "paymentTerms");

        VendorEntity existing = vendorRepository.findById(vendorId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));

        Optional<VendorEntity> duplicateGstin = vendorRepository.findByGstin(gstin);
        if (duplicateGstin.isPresent() && !duplicateGstin.get().getVendorId().equals(vendorId)) {
            throw new DuplicateResourceException("A vendor already exists with GSTIN: " + gstin);
        }

        Optional<VendorEntity> duplicatePhone = vendorRepository.findByPhone(phone);
        if (duplicatePhone.isPresent() && !duplicatePhone.get().getVendorId().equals(vendorId)) {
            throw new DuplicateResourceException("A vendor already exists with phone: " + phone);
        }

        existing.setLegalName(legalName);
        existing.setGstin(gstin);
        existing.setContactPerson(contactPerson);
        existing.setPhone(phone);
        existing.setEmail(email);
        existing.setPaymentTerms(paymentTerms);

        VendorEntity saved = vendorRepository.saveAndFlush(existing);
        return VendorResponse.from(saved,
                vendorReliabilityRepository.findByVendorId(saved.getVendorId()).orElse(null));
    }

    @Override
    @Transactional
    public VendorResponse deactivateVendor(UUID vendorId, ActorContext actor) {
        return toggleVendorActive(vendorId, false, actor);
    }

    @Override
    @Transactional
    public VendorResponse reactivateVendor(UUID vendorId, ActorContext actor) {
        return toggleVendorActive(vendorId, true, actor);
    }

    private VendorResponse toggleVendorActive(UUID vendorId, boolean targetActive, ActorContext actor) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER);

        VendorEntity existing = vendorRepository.findById(vendorId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));
        if (existing.isActive() == targetActive) {
            throw new InvalidStateTransitionException(
                    "Vendor " + vendorId + " is already " + (targetActive ? "active." : "inactive."));
        }
        existing.setActive(targetActive);
        VendorEntity saved = vendorRepository.saveAndFlush(existing);
        return VendorResponse.from(saved,
                vendorReliabilityRepository.findByVendorId(saved.getVendorId()).orElse(null));
    }

    @Override
    @Transactional(readOnly = true)
    public VendorResponse getVendorById(UUID vendorId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        VendorEntity vendor = vendorRepository.findById(vendorId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found: " + vendorId));
        return VendorResponse.from(vendor, vendorReliabilityRepository.findByVendorId(vendorId).orElse(null));
    }

    @Override
    @Transactional(readOnly = true)
    public VendorResponse getVendorByGstin(String gstin) {
        String valid = ValidationUtils.requireValidGstin(gstin, "gstin");
        VendorEntity vendor = vendorRepository.findByGstin(valid)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor not found for GSTIN: " + valid));
        return VendorResponse.from(vendor,
                vendorReliabilityRepository.findByVendorId(vendor.getVendorId()).orElse(null));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendorResponse> getVendors(boolean activeOnly) {
        List<VendorEntity> vendors = activeOnly
                ? vendorRepository.findAllByActiveTrueOrderByLegalNameAsc()
                : vendorRepository.findAllByOrderByLegalNameAsc();
        if (vendors.isEmpty()) {
            return List.of();
        }
        Map<UUID, VendorReliabilityDto> scorecardByVendor = vendorReliabilityRepository.findAll().stream()
                .collect(Collectors.toMap(VendorReliabilityDto::vendorId, Function.identity(), (a, b) -> a));
        return vendors.stream()
                .map(v -> VendorResponse.from(v, scorecardByVendor.get(v.getVendorId())))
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
