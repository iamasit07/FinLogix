package com.finlogix.dto;

import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;

import java.math.BigDecimal;

/**
 * Request DTO for updating a customer's profile, credit limit, or lifecycle status.
 */
public class UpdateCustomerRequest {

    private CustomerType customerType;
    private String companyName;
    private String contactPerson;
    private String phone;
    private String city;
    private String gstin;
    private BigDecimal creditLimit;
    private CustomerStatus status;

    public UpdateCustomerRequest() {
    }

    public UpdateCustomerRequest(CustomerType customerType,
                                 String companyName,
                                 String contactPerson,
                                 String phone,
                                 String city,
                                 String gstin,
                                 BigDecimal creditLimit,
                                 CustomerStatus status) {
        this.customerType = customerType;
        this.companyName = companyName;
        this.contactPerson = contactPerson;
        this.phone = phone;
        this.city = city;
        this.gstin = gstin;
        this.creditLimit = creditLimit;
        this.status = status;
    }

    public CustomerType getCustomerType() {
        return customerType;
    }

    public void setCustomerType(CustomerType customerType) {
        this.customerType = customerType;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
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

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getGstin() {
        return gstin;
    }

    public void setGstin(String gstin) {
        this.gstin = gstin;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public void setCreditLimit(BigDecimal creditLimit) {
        this.creditLimit = creditLimit;
    }

    public CustomerStatus getStatus() {
        return status;
    }

    public void setStatus(CustomerStatus status) {
        this.status = status;
    }
}
