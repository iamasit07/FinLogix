package com.finlogix.dto;

import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only B2B customer credit utilization and cumulative discount exposure audit DTO.
 */
public class CustomerCreditAuditDto {

    private final UUID customerId;
    private final String companyName;
    private final CustomerType customerType;
    private final CustomerStatus status;
    private final BigDecimal creditLimit;
    private final BigDecimal openExposure;
    private final BigDecimal remainingHeadroom;
    private final BigDecimal utilizationPct;
    private final BigDecimal cumulativeDiscountGranted;
    private final long openOrderCount;

    public CustomerCreditAuditDto(UUID customerId,
                                  String companyName,
                                  CustomerType customerType,
                                  CustomerStatus status,
                                  BigDecimal creditLimit,
                                  BigDecimal openExposure,
                                  BigDecimal remainingHeadroom,
                                  BigDecimal utilizationPct,
                                  BigDecimal cumulativeDiscountGranted,
                                  long openOrderCount) {
        this.customerId = customerId;
        this.companyName = companyName;
        this.customerType = customerType;
        this.status = status;
        this.creditLimit = creditLimit;
        this.openExposure = openExposure;
        this.remainingHeadroom = remainingHeadroom;
        this.utilizationPct = utilizationPct;
        this.cumulativeDiscountGranted = cumulativeDiscountGranted;
        this.openOrderCount = openOrderCount;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public CustomerType getCustomerType() {
        return customerType;
    }

    public CustomerStatus getStatus() {
        return status;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public BigDecimal getOpenExposure() {
        return openExposure;
    }

    public BigDecimal getRemainingHeadroom() {
        return remainingHeadroom;
    }

    public BigDecimal getUtilizationPct() {
        return utilizationPct;
    }

    public BigDecimal getCumulativeDiscountGranted() {
        return cumulativeDiscountGranted;
    }

    public long getOpenOrderCount() {
        return openOrderCount;
    }
}
