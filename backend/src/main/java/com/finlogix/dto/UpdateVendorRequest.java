package com.finlogix.dto;

/**
 * Request DTO for updating vendor master details.
 */
public class UpdateVendorRequest {

    private String legalName;
    private String gstin;
    private String contactPerson;
    private String phone;
    private String email;
    private String paymentTerms;

    public UpdateVendorRequest() {
    }

    public UpdateVendorRequest(String legalName,
                               String gstin,
                               String contactPerson,
                               String phone,
                               String email,
                               String paymentTerms) {
        this.legalName = legalName;
        this.gstin = gstin;
        this.contactPerson = contactPerson;
        this.phone = phone;
        this.email = email;
        this.paymentTerms = paymentTerms;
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
}
