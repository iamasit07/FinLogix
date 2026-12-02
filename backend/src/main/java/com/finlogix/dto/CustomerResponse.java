package com.finlogix.dto;

import com.finlogix.beans.Customer;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a B2B or Walk-In customer.
 */
public class CustomerResponse {

    private final UUID customerId;
    private final CustomerType customerType;
    private final String companyName;
    private final String contactPerson;
    private final String phone;
    private final String city;
    private final String gstin;
    private final BigDecimal creditLimit;
    private final CustomerStatus status;
    private final OffsetDateTime createdAt;

    public CustomerResponse(UUID customerId,
                            CustomerType customerType,
                            String companyName,
                            String contactPerson,
                            String phone,
                            String city,
                            String gstin,
                            BigDecimal creditLimit,
                            CustomerStatus status,
                            OffsetDateTime createdAt) {
        this.customerId = customerId;
        this.customerType = customerType;
        this.companyName = companyName;
        this.contactPerson = contactPerson;
        this.phone = phone;
        this.city = city;
        this.gstin = gstin;
        this.creditLimit = creditLimit;
        this.status = status;
        this.createdAt = createdAt;
    }

    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.getCustomerId(),
                customer.getCustomerType(),
                customer.getCompanyName(),
                customer.getContactPerson(),
                customer.getPhone(),
                customer.getCity(),
                customer.getGstin(),
                customer.getCreditLimit(),
                customer.getStatus(),
                customer.getCreatedAt()
        );
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public CustomerType getCustomerType() {
        return customerType;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public String getPhone() {
        return phone;
    }

    public String getCity() {
        return city;
    }

    public String getGstin() {
        return gstin;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public CustomerStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
