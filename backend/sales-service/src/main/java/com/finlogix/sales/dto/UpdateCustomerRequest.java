package com.finlogix.sales.dto;

import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Request DTO for updating a customer's profile, credit limit, or status.
 */
public record UpdateCustomerRequest(
        @NotNull CustomerType customerType,
        @NotBlank String companyName,
        String contactPerson,
        String phone,
        String city,
        String gstin,
        BigDecimal creditLimit,
        @NotNull CustomerStatus status) {
}
