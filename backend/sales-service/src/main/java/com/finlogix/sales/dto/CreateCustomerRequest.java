package com.finlogix.sales.dto;

import com.finlogix.common.enums.CustomerType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Request DTO for creating a B2B or Walk-In customer.
 */
public record CreateCustomerRequest(
        @NotNull CustomerType customerType,
        @NotBlank String companyName,
        String contactPerson,
        String phone,
        String city,
        String gstin,
        BigDecimal creditLimit) {
}
