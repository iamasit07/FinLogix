package com.finlogix.procurement.dto;

import com.finlogix.procurement.entity.VendorEntity;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Public response DTO representing a supplier and its optional reliability
 * scorecard.
 */
public record VendorResponse(
        UUID vendorId,
        String legalName,
        String gstin,
        String contactPerson,
        String phone,
        String email,
        String paymentTerms,
        boolean active,
        OffsetDateTime createdAt,
        VendorReliabilityDto reliability) {

    public static VendorResponse from(VendorEntity vendor) {
        return from(vendor, null);
    }

    public static VendorResponse from(VendorEntity vendor, VendorReliabilityDto reliability) {
        return new VendorResponse(
                vendor.getVendorId(),
                vendor.getLegalName(),
                vendor.getGstin(),
                vendor.getContactPerson(),
                vendor.getPhone(),
                vendor.getEmail(),
                vendor.getPaymentTerms(),
                vendor.isActive(),
                vendor.getCreatedAt(),
                reliability);
    }
}
