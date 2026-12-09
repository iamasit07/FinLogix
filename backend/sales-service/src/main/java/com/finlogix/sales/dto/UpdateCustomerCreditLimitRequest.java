package com.finlogix.sales.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Request DTO for adjusting a B2B customer's credit limit.
 */
public record UpdateCustomerCreditLimitRequest(@NotNull BigDecimal creditLimit) {
}
