package com.finlogix.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Request DTO for registering a new sports SKU in the single-shop catalog.
 */
public record CreateProductRequest(
        @NotBlank String skuCode,
        @NotBlank String productName,
        @NotBlank String brand,
        @NotBlank String sportCategory,
        String sizeSpec,
        String unitOfMeasure,
        @Min(0) int availableQty,
        @Min(0) int safetyBuffer,
        @Min(0) int reorderPoint,
        @NotNull BigDecimal landedCost,
        @NotNull BigDecimal sellingPrice) {
}
