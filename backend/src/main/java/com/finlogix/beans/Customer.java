package com.finlogix.beans;

import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code customers} (both {@code B2B} and {@code WALK_IN}).
 */
public class Customer {

    private UUID customerId;
    private CustomerType customerType = CustomerType.B2B;
    private String companyName;
    private String contactPerson;
    private String phone;
    private String city = "Local";
    private String gstin;
    private BigDecimal creditLimit = BigDecimal.ZERO;
    private CustomerStatus status = CustomerStatus.ACTIVE;
    private OffsetDateTime createdAt;

    public Customer() {
    }

    public Customer(UUID customerId,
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

    public UUID getCustomerId() {
        return customerId;
    }

    public void setCustomerId(UUID customerId) {
        this.customerId = customerId;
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
        if (!(o instanceof Customer customer)) {
            return false;
        }
        return Objects.equals(customerId, customer.customerId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(customerId);
    }

    @Override
    public String toString() {
        return "Customer{" +
                "customerId=" + customerId +
                ", customerType=" + customerType +
                ", companyName='" + companyName + '\'' +
                ", city='" + city + '\'' +
                ", gstin='" + gstin + '\'' +
                ", creditLimit=" + creditLimit +
                ", status=" + status +
                '}';
    }
}
