package com.finlogix.dto;

import com.finlogix.beans.Vendor;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a supplier.
 */
public class VendorResponse {

    private final UUID vendorId;
    private final String legalName;
    private final String gstin;
    private final String contactPerson;
    private final String phone;
    private final String email;
    private final String paymentTerms;
    private final boolean active;
    private final OffsetDateTime createdAt;

    public VendorResponse(UUID vendorId,
                          String legalName,
                          String gstin,
                          String contactPerson,
                          String phone,
                          String email,
                          String paymentTerms,
                          boolean active,
                          OffsetDateTime createdAt) {
        this.vendorId = vendorId;
        this.legalName = legalName;
        this.gstin = gstin;
        this.contactPerson = contactPerson;
        this.phone = phone;
        this.email = email;
        this.paymentTerms = paymentTerms;
        this.active = active;
        this.createdAt = createdAt;
    }

    public static VendorResponse from(Vendor vendor) {
        return new VendorResponse(
                vendor.getVendorId(),
                vendor.getLegalName(),
                vendor.getGstin(),
                vendor.getContactPerson(),
                vendor.getPhone(),
                vendor.getEmail(),
                vendor.getPaymentTerms(),
                vendor.isActive(),
                vendor.getCreatedAt()
        );
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public String getLegalName() {
        return legalName;
    }

    public String getGstin() {
        return gstin;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public boolean isActive() {
        return active;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
