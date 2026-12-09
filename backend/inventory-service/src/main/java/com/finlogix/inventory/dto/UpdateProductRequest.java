package com.finlogix.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Request DTO for updating a catalog product and optionally validating its
 * optimistic lock {@code expectedVersion}.
 */
public record UpdateProductRequest(
        @NotBlank String skuCode,
        @NotBlank String productName,
        @NotBlank String brand,
        @NotBlank String sportCategory,
        String sizeSpec,
        String unitOfMeasure,
        @Min(0) int safetyBuffer,
        @Min(0) int reorderPoint,
        @NotNull BigDecimal landedCost,
        @NotNull BigDecimal sellingPrice,
        Long expectedVersion) {
}
