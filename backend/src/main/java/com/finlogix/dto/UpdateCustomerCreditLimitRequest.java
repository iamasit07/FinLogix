package com.finlogix.dto;

import java.math.BigDecimal;

/**
 * Request DTO for updating a B2B customer's credit limit.
 */
public class UpdateCustomerCreditLimitRequest {

    private BigDecimal creditLimit;

    public UpdateCustomerCreditLimitRequest() {
    }

    public UpdateCustomerCreditLimitRequest(BigDecimal creditLimit) {
        this.creditLimit = creditLimit;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public void setCreditLimit(BigDecimal creditLimit) {
        this.creditLimit = creditLimit;
    }
}
