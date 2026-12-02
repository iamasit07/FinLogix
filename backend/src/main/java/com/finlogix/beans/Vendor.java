package com.finlogix.beans;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to the {@code vendors} table.
 */
public class Vendor {

    private UUID vendorId;
    private String legalName;
    private String gstin;
    private String contactPerson;
    private String phone;
    private String email;
    private String paymentTerms = "Net 15 Days";
    private boolean active = true;
    private OffsetDateTime createdAt;

    public Vendor() {
    }

    public Vendor(UUID vendorId,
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

    public UUID getVendorId() {
        return vendorId;
    }

    public void setVendorId(UUID vendorId) {
        this.vendorId = vendorId;
    }

    public String getLegalName() {
        return legalName;
    }

    public void setLegalName(String legalName) {
        this.legalName = legalName;
    }

    public String getGstin() {
        return gstin;
    }

    public void setGstin(String gstin) {
        this.gstin = gstin;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public void setContactPerson(String contactPerson) {
        this.contactPerson = contactPerson;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public void setPaymentTerms(String paymentTerms) {
        this.paymentTerms = paymentTerms;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Vendor vendor)) {
            return false;
        }
        return Objects.equals(vendorId, vendor.vendorId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(vendorId);
    }

    @Override
    public String toString() {
        return "Vendor{" +
                "vendorId=" + vendorId +
                ", legalName='" + legalName + '\'' +
                ", gstin='" + gstin + '\'' +
                ", phone='" + phone + '\'' +
                ", paymentTerms='" + paymentTerms + '\'' +
                ", active=" + active +
                '}';
    }
}
