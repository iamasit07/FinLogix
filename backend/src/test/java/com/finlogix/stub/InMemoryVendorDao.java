package com.finlogix.stub;

import com.finlogix.beans.Vendor;
import com.finlogix.dao.VendorDao;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link VendorDao}.
 */
public class InMemoryVendorDao implements VendorDao {

    private final Map<UUID, Vendor> vendorsById = new LinkedHashMap<>();

    public void clear() {
        vendorsById.clear();
    }

    @Override
    public Vendor create(Vendor vendor) {
        assertUniqueGstin(vendor.getGstin(), null);
        UUID id = vendor.getVendorId() != null ? vendor.getVendorId() : UUID.randomUUID();
        OffsetDateTime createdAt = vendor.getCreatedAt() != null ? vendor.getCreatedAt() : OffsetDateTime.now();
        Vendor stored = new Vendor(
                id,
                vendor.getLegalName(),
                vendor.getGstin(),
                vendor.getContactPerson(),
                vendor.getPhone(),
                vendor.getEmail(),
                vendor.getPaymentTerms(),
                vendor.isActive(),
                createdAt
        );
        vendorsById.put(id, stored);
        return copy(stored);
    }

    @Override
    public Vendor update(Vendor vendor) {
        Vendor existing = vendorsById.get(vendor.getVendorId());
        if (existing == null) {
            throw new ResourceNotFoundException("Vendor not found: " + vendor.getVendorId());
        }
        assertUniqueGstin(vendor.getGstin(), vendor.getVendorId());
        Vendor updated = new Vendor(
                existing.getVendorId(),
                vendor.getLegalName(),
                vendor.getGstin(),
                vendor.getContactPerson(),
                vendor.getPhone(),
                vendor.getEmail(),
                vendor.getPaymentTerms(),
                vendor.isActive(),
                existing.getCreatedAt()
        );
        vendorsById.put(existing.getVendorId(), updated);
        return copy(updated);
    }

    @Override
    public Optional<Vendor> findById(UUID vendorId) {
        Vendor v = vendorsById.get(vendorId);
        return v == null ? Optional.empty() : Optional.of(copy(v));
    }

    @Override
    public Optional<Vendor> findByGstin(String gstin) {
        if (gstin == null) {
            return Optional.empty();
        }
        return vendorsById.values().stream()
                .filter(v -> gstin.equals(v.getGstin()))
                .findFirst()
                .map(InMemoryVendorDao::copy);
    }

    @Override
    public Optional<Vendor> findByPhone(String phone) {
        if (phone == null) {
            return Optional.empty();
        }
        return vendorsById.values().stream()
                .filter(v -> phone.equals(v.getPhone()))
                .findFirst()
                .map(InMemoryVendorDao::copy);
    }

    @Override
    public List<Vendor> findAll(boolean activeOnly) {
        return vendorsById.values().stream()
                .filter(v -> !activeOnly || v.isActive())
                .sorted(Comparator.comparing(Vendor::getLegalName))
                .map(InMemoryVendorDao::copy)
                .toList();
    }

    @Override
    public boolean existsById(UUID vendorId) {
        return vendorId != null && vendorsById.containsKey(vendorId);
    }

    private void assertUniqueGstin(String gstin, UUID excludeId) {
        boolean duplicate = vendorsById.values().stream()
                .anyMatch(v -> !v.getVendorId().equals(excludeId) && gstin.equals(v.getGstin()));
        if (duplicate) {
            throw new DuplicateResourceException("Duplicate vendor GSTIN: " + gstin);
        }
    }

    private static Vendor copy(Vendor v) {
        return new Vendor(
                v.getVendorId(),
                v.getLegalName(),
                v.getGstin(),
                v.getContactPerson(),
                v.getPhone(),
                v.getEmail(),
                v.getPaymentTerms(),
                v.isActive(),
                v.getCreatedAt()
        );
    }
}
