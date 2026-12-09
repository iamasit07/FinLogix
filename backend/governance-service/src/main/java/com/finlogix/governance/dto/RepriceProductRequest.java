package com.finlogix.governance.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Request DTO for updating a product's selling price while resolving price
 * spike alerts.
 */
public record RepriceProductRequest(@NotNull @DecimalMin("0.01") BigDecimal newSellingPrice) {
}
